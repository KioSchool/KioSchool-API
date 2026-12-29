package com.kioschool.kioschoolapi.domain.salesrecord.service

import com.kioschool.kioschoolapi.domain.order.entity.Order
import com.kioschool.kioschoolapi.domain.salesrecord.dto.HourlyServingTimeDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.ServingTimesDto
import com.kioschool.kioschoolapi.domain.statistics.service.MIN_DURATION_COUNT
import com.kioschool.kioschoolapi.domain.statistics.service.ServedTimeReader
import com.kioschool.kioschoolapi.domain.statistics.service.medianMinutes
import com.kioschool.kioschoolapi.global.common.enums.UnavailableReason
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/** 주문하고 음식이 나갈 때까지 걸린 시간을 하루와, 주문이 들어온 시간마다 구한다. */
object ServingTimesCalculator {
    /** orders는 그날의 취소 아닌 주문. */
    fun calculate(date: LocalDate, orders: List<Order>, servedAtByOrderId: Map<Long, LocalDateTime>): ServingTimesDto {
        val servingTimes = orders.mapNotNull { order ->
            ServedTimeReader.servingTimeOf(order, servedAtByOrderId)?.let { order.createdAt!! to it }
        }
        if (servingTimes.size < MIN_DURATION_COUNT) {
            val reason = if (orders.isEmpty()) UnavailableReason.NO_ORDERS else UnavailableReason.NOT_ENOUGH_RECORDS
            return ServingTimesDto(date, null, servingTimes.size, emptyList(), reason)
        }

        return ServingTimesDto(
            date = date,
            medianMinutes = servingTimes.map { (_, time) -> time }.medianMinutes(),
            orderCount = servingTimes.size,
            hours = servingTimes.groupBy({ (orderedAt, _) -> orderedAt.truncatedTo(ChronoUnit.HOURS) }, { (_, time) -> time })
                .toSortedMap()
                .map { (startAt, times) -> HourlyServingTimeDto(startAt, times.medianMinutes(), times.size) },
            unavailableReason = null
        )
    }
}
