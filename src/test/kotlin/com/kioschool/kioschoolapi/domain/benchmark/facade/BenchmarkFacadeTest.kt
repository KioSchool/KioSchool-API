package com.kioschool.kioschoolapi.domain.benchmark.facade

import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkAvailabilityDto
import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkMetricsDto
import com.kioschool.kioschoolapi.domain.benchmark.enums.BenchmarkMetric
import com.kioschool.kioschoolapi.domain.benchmark.service.BenchmarkService
import com.kioschool.kioschoolapi.domain.festivalpass.facade.FestivalPassGate
import com.kioschool.kioschoolapi.domain.workspace.service.WorkspaceService
import com.kioschool.kioschoolapi.factory.SampleEntity
import com.kioschool.kioschoolapi.global.common.util.BusinessPeriod
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.mockk.*
import java.time.LocalDate

class BenchmarkFacadeTest : DescribeSpec({
    val workspaceService = mockk<WorkspaceService>()
    val festivalPassGate = mockk<FestivalPassGate>()
    val benchmarkService = mockk<BenchmarkService>()
    val sut = BenchmarkFacade(workspaceService, festivalPassGate, benchmarkService)

    val date = LocalDate.of(2027, 5, 20)

    afterTest { clearAllMocks() }

    describe("getAvailability") {
        it("접근할 수 없는 주점이면 기록을 읽지 않는다") {
            every { workspaceService.checkAccessible("admin", 1L) } throws
                CustomException(ErrorCode.WORKSPACE_INACCESSIBLE)

            shouldThrow<CustomException> { sut.getAvailability("admin", 1L, date) }
                .errorCode shouldBe ErrorCode.WORKSPACE_INACCESSIBLE

            verify(exactly = 0) { benchmarkService.getAvailability(any(), any(), any()) }
        }

        it("접근할 수 있으면 그 주점과 날짜로 읽어 준다") {
            val workspace = SampleEntity.newWorkspace(1)
            val availability = BenchmarkAvailabilityDto(emptyList())
            every { workspaceService.checkAccessible("admin", 1L) } just Runs
            every { workspaceService.getWorkspace(1L) } returns workspace
            every { benchmarkService.getAvailability(workspace, date, any()) } returns availability

            sut.getAvailability("admin", 1L, date) shouldBe availability
        }
    }

    describe("compare") {
        val period = BusinessPeriod(date, date.plusDays(2))
        val metric = BenchmarkMetric.AVERAGE_ORDER_AMOUNT

        it("패스가 없으면 기록을 읽지 않는다") {
            every { festivalPassGate.open("admin", 1L, period) } throws CustomException(ErrorCode.FESTIVAL_PASS_REQUIRED)

            shouldThrow<CustomException> { sut.compare("admin", 1L, period, listOf(metric)) }
                .errorCode shouldBe ErrorCode.FESTIVAL_PASS_REQUIRED

            verify { benchmarkService wasNot Called }
        }

        it("패스가 있으면 비교하고, 같은 지표를 두 번 보내도 한 번만 준다") {
            val workspace = SampleEntity.newWorkspace(1)
            val metrics = BenchmarkMetricsDto(emptyList())
            every { festivalPassGate.open("admin", 1L, period) } returns workspace
            every { benchmarkService.compare(workspace, period, listOf(metric), any()) } returns metrics

            sut.compare("admin", 1L, period, listOf(metric, metric)) shouldBe metrics
        }
    }
})
