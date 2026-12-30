package com.kioschool.kioschoolapi.global.common.util

import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import java.time.LocalDate
import java.time.LocalDateTime

/** 시작일과 마지막 날을 모두 포함한 영업일의 기간. */
data class BusinessPeriod(val startDate: LocalDate, val endDate: LocalDate) {
    init {
        if (endDate < startDate || endDate >= startDate.plusDays(MAX_DAYS)) {
            throw CustomException(ErrorCode.INVALID_INPUT, "기간은 하루부터 ${MAX_DAYS}일까지 고를 수 있습니다.")
        }
    }

    val dates: List<LocalDate> get() = startDate.datesUntil(endDate.plusDays(1)).toList()
    val startAt: LocalDateTime get() = BusinessDay.startOf(startDate)
    val endAt: LocalDateTime get() = BusinessDay.endOf(endDate)

    companion object {
        private const val MAX_DAYS = 14L
    }
}
