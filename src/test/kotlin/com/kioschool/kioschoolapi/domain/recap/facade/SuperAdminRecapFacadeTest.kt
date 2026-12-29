package com.kioschool.kioschoolapi.domain.recap.facade

import com.kioschool.kioschoolapi.domain.festivalpass.repository.FestivalPassSeasonRepository
import com.kioschool.kioschoolapi.domain.festivalpass.service.fixtureSeason
import com.kioschool.kioschoolapi.domain.recap.entity.FestivalRecap
import com.kioschool.kioschoolapi.domain.recap.enums.RecapStatus
import com.kioschool.kioschoolapi.domain.recap.service.RecapService
import com.kioschool.kioschoolapi.domain.workspace.service.WorkspaceService
import com.kioschool.kioschoolapi.factory.SampleEntity
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.mockk.*
import java.time.LocalDate
import java.time.LocalDateTime

class SuperAdminRecapFacadeTest : DescribeSpec({
    val recapService = mockk<RecapService>()
    val registrar = mockk<RecapRegistrar>()
    val workspaceService = mockk<WorkspaceService>()
    val seasonRepository = mockk<FestivalPassSeasonRepository>()
    val sut = SuperAdminRecapFacade(recapService, registrar, workspaceService, seasonRepository)

    val date = LocalDate.of(2027, 5, 20)
    val workspace = SampleEntity.newWorkspace(1)
    fun recap() = FestivalRecap(workspace, date, date.plusDays(2), false, "token")

    afterEach { clearAllMocks() }

    it("시즌의 RECAP을 어디까지 됐는지와 함께 준다") {
        every { seasonRepository.findByCode("2027-SPRING") } returns fixtureSeason
        every { recapService.findAll(fixtureSeason.startsOn, fixtureSeason.endsOn) } returns listOf(
            recap().apply { leasedUntil = LocalDateTime.now().plusMinutes(5) },
            recap().apply { status = RecapStatus.FAILED; failureReason = "주문 기록이 없음" }
        )

        sut.getRecaps("2027-SPRING").map { listOf(it.workspaceId, it.status, it.working, it.failureReason) } shouldBe listOf(
            listOf(1L, RecapStatus.CREATING, true, null),
            listOf(1L, RecapStatus.FAILED, false, "주문 기록이 없음")
        )
    }

    it("없는 시즌이면 거절한다") {
        every { seasonRepository.findByCode("2020-SPRING") } returns null

        shouldThrow<CustomException> { sut.getRecaps("2020-SPRING") }.errorCode shouldBe ErrorCode.FESTIVAL_PASS_NOT_ON_SALE
    }

    it("패스가 없는 주점도 만들어 볼 수 있다") {
        every { workspaceService.getWorkspace(1) } returns workspace
        every { registrar.register(workspace, date, any()) } returns recap()

        sut.create(1, date).status shouldBe RecapStatus.CREATING
    }
})
