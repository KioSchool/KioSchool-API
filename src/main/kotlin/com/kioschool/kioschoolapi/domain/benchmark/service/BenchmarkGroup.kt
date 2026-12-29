package com.kioschool.kioschoolapi.domain.benchmark.service

import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkDay
import com.kioschool.kioschoolapi.domain.benchmark.enums.BenchmarkGroupCode

/**
 * 비교할 주점들의 하루하루. 우리도 조건에 맞으면 들어 있다.
 * 주점 수와 등수는 우리를 넣고 세지만, 중앙값과 백분위는 우리를 빼고 계산해야 한다.
 */
data class BenchmarkGroup(
    val code: BenchmarkGroupCode,
    val days: List<BenchmarkDay>,
    val tableCountFrom: Int? = null,
    val tableCountTo: Int? = null
) {
    val workspaceCount: Int = days.distinctBy { it.workspaceId }.size
    val hasEnoughWorkspaces: Boolean = workspaceCount >= MIN_WORKSPACES

    companion object {
        private const val MIN_WORKSPACES = 10
    }
}
