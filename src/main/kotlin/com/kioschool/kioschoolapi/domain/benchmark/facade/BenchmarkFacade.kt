package com.kioschool.kioschoolapi.domain.benchmark.facade

import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkAvailabilityDto
import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkMetricsDto
import com.kioschool.kioschoolapi.domain.benchmark.enums.BenchmarkMetric
import com.kioschool.kioschoolapi.domain.benchmark.service.BenchmarkService
import com.kioschool.kioschoolapi.domain.festivalpass.facade.FestivalPassGate
import com.kioschool.kioschoolapi.domain.workspace.service.WorkspaceService
import com.kioschool.kioschoolapi.global.common.util.BusinessPeriod
import org.springframework.stereotype.Component
import java.time.LocalDate
import java.time.LocalDateTime

@Component
class BenchmarkFacade(
    private val workspaceService: WorkspaceService,
    private val festivalPassGate: FestivalPassGate,
    private val benchmarkService: BenchmarkService
) {
    fun getAvailability(username: String, workspaceId: Long, date: LocalDate?): BenchmarkAvailabilityDto {
        workspaceService.checkAccessible(username, workspaceId)
        return benchmarkService.getAvailability(workspaceService.getWorkspace(workspaceId), date, LocalDateTime.now())
    }

    fun compare(
        username: String,
        workspaceId: Long,
        period: BusinessPeriod,
        metrics: List<BenchmarkMetric>
    ): BenchmarkMetricsDto {
        val workspace = festivalPassGate.open(username, workspaceId, period)
        return benchmarkService.compare(workspace, period, metrics.distinct(), LocalDateTime.now())
    }
}
