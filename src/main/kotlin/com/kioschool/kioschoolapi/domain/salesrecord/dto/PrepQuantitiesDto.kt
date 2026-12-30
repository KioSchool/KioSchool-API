package com.kioschool.kioschoolapi.domain.salesrecord.dto

import com.kioschool.kioschoolapi.domain.benchmark.enums.BenchmarkGroupCode
import com.kioschool.kioschoolapi.domain.salesrecord.enums.ExpectedOrdersBasis
import com.kioschool.kioschoolapi.global.common.enums.UnavailableReason
import java.time.LocalDate
import java.time.LocalDateTime

/** base가 null이면 앞선 영업일이 없는 첫날이고 menus가 비어 있다. */
data class PrepQuantitiesDto(
    val date: LocalDate,
    val openAt: LocalDateTime?,
    val closeAt: LocalDateTime?,
    val expectedOrders: Int?,
    val expectedOrdersBasis: ExpectedOrdersBasis?,
    val estimates: Estimates,
    val lastDayIncreaseShare: Double?,
    val base: PrepBaseDto?,
    val menus: List<PrepMenuDto>,
    val unavailableReason: UnavailableReason?
) {
    data class Estimates(
        val lastBusinessDay: LastBusinessDayEstimateDto,
        val similarTables: SimilarTablesEstimateDto
    )
}

data class LastBusinessDayEstimateDto(
    val orders: Int?,
    val unavailableReason: UnavailableReason?
)

data class SimilarTablesEstimateDto(
    val group: BenchmarkGroupCode,
    val orders: Int?,
    val workspaceCount: Int,
    val unavailableReason: UnavailableReason?
)

/** openAt과 closeAt은 주문 시각으로 어림한 영업시간이다. */
data class PrepBaseDto(
    val date: LocalDate,
    val closed: Boolean,
    val orderCount: Int,
    val firstOrderAt: LocalDateTime,
    val lastOrderAt: LocalDateTime,
    val openAt: LocalDateTime,
    val closeAt: LocalDateTime
)

/** shortageQuantity는 품절이 없었으면 0, 품절됐지만 기록이 모자라 모르면 null이다. */
data class PrepMenuDto(
    val productId: Long,
    val name: String,
    val soldQuantity: Int,
    val shortageQuantity: Int?,
    val recommendedQuantity: Int
)
