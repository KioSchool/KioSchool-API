package com.kioschool.kioschoolapi.domain.salesrecord.dto

import com.kioschool.kioschoolapi.global.common.enums.UnavailableReason
import java.time.LocalDate
import java.time.LocalDateTime

data class TableUsageDto(
    val date: LocalDate,
    val tableCount: Int,
    val slots: List<TableSlotDto>,
    val maxUsedTables: Int,
    val peakFrom: LocalDateTime?,
    val peakUntil: LocalDateTime?,
    val stay: StayDto,
    val full: FullTablesDto
)

data class TableSlotDto(
    val startAt: LocalDateTime,
    val usedTables: Int
)

/** sessionCount는 직접 끝낸 이용의 수. */
data class StayDto(
    val medianMinutes: Int?,
    val sessionCount: Int,
    val unavailableReason: UnavailableReason?
)

/** 모든 테이블을 쓴 시간과, 그동안 난 자리, 그중 바로 다시 찬 자리. */
data class FullTablesDto(
    val minutes: Int?,
    val freedCount: Int?,
    val refilledCount: Int?,
    val unavailableReason: UnavailableReason?
)
