package com.kioschool.kioschoolapi.domain.festivalpass.service

import com.kioschool.kioschoolapi.domain.festival.dto.FestivalPhase
import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPass
import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPassRequest
import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPassSeason
import com.kioschool.kioschoolapi.domain.festivalpass.enums.FestivalPassRequestStatus
import com.kioschool.kioschoolapi.domain.festivalpass.event.FestivalPassMailEvent
import com.kioschool.kioschoolapi.domain.festivalpass.event.FestivalPassMailType
import com.kioschool.kioschoolapi.domain.festivalpass.event.FestivalPassRequestSubmittedEvent
import com.kioschool.kioschoolapi.domain.festivalpass.repository.FestivalPassRepository
import com.kioschool.kioschoolapi.domain.festivalpass.repository.FestivalPassRequestRepository
import com.kioschool.kioschoolapi.domain.user.entity.User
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
        owner: User = user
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

        it("같은 이름을 1분 안에 또 보내면 한 번만 알린다") {
            val found = request(FestivalPassRequestStatus.REQUESTED)
            every { requestRepository.findByIdForUpdate(77L) } returns found

            sut.reportDepositorName(user, 77L, "김하늘", now)
            sut.reportDepositorName(user, 77L, "김하늘", now.plusSeconds(59))

            found.lastSubmittedAt shouldBe now
            verify(exactly = 1) { eventPublisher.publishEvent(FestivalPassRequestSubmittedEvent(77L, true)) }
        }

        it("1분 안이어도 다른 이름이면 다시 알린다") {
            val found = request(FestivalPassRequestStatus.REQUESTED)
            every { requestRepository.findByIdForUpdate(77L) } returns found

            sut.reportDepositorName(user, 77L, "김하늘", now)
            sut.reportDepositorName(user, 77L, "박바다", now.plusSeconds(59))

            found.reportedDepositorName shouldBe "박바다"
            found.lastSubmittedAt shouldBe now.plusSeconds(59)
            verify(exactly = 2) { eventPublisher.publishEvent(FestivalPassRequestSubmittedEvent(77L, true)) }
        }

        it("입금 없음이면 같은 이름을 1분 안에 보내도 다시 확인 중이 된다") {
            val found = request(FestivalPassRequestStatus.DEPOSIT_NOT_FOUND, now.minusSeconds(10))
                .apply { reportedDepositorName = "김하늘" }
            every { requestRepository.findByIdForUpdate(77L) } returns found

            sut.reportDepositorName(user, 77L, "김하늘", now)

            found.status shouldBe FestivalPassRequestStatus.REQUESTED
            found.lastSubmittedAt shouldBe now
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

    fun found(status: FestivalPassRequestStatus) = request(status).also {
        every { requestRepository.findByIdForUpdate(77L) } returns it
    }

    fun savePass(): CapturingSlot<FestivalPass> {
        val saved = slot<FestivalPass>()
        every { passRepository.saveAndFlush(capture(saved)) } answers { saved.captured.apply { setId(91L) } }
        return saved
    }

    fun pass(request: FestivalPassRequest?) = FestivalPass(
        user = user,
        season = season,
        request = request,
        workspaceId = 208L,
        workspaceName = "컴공 주점 208",
        issuedAt = now.minusDays(1),
        issuedBy = "이키오"
    ).apply { setId(91L) }

    fun mail(
        type: FestivalPassMailType,
        workspaceId: Long,
        amount: Int,
        depositorName: String?,
        reportedDepositorName: String? = null
    ) = FestivalPassMailEvent(
        type, 31L, workspaceId, amount, depositorName, LocalDate.of(2027, 6, 30), reportedDepositorName
    )

    describe("issue") {
        it("발급하면 요청을 닫고 패스를 만든다") {
            val found = found(FestivalPassRequestStatus.REQUESTED)
            val saved = savePass()

            sut.issue(77L, "김하늘", "박운영", now)

            found.status shouldBe FestivalPassRequestStatus.ISSUED
            found.bankDepositorName shouldBe "김하늘"
            found.handledAt shouldBe now
            found.handledBy shouldBe "박운영"
            found.handledReason shouldBe null
            with(saved.captured) {
                this.user shouldBe user
                this.season shouldBe season
                this.request shouldBe found
                workspaceId shouldBe 207L
                workspaceName shouldBe "컴공 주점 207"
                issuedAt shouldBe now
                issuedBy shouldBe "박운영"
                issuedReason shouldBe null
            }
            verify(exactly = 1) {
                eventPublisher.publishEvent(mail(FestivalPassMailType.ISSUED, 207L, 4500, "K207"))
            }
        }

        // 탈퇴하며 지운 사람 이름이 뒤늦은 발급으로 다시 남으면 안 된다
        it("탈퇴한 계정이면 통장 입금자 이름은 남기지 않고 발급한다") {
            val owner = SampleEntity.userWithId(33L).apply { withdrawnAt = now.minusMinutes(5) }
            val found = request(FestivalPassRequestStatus.REQUESTED, owner = owner)
            every { requestRepository.findByIdForUpdate(77L) } returns found
            val saved = savePass()

            sut.issue(77L, "김하늘", "박운영", now)

            found.bankDepositorName shouldBe null
            found.status shouldBe FestivalPassRequestStatus.ISSUED
            saved.captured.request shouldBe found
        }

        it("입금 없음 상태에서는 바로 발급하지 못한다") {
            val found = found(FestivalPassRequestStatus.DEPOSIT_NOT_FOUND)

            shouldThrow<CustomException> { sut.issue(77L, "김하늘", "박운영", now) }
                .errorCode shouldBe ErrorCode.FESTIVAL_PASS_REQUEST_ALREADY_HANDLED

            found.status shouldBe FestivalPassRequestStatus.DEPOSIT_NOT_FOUND
            found.bankDepositorName shouldBe null
            verify(exactly = 0) { passRepository.saveAndFlush(any()) }
        }
    }

    describe("이미 처리한 요청") {
        it("이미 발급된 요청은 다시 처리하지 않는다") {
            val found = found(FestivalPassRequestStatus.ISSUED)

            listOf<() -> Unit>(
                { sut.issue(77L, "김하늘", "박운영", now) },
                { sut.markDepositNotFound(77L, "박운영", now) },
                { sut.refund(77L, "중복 입금", "박운영", now) },
                { sut.reopen(77L, "박운영", now) }
            ).forEach {
                shouldThrow<CustomException> { it() }
                    .errorCode shouldBe ErrorCode.FESTIVAL_PASS_REQUEST_ALREADY_HANDLED
            }

            found.status shouldBe FestivalPassRequestStatus.ISSUED
            found.handledAt shouldBe null
            verify(exactly = 0) { passRepository.saveAndFlush(any()) }
            verify(exactly = 0) { eventPublisher.publishEvent(any<Any>()) }
        }

        it("없는 요청이면 없다고 한다") {
            every { requestRepository.findByIdForUpdate(78L) } returns null

            shouldThrow<CustomException> { sut.issue(78L, "김하늘", "박운영", now) }
                .errorCode shouldBe ErrorCode.FESTIVAL_PASS_REQUEST_NOT_FOUND
        }
    }

    describe("markDepositNotFound") {
        it("입금 없음으로 두고 메일을 알린다") {
            val found = found(FestivalPassRequestStatus.REQUESTED)

            sut.markDepositNotFound(77L, "박운영", now)

            found.status shouldBe FestivalPassRequestStatus.DEPOSIT_NOT_FOUND
            found.handledAt shouldBe now
            found.handledBy shouldBe "박운영"
            found.handledReason shouldBe null
            verify(exactly = 1) {
                eventPublisher.publishEvent(mail(FestivalPassMailType.DEPOSIT_NOT_FOUND, 207L, 4500, "K207"))
            }
        }
    }

    describe("다시 적은 이름과 메일") {
        it("입금 없음 메일에는 다시 적은 이름을 싣는다") {
            found(FestivalPassRequestStatus.REQUESTED).reportedDepositorName = "김하늘"

            sut.markDepositNotFound(77L, "박운영", now)

            verify(exactly = 1) {
                eventPublisher.publishEvent(mail(FestivalPassMailType.DEPOSIT_NOT_FOUND, 207L, 4500, "K207", "김하늘"))
            }
        }

        it("발급과 환불 메일에는 싣지 않는다") {
            found(FestivalPassRequestStatus.REQUESTED).reportedDepositorName = "김하늘"
            savePass()
            sut.issue(77L, "김하늘", "박운영", now)

            found(FestivalPassRequestStatus.REQUESTED).reportedDepositorName = "김하늘"
            sut.refund(77L, "중복 입금", "박운영", now)

            verify(exactly = 1) {
                eventPublisher.publishEvent(mail(FestivalPassMailType.ISSUED, 207L, 4500, "K207"))
                eventPublisher.publishEvent(mail(FestivalPassMailType.REFUNDED, 207L, 4500, "K207"))
            }
        }
    }

    describe("상태가 맞지 않는 처리") {
        fun alreadyHandled(status: FestivalPassRequestStatus, action: () -> Unit) {
            val found = found(status)

            shouldThrow<CustomException> { action() }
                .errorCode shouldBe ErrorCode.FESTIVAL_PASS_REQUEST_ALREADY_HANDLED

            found.status shouldBe status
            found.handledAt shouldBe null
            verify(exactly = 0) { eventPublisher.publishEvent(any<Any>()) }
        }

        it("입금 없음인 요청은 다시 입금 없음으로 두지 않는다") {
            alreadyHandled(FestivalPassRequestStatus.DEPOSIT_NOT_FOUND) {
                sut.markDepositNotFound(77L, "박운영", now)
            }
        }

        it("확인 중인 요청은 다시 확인으로 돌리지 않는다") {
            alreadyHandled(FestivalPassRequestStatus.REQUESTED) { sut.reopen(77L, "박운영", now) }
        }

        it("입금이 없다고 알리지 않은 요청은 닫지 않는다") {
            alreadyHandled(FestivalPassRequestStatus.REQUESTED) { sut.cancel(77L, "박운영", now) }
        }
    }

    describe("reopen") {
        it("다시 확인하면 운영진 화면이 확인 중으로 돌아간다") {
            val found = found(FestivalPassRequestStatus.DEPOSIT_NOT_FOUND).apply { handledReason = "이전 이유" }

            sut.reopen(77L, "박운영", now)

            found.status shouldBe FestivalPassRequestStatus.REQUESTED
            found.lastSubmittedAt shouldBe now
            found.remindedAt shouldBe null
            found.handledAt shouldBe now
            found.handledBy shouldBe "박운영"
            found.handledReason shouldBe null
            verify(exactly = 0) { eventPublisher.publishEvent(any<Any>()) }
        }
    }

    describe("refund") {
        listOf(FestivalPassRequestStatus.REQUESTED, FestivalPassRequestStatus.DEPOSIT_NOT_FOUND).forEach { status ->
            it("$status 에서 환불로 닫을 수 있다") {
                val found = found(status)

                sut.refund(77L, "중복 입금", "박운영", now)

                found.status shouldBe FestivalPassRequestStatus.REFUNDED
                found.handledAt shouldBe now
                found.handledBy shouldBe "박운영"
                found.handledReason shouldBe "중복 입금"
                verify(exactly = 1) {
                    eventPublisher.publishEvent(mail(FestivalPassMailType.REFUNDED, 207L, 4500, "K207"))
                }
            }
        }
    }

    describe("cancel") {
        it("입금 없음인 요청을 메일 없이 닫는다") {
            val found = found(FestivalPassRequestStatus.DEPOSIT_NOT_FOUND)

            sut.cancel(77L, "박운영", now)

            found.status shouldBe FestivalPassRequestStatus.CANCELLED
            found.handledAt shouldBe now
            found.handledBy shouldBe "박운영"
            verify(exactly = 0) { eventPublisher.publishEvent(any<Any>()) }
        }
    }

    describe("issueFree") {
        fun issueFree() = sut.issueFree(user, workspace(208L), season, "행사 지원", "박운영", now)

        it("무료 발급은 요청 없이 패스만 만든다") {
            openRequest(null)
            activePass(false)
            val saved = savePass()

            issueFree() shouldBe 91L

            with(saved.captured) {
                this.user shouldBe user
                this.season shouldBe season
                this.request shouldBe null
                workspaceId shouldBe 208L
                workspaceName shouldBe "컴공 주점 208"
                issuedAt shouldBe now
                issuedBy shouldBe "박운영"
                issuedReason shouldBe "행사 지원"
            }
            verify(exactly = 1) {
                eventPublisher.publishEvent(mail(FestivalPassMailType.ISSUED_FREE, 208L, 0, null))
            }
        }

        it("확인 중인 입금이 있으면 무료로 발급하지 않는다") {
            openRequest(request(FestivalPassRequestStatus.REQUESTED))
            activePass(false)

            shouldThrow<CustomException> { issueFree() }
                .errorCode shouldBe ErrorCode.FESTIVAL_PASS_REQUEST_OPEN

            verify(exactly = 0) { passRepository.saveAndFlush(any()) }
            verify(exactly = 0) { eventPublisher.publishEvent(any<Any>()) }
        }

        it("이미 패스가 있으면 발급하지 않는다") {
            openRequest(null)
            activePass(true)

            shouldThrow<CustomException> { issueFree() }
                .errorCode shouldBe ErrorCode.FESTIVAL_PASS_ALREADY_ACTIVE

            verify(exactly = 0) { passRepository.saveAndFlush(any()) }
        }
    }

    describe("refundPass") {
        it("발급한 뒤에 환불하면 패스를 끄고 요청을 환불로 남긴다") {
            val found = found(FestivalPassRequestStatus.ISSUED)
            val issued = pass(found)
            every { passRepository.findByIdForUpdate(91L) } returns issued

            sut.refundPass(91L, "축제가 취소됨", "박운영", now)

            issued.revokedAt shouldBe now
            issued.revokedBy shouldBe "박운영"
            issued.revokedReason shouldBe "축제가 취소됨"
            found.status shouldBe FestivalPassRequestStatus.REFUNDED
            found.amount shouldBe 4500
            found.handledAt shouldBe now
            found.handledBy shouldBe "박운영"
            found.handledReason shouldBe "축제가 취소됨"
            verifyOrder {
                passRepository.findByIdForUpdate(91L)
                requestRepository.findByIdForUpdate(77L)
            }
            verify(exactly = 1) {
                eventPublisher.publishEvent(mail(FestivalPassMailType.PASS_REFUNDED, 208L, 4500, "K207"))
            }
        }

        it("무료 패스는 돌려줄 돈이 없어 환불하지 않는다") {
            val issued = pass(null)
            every { passRepository.findByIdForUpdate(91L) } returns issued

            shouldThrow<CustomException> { sut.refundPass(91L, "축제가 취소됨", "박운영", now) }
                .errorCode shouldBe ErrorCode.FESTIVAL_PASS_NOT_PAID

            issued.revokedAt shouldBe null
            verify(exactly = 0) { eventPublisher.publishEvent(any<Any>()) }
        }

        it("이미 취소하거나 환불한 패스는 다시 환불하지 않는다") {
            val found = found(FestivalPassRequestStatus.REVOKED)
            val issued = pass(found).apply { revokedAt = now.minusHours(1) }
            every { passRepository.findByIdForUpdate(91L) } returns issued

            shouldThrow<CustomException> { sut.refundPass(91L, "축제가 취소됨", "박운영", now) }
                .errorCode shouldBe ErrorCode.FESTIVAL_PASS_REQUEST_ALREADY_HANDLED

            issued.revokedAt shouldBe now.minusHours(1)
            found.status shouldBe FestivalPassRequestStatus.REVOKED
            verify(exactly = 0) { eventPublisher.publishEvent(any<Any>()) }
        }

        it("없는 패스면 없다고 한다") {
            every { passRepository.findByIdForUpdate(92L) } returns null

            shouldThrow<CustomException> { sut.refundPass(92L, "축제가 취소됨", "박운영", now) }
                .errorCode shouldBe ErrorCode.FESTIVAL_PASS_NOT_FOUND
        }
    }

    describe("revoke") {
        it("돈 낸 패스를 취소하면 요청도 취소로 바뀐다") {
            val found = found(FestivalPassRequestStatus.ISSUED)
            val issued = pass(found)
            every { passRepository.findByIdForUpdate(91L) } returns issued

            sut.revoke(91L, "잘못 발급", "박운영", now)

            issued.revokedAt shouldBe now
            issued.revokedBy shouldBe "박운영"
            issued.revokedReason shouldBe "잘못 발급"
            found.status shouldBe FestivalPassRequestStatus.REVOKED
            found.handledAt shouldBe now
            found.handledBy shouldBe "박운영"
            found.handledReason shouldBe "잘못 발급"
            verifyOrder {
                passRepository.findByIdForUpdate(91L)
                requestRepository.findByIdForUpdate(77L)
            }
            verify(exactly = 1) {
                eventPublisher.publishEvent(mail(FestivalPassMailType.REVOKED, 208L, 4500, "K207"))
            }
        }

        it("무료 패스를 취소하면 금액 없이 알린다") {
            val issued = pass(null)
            every { passRepository.findByIdForUpdate(91L) } returns issued

            sut.revoke(91L, "잘못 발급", "박운영", now)

            issued.revokedAt shouldBe now
            verify(exactly = 0) { requestRepository.findByIdForUpdate(any()) }
            verify(exactly = 1) {
                eventPublisher.publishEvent(mail(FestivalPassMailType.REVOKED, 208L, 0, null))
            }
        }

        it("이미 취소한 패스는 다시 취소하지 않는다") {
            val issued = pass(null).apply { revokedAt = now.minusHours(1) }
            every { passRepository.findByIdForUpdate(91L) } returns issued

            shouldThrow<CustomException> { sut.revoke(91L, "잘못 발급", "박운영", now) }
                .errorCode shouldBe ErrorCode.FESTIVAL_PASS_REQUEST_ALREADY_HANDLED

            issued.revokedAt shouldBe now.minusHours(1)
            verify(exactly = 0) { eventPublisher.publishEvent(any<Any>()) }
        }

        it("없는 패스면 없다고 한다") {
            every { passRepository.findByIdForUpdate(92L) } returns null

            shouldThrow<CustomException> { sut.revoke(92L, "잘못 발급", "박운영", now) }
                .errorCode shouldBe ErrorCode.FESTIVAL_PASS_NOT_FOUND
        }
    }
})

private fun BaseEntity.setId(id: Long) {
    BaseEntity::class.java.getDeclaredField("id").apply { isAccessible = true }.set(this, id)
}
