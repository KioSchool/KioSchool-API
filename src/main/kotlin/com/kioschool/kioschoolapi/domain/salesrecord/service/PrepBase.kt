package com.kioschool.kioschoolapi.domain.salesrecord.service

import com.kioschool.kioschoolapi.domain.order.entity.Order
import com.kioschool.kioschoolapi.domain.salesrecord.dto.SoldOutItemDto
import java.time.LocalDate
import java.time.LocalDateTime

/** 준비할 개수의 바탕이 되는 영업일의 기록. orders는 한 건 이상이다. */
data class PrepBase(
    val date: LocalDate,
    val closed: Boolean,
    val orders: List<Order>,
    val soldOuts: List<SoldOutItemDto>
) {
    val orderTimes: List<LocalDateTime> = orders.map { it.createdAt!! }
    val openingHours: OpeningHours = OpeningHours.of(orderTimes)
}
