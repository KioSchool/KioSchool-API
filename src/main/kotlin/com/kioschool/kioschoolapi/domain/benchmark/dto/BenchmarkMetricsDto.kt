package com.kioschool.kioschoolapi.domain.benchmark.dto

import com.kioschool.kioschoolapi.domain.benchmark.enums.BenchmarkGroupCode
import com.kioschool.kioschoolapi.domain.benchmark.enums.BenchmarkMetric
import com.kioschool.kioschoolapi.domain.benchmark.enums.BenchmarkSide
import com.kioschool.kioschoolapi.global.common.enums.UnavailableReason

data class BenchmarkMetricsDto(val metrics: List<BenchmarkMetricDto>)

/** 돈은 원, 시간은 분, 변화는 0~1 비율. */
data class BenchmarkMetricDto(
    val metric: BenchmarkMetric,
    val value: Number?,
    val groups: List<BenchmarkComparisonDto>,
    val unavailableReason: UnavailableReason?
)

/** workspaceCount와 rank는 우리를 넣고 센다. differenceFromMedian은 우리 값 − 다른 주점의 가운데 값. */
data class BenchmarkComparisonDto(
    val group: BenchmarkGroupCode,
    val workspaceCount: Int?,
    val rank: Int?,
    val differenceFromMedian: Number?,
    val side: BenchmarkSide?,
    val percent: Int?,
    val unavailableReason: UnavailableReason?
)
