package com.kioschool.kioschoolapi.domain.benchmark.facade

import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkAvailabilityDto
import com.kioschool.kioschoolapi.domain.benchmark.service.BenchmarkService
import com.kioschool.kioschoolapi.domain.workspace.service.WorkspaceService
import org.springframework.stereotype.Component
import java.time.LocalDate
import java.time.LocalDateTime

@Component
class BenchmarkFacade(
    private val workspaceService: WorkspaceService,
    private val benchmarkService: BenchmarkService
) {
    fun getAvailability(username: String, workspaceId: Long, date: LocalDate?): BenchmarkAvailabilityDto {
        workspaceService.checkAccessible(username, workspaceId)
        return benchmarkService.getAvailability(workspaceService.getWorkspace(workspaceId), date, LocalDateTime.now())
    }
}
