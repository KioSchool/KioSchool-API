package com.kioschool.kioschoolapi.domain.benchmark.dto

import com.kioschool.kioschoolapi.global.common.enums.UnavailableReason

/** revenuePerExtraTable과 lastDayGrowth는 2026년 축제를 조사해 적어 둔 값이라 다음 조사 때 사람이 고친다. */
data class DailySalesDto(
    val rows: List<DailySalesRowDto>,
    /** 테이블이 하나 더 많은 주점이 하루에 더 판 금액. */
    val revenuePerExtraTable: Int = 50_000,
    val lastDayGrowth: LastDayGrowthDto = LastDayGrowthDto()
)

data class DailySalesRowDto(
    val tableCount: Int,
    val workspaceCount: Int,
    val revenue: DailySalesRangeDto?,
    val orders: DailySalesRangeDto?,
    val unavailableReason: UnavailableReason?
)

data class DailySalesRangeDto(
    val p25: Long,
    val median: Long,
    val p75: Long
)

/** 전날 테이블을 80% 넘게 쓴 주점의 마지막 날 매출 변화. 테이블을 더 놓은 주점과 그대로 둔 주점. */
data class LastDayGrowthDto(
    val moreTables: Double = 0.41,
    val sameTables: Double = 0.12,
    val moreTablesCount: Int = 6,
    val sameTablesCount: Int = 41
)
