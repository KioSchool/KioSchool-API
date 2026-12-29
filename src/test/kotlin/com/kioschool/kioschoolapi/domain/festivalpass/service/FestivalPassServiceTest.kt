package com.kioschool.kioschoolapi.domain.festivalpass.service

import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPass
import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPassRequest
import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPassSeason
import com.kioschool.kioschoolapi.domain.festivalpass.enums.FestivalPassRequestStatus
import com.kioschool.kioschoolapi.domain.festivalpass.enums.FestivalPassStatus
import com.kioschool.kioschoolapi.domain.festivalpass.property.FestivalPassProperties
import com.kioschool.kioschoolapi.domain.festivalpass.repository.FestivalPassRepository
import com.kioschool.kioschoolapi.domain.festivalpass.repository.FestivalPassRequestRepository
import com.kioschool.kioschoolapi.domain.festivalpass.repository.FestivalPassSeasonRepository
import com.kioschool.kioschoolapi.domain.user.entity.User
import com.kioschool.kioschoolapi.domain.workspace.entity.Workspace
import com.kioschool.kioschoolapi.domain.workspace.entity.WorkspaceSetting
import com.kioschool.kioschoolapi.factory.SampleEntity
import com.kioschool.kioschoolapi.global.common.enums.UserRole
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import io.kotest.assertions.throwables.shouldNotThrowAny
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.mockk.clearMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.time.LocalDate
import java.time.LocalDateTime

class FestivalPassServiceTest : DescribeSpec({
    val seasonRepository = mockk<FestivalPassSeasonRepository>()
    val requestRepository = mockk<FestivalPassRequestRepository>()
    val passRepository = mockk<FestivalPassRepository>()
    val properties = FestivalPassProperties()
    val sut = FestivalPassService(seasonRepository, requestRepository, passRepository, properties)

    // 시즌과 계정 ID를 다르게 둬야 두 인자를 바꿔 넘긴 것이 드러난다
    val user = fixtureUser(41L)
    val spring = FestivalPassSeason(
        code = "2027-SPRING",
        startsOn = LocalDate.of(2027, 1, 1),
        endsOn = LocalDate.of(2027, 6, 30),
        onSaleFrom = LocalDate.of(2027, 5, 1),
        price = 4900,
        regularPrice = 9900,
        refundPolicyVersion = "2027-01"
    ).apply { fixtureId(3L) }

    fun at(month: Int, day: Int, hour: Int, minute: Int = 0) = LocalDateTime.of(2027, month, day, hour, minute)

    fun springRow() {
        every {
            seasonRepository.findFirstByStartsOnLessThanEqualAndEndsOnGreaterThanEqual(any(), any())
        } answers {
            spring.takeIf { firstArg<LocalDate>() in spring.startsOn..spring.endsOn }
        }
    }

    fun openRequest(status: FestivalPassRequestStatus) {
        every {
            requestRepository.findFirstByUserIdAndSeasonIdAndStatusIn(
                user.id, spring.id, FestivalPassRequestStatus.OPEN
            )
        } returns FestivalPassRequest(
            user = user,
            season = spring,
            workspaceId = 207L,
            workspaceName = "컴공 주점",
            amount = 4900,
            depositorName = "K207",
            status = status,
            source = "TABLE_LIMIT",
            refundPolicyVersion = "2027-01",
            phase = null,
            requestedAt = at(5, 20, 12, 12),
            lastSubmittedAt = at(5, 20, 12, 12)
        )
    }

    fun springPass() = FestivalPass(
        user = user,
        season = spring,
        request = null,
        workspaceId = 207L,
        workspaceName = "컴공 주점",
        issuedAt = at(5, 20, 14),
        issuedBy = "관리자"
    )

    beforeTest {
        clearMocks(seasonRepository, requestRepository, passRepository)
        springRow()
        properties.account = FestivalPassProperties.Account().apply {
            bankName = "은행"
            bankCode = "999"
            accountNumber = "계좌"
            accountHolder = "예금주"
        }
        every { passRepository.findIssued(any()) } returns emptyList()
        every { requestRepository.findFirstByUserIdAndSeasonIdAndStatusIn(any(), any(), any()) } returns null
    }

    describe("getStatus") {
        it("파는 시즌이 없으면 팔지 않는 상태다") {
            every {
                seasonRepository.findFirstByStartsOnLessThanEqualAndEndsOnGreaterThanEqual(any(), any())
            } returns null

            val result = sut.getStatus(user, at(5, 20, 12))

            result.status shouldBe FestivalPassStatus.NOT_ON_SALE
            result.season shouldBe null
            result.price shouldBe null
            result.expiresOn shouldBe null
        }

        it("판매 시작 전이면 팔지 않는 상태다") {
            sut.getStatus(user, at(4, 30, 12)).status shouldBe FestivalPassStatus.NOT_ON_SALE
        }

        it("아무것도 없으면 살 수 있는 상태다") {
            val result = sut.getStatus(user, at(5, 20, 12))

            result.status shouldBe FestivalPassStatus.NONE
            result.price shouldBe 4900
            result.regularPrice shouldBe 9900
            result.expiresOn shouldBe LocalDate.of(2027, 6, 30)
            result.request shouldBe null
        }

        it("59분까지는 늦은 것이 아니다") {
            openRequest(FestivalPassRequestStatus.REQUESTED)

            val result = sut.getStatus(user, at(5, 20, 13, 11))

            result.status shouldBe FestivalPassStatus.REQUESTED
            result.request?.overdue shouldBe false
        }

        it("1시간이 되면 늦은 것이다") {
            openRequest(FestivalPassRequestStatus.REQUESTED)

            val result = sut.getStatus(user, at(5, 20, 13, 12))

            result.status shouldBe FestivalPassStatus.REQUESTED
            result.request?.overdue shouldBe true
        }

        it("입금 없음이면 늦음을 따로 알리지 않는다") {
            openRequest(FestivalPassRequestStatus.DEPOSIT_NOT_FOUND)

            val result = sut.getStatus(user, at(5, 20, 15))

            result.status shouldBe FestivalPassStatus.DEPOSIT_NOT_FOUND
            result.request?.overdue shouldBe false
        }

        it("발급되면 요청은 주지 않는다") {
            every { passRepository.findIssued(user.id) } returns listOf(springPass())
            openRequest(FestivalPassRequestStatus.REQUESTED)

            val result = sut.getStatus(user, at(5, 20, 15))

            result.status shouldBe FestivalPassStatus.ACTIVE
            result.issuedAt shouldNotBe null
            result.issuedSeasons shouldBe listOf("2027-SPRING")
            result.request shouldBe null
        }

        it("다른 시즌의 패스만 있으면 살 수 있는 상태다") {
            val fall = FestivalPassSeason(
                code = "2026-FALL",
                startsOn = LocalDate.of(2026, 7, 1),
                endsOn = LocalDate.of(2026, 12, 31),
                onSaleFrom = LocalDate.of(2026, 9, 1),
                price = 4900,
                regularPrice = 9900,
                refundPolicyVersion = "2026-07"
            ).apply { fixtureId(2L) }
            every { passRepository.findIssued(41L) } returns listOf(
                FestivalPass(
                    user = user,
                    season = fall,
                    request = null,
                    workspaceId = 207L,
                    workspaceName = "컴공 주점",
                    issuedAt = LocalDateTime.of(2026, 10, 2, 14, 0),
                    issuedBy = "관리자"
                )
            )

            val result = sut.getStatus(user, at(5, 20, 12))

            result.status shouldBe FestivalPassStatus.NONE
            result.issuedSeasons shouldBe listOf("2026-FALL")
            result.issuedAt shouldBe null
            verify { requestRepository.findFirstByUserIdAndSeasonIdAndStatusIn(41L, 3L, FestivalPassRequestStatus.OPEN) }
        }

        it("7월에도 봄 패스를 알려 준다") {
            every { passRepository.findIssued(user.id) } returns listOf(springPass())

            val result = sut.getStatus(user, at(7, 2, 12))

            result.status shouldBe FestivalPassStatus.NOT_ON_SALE
            result.issuedSeasons shouldBe listOf("2027-SPRING")
        }

        it("6월 30일 밤 장사는 봄이다") {
            val result = sut.getStatus(user, at(7, 1, 1))

            result.status shouldBe FestivalPassStatus.NONE
            result.season shouldBe "2027-SPRING"
        }
    }

    describe("계좌 설정") {
        val blanks = listOf<Pair<String, FestivalPassProperties.Account.() -> Unit>>(
            "은행 이름" to { bankName = "" },
            "은행 코드" to { bankCode = " " },
            "계좌번호" to { accountNumber = "" },
            "예금주" to { accountHolder = "" }
        )

        blanks.forEach { (label, blank) ->
            it("${label}이(가) 비어 있으면 파는 시즌이 없다") {
                properties.account.blank()

                sut.findSeasonOnSale(LocalDate.of(2027, 5, 20)) shouldBe null
                sut.getStatus(user, at(5, 20, 12)).status shouldBe FestivalPassStatus.NOT_ON_SALE
            }
        }

        it("계좌가 덜 설정되면 패스 없이 31개로 늘린다") {
            properties.account.accountNumber = ""
            val workspace = Workspace(
                name = "컴공 주점",
                owner = SampleEntity.userWithId(5L),
                workspaceSetting = WorkspaceSetting(),
                tableCount = 20
            )

            shouldNotThrowAny { sut.checkTableCount(user, workspace, 31, LocalDate.of(2027, 5, 20)) }
        }
    }

    describe("clearDepositorNames") {
        it("사람 이름 두 칸만 지우고 금액과 K207은 남긴다") {
            val request = FestivalPassRequest(
                user = user,
                season = spring,
                workspaceId = 207L,
                workspaceName = "컴공 주점",
                amount = 4900,
                depositorName = "K207",
                status = FestivalPassRequestStatus.ISSUED,
                source = "TABLE_LIMIT",
                refundPolicyVersion = "2027-01",
                phase = null,
                requestedAt = at(5, 20, 12, 12),
                lastSubmittedAt = at(5, 20, 12, 12)
            ).apply {
                reportedDepositorName = "김운영"
                bankDepositorName = "김은행"
            }
            every { requestRepository.findAllByUserId(user.id) } returns listOf(request)

            sut.clearDepositorNames(user)

            request.reportedDepositorName shouldBe null
            request.bankDepositorName shouldBe null
            request.depositorName shouldBe "K207"
            request.amount shouldBe 4900
            request.status shouldBe FestivalPassRequestStatus.ISSUED
        }
    }

    describe("checkUnlocked") {
        val owner = SampleEntity.userWithId(5L)
        val workspace = SampleEntity.workspaceWithId(207L)

        fun issued(result: Boolean) {
            every { passRepository.existsByUserIdAndSeasonCodeAndRevokedAtIsNull(any(), any()) } returns result
        }

        it("주인 계정이 그 시즌 패스를 가졌으면 멤버가 불러도 통과한다") {
            issued(true)

            sut.checkUnlocked(user, workspace, LocalDate.of(2027, 5, 20))

            verify { passRepository.existsByUserIdAndSeasonCodeAndRevokedAtIsNull(owner.id, "2027-SPRING") }
        }

        it("다른 시즌 날짜면 막는다") {
            issued(false)

            val exception = shouldThrow<CustomException> {
                sut.checkUnlocked(user, workspace, LocalDate.of(2026, 10, 2))
            }

            exception.errorCode shouldBe ErrorCode.FESTIVAL_PASS_REQUIRED
            verify { passRepository.existsByUserIdAndSeasonCodeAndRevokedAtIsNull(owner.id, "2026-FALL") }
        }

        it("슈퍼어드민은 조회 없이 통과한다") {
            val superAdmin = User(
                loginId = "super",
                loginPassword = "super",
                name = "super",
                email = null,
                role = UserRole.SUPER_ADMIN,
                members = mutableListOf()
            )

            sut.checkUnlocked(superAdmin, workspace, LocalDate.of(2027, 5, 20))

            verify(exactly = 0) { passRepository.existsByUserIdAndSeasonCodeAndRevokedAtIsNull(any(), any()) }
        }
    }

    describe("checkTableCount") {
        val today = LocalDate.of(2027, 5, 20)

        fun workspaceOf(tableCount: Int) = Workspace(
            name = "컴공 주점",
            owner = SampleEntity.userWithId(5L),
            workspaceSetting = WorkspaceSetting(),
            tableCount = tableCount
        )

        fun given(onSale: Boolean, hasPass: Boolean) {
            if (!onSale) {
                every {
                    seasonRepository.findFirstByStartsOnLessThanEqualAndEndsOnGreaterThanEqual(any(), any())
                } returns null
            }
            every { passRepository.existsByUserIdAndSeasonCodeAndRevokedAtIsNull(5L, "2027-SPRING") } returns hasPass
        }

        fun passes(current: Int, next: Int, onSale: Boolean = true, hasPass: Boolean = false) {
            given(onSale, hasPass)

            shouldNotThrowAny { sut.checkTableCount(user, workspaceOf(current), next, today) }
        }

        fun blocked(current: Int, next: Int) {
            given(onSale = true, hasPass = false)

            val exception = shouldThrow<CustomException> {
                sut.checkTableCount(user, workspaceOf(current), next, today)
            }

            exception.errorCode shouldBe ErrorCode.FESTIVAL_PASS_REQUIRED
        }

        it("30개까지는 시즌을 찾지도 않고 통과한다") {
            passes(20, 30)

            verify(exactly = 0) {
                seasonRepository.findFirstByStartsOnLessThanEqualAndEndsOnGreaterThanEqual(any(), any())
            }
        }

        it("패스 없이 31개로 늘리면 막는다") {
            blocked(20, 31)
        }

        it("패스가 있으면 31개로 늘린다") {
            passes(20, 31, hasPass = true)
        }

        it("파는 시즌이 없으면 31개로 늘린다") {
            passes(20, 31, onSale = false)
        }

        it("이미 45개면 그대로 저장한다") {
            passes(45, 45)
        }

        it("이미 45개면 40개로 줄인다") {
            passes(45, 40)
        }

        it("이미 45개여도 46개로 늘리면 막는다") {
            blocked(45, 46)
        }
    }
})
