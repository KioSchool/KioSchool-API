package com.kioschool.kioschoolapi.domain.benchmark.facade

import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkAvailabilityDto
import com.kioschool.kioschoolapi.domain.benchmark.service.BenchmarkService
import com.kioschool.kioschoolapi.domain.workspace.service.WorkspaceService
import com.kioschool.kioschoolapi.factory.SampleEntity
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.mockk.*
import java.time.LocalDate

class BenchmarkFacadeTest : DescribeSpec({
    val workspaceService = mockk<WorkspaceService>()
    val benchmarkService = mockk<BenchmarkService>()
    val sut = BenchmarkFacade(workspaceService, benchmarkService)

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
})
