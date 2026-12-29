package com.kioschool.kioschoolapi.domain.recap.facade

import com.kioschool.kioschoolapi.domain.festival.dto.FestivalDayDto
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalDto
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalPhase
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalSource
import com.kioschool.kioschoolapi.domain.festival.service.FestivalFinder
import com.kioschool.kioschoolapi.domain.festivalpass.repository.FestivalPassRepository
import com.kioschool.kioschoolapi.domain.festivalpass.service.fixturePass
import com.kioschool.kioschoolapi.domain.recap.entity.FestivalRecap
import com.kioschool.kioschoolapi.domain.recap.service.RecapService
import com.kioschool.kioschoolapi.domain.workspace.repository.WorkspaceRepository
import com.kioschool.kioschoolapi.factory.SampleEntity
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.mockk.*
import org.springframework.dao.DataIntegrityViolationException
import java.time.LocalDate

class RecapRegistrarTest : DescribeSpec({
    val festivalFinder = mockk<FestivalFinder>()
    val recapService = mockk<RecapService>()
    val passRepository = mockk<FestivalPassRepository>()
    val workspaceRepository = mockk<WorkspaceRepository>()
    val sut = RecapRegistrar(festivalFinder, recapService, passRepository, workspaceRepository)

    val date = LocalDate.of(2027, 5, 20)
    val now = date.plusDays(3).atTime(9, 20)
    val workspace = SampleEntity.newWorkspace(1)

    fun festival(startDate: LocalDate = date, phase: FestivalPhase = FestivalPhase.ENDED, orderCount: Int = 30) = FestivalDto(
        startDate, startDate.plusDays(2), FestivalSource.PLANNED, phase,
        listOf(FestivalDayDto(startDate, orderCount, true), FestivalDayDto(startDate.plusDays(2), 0, true))
    )

    fun recap(startDate: LocalDate = date) = FestivalRecap(workspace, startDate, startDate.plusDays(2), true, "token")

    afterEach { clearAllMocks() }

    describe("register") {
        it("끝난 축제를 등록한다") {
            val saved = recap()
            every { festivalFinder.find(1, now) } returns listOf(festival())
            every { recapService.register(workspace, date, date.plusDays(2), true) } returns saved

            sut.register(workspace, date, now) shouldBe saved
        }

        it("그날 시작한 축제가 없거나, 안 끝났거나, 주문이 없으면 거절한다") {
            mapOf(
                emptyList<FestivalDto>() to ErrorCode.FESTIVAL_NOT_FOUND,
                listOf(festival(phase = FestivalPhase.ONGOING)) to ErrorCode.FESTIVAL_NOT_ENDED,
                listOf(festival(orderCount = 0)) to ErrorCode.INVALID_INPUT
            ).forEach { (festivals, errorCode) ->
                every { festivalFinder.find(1, now) } returns festivals

                shouldThrow<CustomException> { sut.register(workspace, date, now) }.errorCode shouldBe errorCode
            }
        }

        it("두 번 눌러 겹치면 먼저 등록된 것을 준다") {
            val saved = recap()
            every { festivalFinder.find(1, now) } returns listOf(festival())
            every { recapService.register(any(), any(), any(), any()) } throws DataIntegrityViolationException("duplicate")
            every { recapService.find(1, date) } returns saved

            sut.register(workspace, date, now) shouldBe saved
        }
    }

    describe("registerEnded") {
        val pass = fixturePass(1)

        beforeEach {
            every { passRepository.findAllIssuedInSeasonsBetween(date.minusDays(4), date.plusDays(3)) } returns listOf(pass)
            every { workspaceRepository.findAllByOwnerId(pass.user.id) } returns listOf(workspace)
            every { recapService.register(any(), any(), any(), any()) } returns recap()
        }

        it("패스가 있는 계정의 주점에서 일주일 안에 끝난 축제를 등록한다") {
            every { festivalFinder.find(1, now) } returns listOf(
                festival(date.minusDays(20)), festival(), festival(date.plusDays(3), FestivalPhase.ONGOING)
            )

            sut.registerEnded(now)

            verify(exactly = 1) { recapService.register(any(), any(), any(), any()) }
            verify { recapService.register(workspace, date, date.plusDays(2), false) }
        }

        it("주문이 없는 축제는 등록하지 않는다") {
            every { festivalFinder.find(1, now) } returns listOf(festival(orderCount = 0))

            sut.registerEnded(now)

            verify { recapService wasNot Called }
        }

        it("패스 기간이 끝난 뒤에 시작한 축제는 등록하지 않는다") {
            val july = LocalDate.of(2027, 7, 1)
            val later = july.plusDays(3).atTime(9, 20)
            every { passRepository.findAllIssuedInSeasonsBetween(any(), any()) } returns listOf(pass)
            every { festivalFinder.find(1, later) } returns listOf(festival(july.minusDays(1)), festival(july))

            sut.registerEnded(later)

            verify(exactly = 1) { recapService.register(any(), any(), any(), any()) }
            verify { recapService.register(workspace, july.minusDays(1), july.plusDays(1), false) }
        }

        it("한 주점이 실패해도 나머지는 등록한다") {
            val broken = SampleEntity.newWorkspace(2)
            every { workspaceRepository.findAllByOwnerId(pass.user.id) } returns listOf(broken, workspace)
            every { festivalFinder.find(2, now) } throws IllegalStateException("broken")
            every { festivalFinder.find(1, now) } returns listOf(festival())

            sut.registerEnded(now)

            verify { recapService.register(workspace, date, date.plusDays(2), false) }
        }
    }
})
