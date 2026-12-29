package com.kioschool.kioschoolapi.domain.benchmark.dto

import com.kioschool.kioschoolapi.domain.benchmark.enums.BenchmarkGroupCode
import com.kioschool.kioschoolapi.global.common.enums.UnavailableReason

data class BenchmarkAvailabilityDto(
    val groups: List<BenchmarkGroupDto>
)

data class BenchmarkGroupDto(
    val group: BenchmarkGroupCode,
    val workspaceCount: Int?,
    val tableCountFrom: Int?,
    val tableCountTo: Int?,
    val unavailableReason: UnavailableReason?
)
