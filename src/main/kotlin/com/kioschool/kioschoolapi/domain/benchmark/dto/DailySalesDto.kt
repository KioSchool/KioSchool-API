package com.kioschool.kioschoolapi.domain.benchmark.dto

import com.kioschool.kioschoolapi.global.common.enums.UnavailableReason

/** revenuePerExtraTable과 lastDayGrowth는 DailySalesSurvey에 적어 둔 조사 값이다. */
data class DailySalesDto(
    val rows: List<DailySalesRowDto>,
    /** 테이블이 하나 더 많은 주점이 하루에 더 판 금액. */
    val revenuePerExtraTable: Int,
    val lastDayGrowth: LastDayGrowthDto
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
    val moreTables: Double,
    val sameTables: Double,
    val moreTablesCount: Int,
    val sameTablesCount: Int
)
