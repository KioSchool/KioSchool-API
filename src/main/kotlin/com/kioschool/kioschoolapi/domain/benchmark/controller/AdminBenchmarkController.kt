package com.kioschool.kioschoolapi.domain.benchmark.controller

import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkAvailabilityDto
import com.kioschool.kioschoolapi.domain.benchmark.facade.BenchmarkFacade
import com.kioschool.kioschoolapi.global.security.annotation.AdminUsername
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.format.annotation.DateTimeFormat
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.time.LocalDate

@Tag(name = "Admin Benchmark Controller", description = "다른 주점과 비교")
@RestController
@RequestMapping("/admin/benchmarks")
class AdminBenchmarkController(
    private val benchmarkFacade: BenchmarkFacade
) {
    @Operation(
        summary = "비교할 수 있는 주점 수 조회",
        description = "같은 날 영업한 주점, 테이블 수가 비슷한 주점, 지금까지 모든 주점이 몇 곳인지 반환합니다. 날짜를 비우면 같은 날은 뺍니다."
    )
    @GetMapping("/availability")
    fun getAvailability(
        @AdminUsername username: String,
        @RequestParam workspaceId: Long,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) date: LocalDate?
    ): BenchmarkAvailabilityDto = benchmarkFacade.getAvailability(username, workspaceId, date)
}
