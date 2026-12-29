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

    /** 중앙값과 백분위를 계산할 때 쓰는, 우리를 뺀 주점마다의 하루하루. */
    fun daysByOtherWorkspace(workspaceId: Long): List<List<BenchmarkDay>> =
        days.filter { it.workspaceId != workspaceId }.groupBy { it.workspaceId }.values.toList()

    companion object {
        private const val MIN_WORKSPACES = 10
    }
}
