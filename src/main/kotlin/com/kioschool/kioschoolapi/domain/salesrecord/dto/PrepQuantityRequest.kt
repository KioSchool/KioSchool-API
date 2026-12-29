package com.kioschool.kioschoolapi.domain.salesrecord.dto

import com.kioschool.kioschoolapi.global.common.util.BusinessDay
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import java.time.LocalDate
import java.time.LocalDateTime

/** 준비할 날. null인 값은 서버가 시작값을 정한다. */
data class PrepQuantityRequest(
    val date: LocalDate,
    val openAt: LocalDateTime?,
    val closeAt: LocalDateTime?,
    val expectedOrders: Int?
) {
    init {
        val businessDay = BusinessDay.startOf(date)..BusinessDay.endOf(date)
        if (listOfNotNull(openAt, closeAt).any { it !in businessDay }) {
            throw CustomException(ErrorCode.INVALID_INPUT, "여는 시각과 닫는 시각은 그날 오전 9시부터 다음 날 오전 9시까지입니다.")
        }
        if (expectedOrders != null && expectedOrders !in 0..MAX_EXPECTED_ORDERS) {
            throw CustomException(ErrorCode.INVALID_INPUT, "예상 주문 수는 0건부터 ${MAX_EXPECTED_ORDERS}건까지입니다.")
        }
    }

    companion object {
        private const val MAX_EXPECTED_ORDERS = 10_000
    }
}
