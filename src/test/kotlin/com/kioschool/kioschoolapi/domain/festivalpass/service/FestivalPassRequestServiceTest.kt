package com.kioschool.kioschoolapi.domain.festivalpass.service

import com.kioschool.kioschoolapi.domain.festival.dto.FestivalPhase
import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPassRequest
import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPassSeason
import com.kioschool.kioschoolapi.domain.festivalpass.enums.FestivalPassRequestStatus
import com.kioschool.kioschoolapi.domain.festivalpass.event.FestivalPassRequestSubmittedEvent
import com.kioschool.kioschoolapi.domain.festivalpass.repository.FestivalPassRepository
import com.kioschool.kioschoolapi.domain.festivalpass.repository.FestivalPassRequestRepository
import com.kioschool.kioschoolapi.domain.workspace.entity.Workspace
import com.kioschool.kioschoolapi.domain.workspace.entity.WorkspaceSetting
import com.kioschool.kioschoolapi.factory.SampleEntity
import com.kioschool.kioschoolapi.global.common.entity.BaseEntity
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.mockk.*
import org.springframework.context.ApplicationEventPublisher
import java.time.LocalDate
import java.time.LocalDateTime

class FestivalPassRequestServiceTest : DescribeSpec({
    val requestRepository = mockk<FestivalPassRequestRepository>()
    val passRepository = mockk<FestivalPassRepository>()
    val eventPublisher = mockk<ApplicationEventPublisher>()
    val sut = FestivalPassRequestService(requestRepository, passRepository, eventPublisher)

    val user = SampleEntity.otherUser.apply { setId(31L) }
    val stranger = SampleEntity.user.apply { setId(32L) }
    val season = FestivalPassSeason(
        code = "2027-SPRING",
        startsOn = LocalDate.of(2027, 1, 1),
        endsOn = LocalDate.of(2027, 6, 30),
        onSaleFrom = LocalDate.of(2027, 5, 1),
        price = 4900,
        regularPrice = 9900,
        refundPolicyVersion = "2027-01"
    ).apply { setId(5L) }

    fun workspace(id: Long) = Workspace(
        name = "컴공 주점 $id",
        owner = user,
        workspaceSetting = WorkspaceSetting()
    ).apply { setId(id) }

    val now = LocalDateTime.of(2027, 5, 20, 12, 0)

    fun request(
        status: FestivalPassRequestStatus,
        lastSubmittedAt: LocalDateTime = now.minusMinutes(30),
        owner: com.kioschool.kioschoolapi.domain.user.entity.User = user
    ) = FestivalPassRequest(
        user = owner,
        season = season,
        workspaceId = 207L,
        workspaceName = "컴공 주점 207",
        amount = 4500,
        depositorName = "K207",
        status = status,
        source = "TABLE_LIMIT",
        refundPolicyVersion = "2027-01",
        phase = FestivalPhase.UPCOMING,
        requestedAt = now.minusHours(1),
        lastSubmittedAt = lastSubmittedAt
    ).apply {
        setId(77L)
        remindedAt = now.minusMinutes(10)
    }

    fun openRequest(open: FestivalPassRequest?) {
        every {
            requestRepository.findForUpdate(31L, 5L, FestivalPassRequestStatus.OPEN)
        } returns open
    }

    fun activePass(active: Boolean) {
        every { passRepository.existsByUserIdAndSeasonIdAndRevokedAtIsNull(31L, 5L) } returns active
    }

    fun submit(workspaceId: Long = 207L) =
        sut.submit(user, workspace(workspaceId), season, "PRODUCT_PAGE", FestivalPhase.ONGOING, now)

    beforeTest {
        every { eventPublisher.publishEvent(any<Any>()) } just Runs
    }

    afterTest { clearAllMocks() }

    describe("submit") {
        it("처음 누르면 요청을 만든다") {
            openRequest(null)
            activePass(false)
            val saved = slot<FestivalPassRequest>()
            every { requestRepository.saveAndFlush(capture(saved)) } answers { saved.captured.apply { setId(88L) } }

            submit()

            with(saved.captured) {
                this.user shouldBe user
                this.season shouldBe season
                workspaceId shouldBe 207L
                workspaceName shouldBe "컴공 주점 207"
                depositorName shouldBe "K207"
                amount shouldBe 4900
                status shouldBe FestivalPassRequestStatus.REQUESTED
                source shouldBe "PRODUCT_PAGE"
                refundPolicyVersion shouldBe "2027-01"
                phase shouldBe FestivalPhase.ONGOING
                requestedAt shouldBe now
                lastSubmittedAt shouldBe now
            }
            verify(exactly = 1) { eventPublisher.publishEvent(FestivalPassRequestSubmittedEvent(88L, false)) }
        }

        it("1분 안에 또 누르면 그대로 둔다") {
            val open = request(FestivalPassRequestStatus.REQUESTED, now.minusSeconds(59))
            openRequest(open)
            activePass(false)

            submit()

            open.lastSubmittedAt shouldBe now.minusSeconds(59)
            open.remindedAt shouldBe now.minusMinutes(10)
            verify(exactly = 0) { eventPublisher.publishEvent(any<Any>()) }
            verify(exactly = 0) { requestRepository.saveAndFlush(any()) }
        }

        it("1분이 지나 다시 누르면 다시 알린다") {
            val open = request(FestivalPassRequestStatus.REQUESTED, now.minusMinutes(1))
            openRequest(open)
            activePass(false)

            submit()

            open.lastSubmittedAt shouldBe now
            open.remindedAt shouldBe null
            verify(exactly = 1) { eventPublisher.publishEvent(FestivalPassRequestSubmittedEvent(77L, false)) }
        }

        it("입금 없음 뒤 다시 누르면 처음 요청을 되돌린다") {
            val open = request(FestivalPassRequestStatus.DEPOSIT_NOT_FOUND, now.minusSeconds(10))
            openRequest(open)
            activePass(false)

            submit(208L)

            open.status shouldBe FestivalPassRequestStatus.REQUESTED
            open.workspaceId shouldBe 207L
            open.depositorName shouldBe "K207"
            open.amount shouldBe 4500
            open.lastSubmittedAt shouldBe now
            open.remindedAt shouldBe null
            verify(exactly = 1) { eventPublisher.publishEvent(FestivalPassRequestSubmittedEvent(77L, false)) }
            verify(exactly = 0) { requestRepository.saveAndFlush(any()) }
        }

        it("이미 발급받았으면 막는다") {
            openRequest(null)
            activePass(true)

            shouldThrow<CustomException> { submit() }.errorCode shouldBe ErrorCode.FESTIVAL_PASS_ALREADY_ACTIVE

            verify(exactly = 0) { requestRepository.saveAndFlush(any()) }
            verify(exactly = 0) { eventPublisher.publishEvent(any<Any>()) }
        }

        // 발급을 기다리던 잠금이 풀린 뒤에 패스를 봐야 방금 발급한 패스가 보인다
        it("열린 요청을 잠근 다음에 패스를 확인한다") {
            openRequest(null)
            activePass(true)

            shouldThrow<CustomException> { submit() }

            verifyOrder {
                requestRepository.findForUpdate(31L, 5L, FestivalPassRequestStatus.OPEN)
                passRepository.existsByUserIdAndSeasonIdAndRevokedAtIsNull(31L, 5L)
            }
        }
    }

    describe("reportDepositorName") {
        it("이름을 다시 적으면 다시 확인 중이 된다") {
            val found = request(FestivalPassRequestStatus.DEPOSIT_NOT_FOUND)
            every { requestRepository.findByIdForUpdate(77L) } returns found

            sut.reportDepositorName(user, 77L, "김하늘", now)

            found.status shouldBe FestivalPassRequestStatus.REQUESTED
            found.reportedDepositorName shouldBe "김하늘"
            found.lastSubmittedAt shouldBe now
            found.remindedAt shouldBe null
            verify(exactly = 1) { eventPublisher.publishEvent(FestivalPassRequestSubmittedEvent(77L, true)) }
        }

        it("남의 요청이면 없는 것으로 본다") {
            val found = request(FestivalPassRequestStatus.DEPOSIT_NOT_FOUND, owner = stranger)
            every { requestRepository.findByIdForUpdate(77L) } returns found

            shouldThrow<CustomException> { sut.reportDepositorName(user, 77L, "김하늘", now) }
                .errorCode shouldBe ErrorCode.FESTIVAL_PASS_REQUEST_NOT_FOUND

            found.status shouldBe FestivalPassRequestStatus.DEPOSIT_NOT_FOUND
            found.reportedDepositorName shouldBe null
            found.lastSubmittedAt shouldBe now.minusMinutes(30)
            verify(exactly = 0) { eventPublisher.publishEvent(any<Any>()) }
        }

        it("없는 요청이면 없다고 한다") {
            every { requestRepository.findByIdForUpdate(78L) } returns null

            shouldThrow<CustomException> { sut.reportDepositorName(user, 78L, "김하늘", now) }
                .errorCode shouldBe ErrorCode.FESTIVAL_PASS_REQUEST_NOT_FOUND
        }

        it("처리된 요청의 이름은 못 바꾼다") {
            val found = request(FestivalPassRequestStatus.ISSUED)
            every { requestRepository.findByIdForUpdate(77L) } returns found

            shouldThrow<CustomException> { sut.reportDepositorName(user, 77L, "김하늘", now) }
                .errorCode shouldBe ErrorCode.FESTIVAL_PASS_REQUEST_ALREADY_HANDLED

            found.status shouldBe FestivalPassRequestStatus.ISSUED
            found.reportedDepositorName shouldBe null
            verify(exactly = 0) { eventPublisher.publishEvent(any<Any>()) }
        }
    }
})

private fun BaseEntity.setId(id: Long) {
    BaseEntity::class.java.getDeclaredField("id").apply { isAccessible = true }.set(this, id)
}
