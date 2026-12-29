package com.kioschool.kioschoolapi.domain.salesrecord.service

import com.kioschool.kioschoolapi.domain.salesrecord.dto.HourlyServingTimeDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.ServingTimesDto
import com.kioschool.kioschoolapi.factory.SampleEntity.SalesItem
import com.kioschool.kioschoolapi.factory.SampleEntity.newSalesOrder
import com.kioschool.kioschoolapi.global.common.enums.UnavailableReason
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import java.time.LocalDate

class ServingTimesCalculatorTest : DescribeSpec({
    val day = LocalDate.of(2027, 5, 20)

    // 19시에 6건(5분), 자정을 넘긴 0시에 4건(11분)
    val orders = (1L..6L).map { newSalesOrder(it, day.atTime(19, it.toInt()), SalesItem(11)) } +
        (7L..10L).map { newSalesOrder(it, day.plusDays(1).atTime(0, it.toInt()), SalesItem(11)) }
    val servedAt = orders.associate { it.id to it.createdAt!!.plusMinutes(if (it.id <= 6) 5 else 11) }

    it("하루와, 주문이 들어온 시간마다 가운데 값을 준다") {
        ServingTimesCalculator.calculate(day, orders, servedAt) shouldBe ServingTimesDto(
            day, 5, 10,
            listOf(
                HourlyServingTimeDto(day.atTime(19, 0), 5, 6),
                HourlyServingTimeDto(day.plusDays(1).atTime(0, 0), 11, 4)
            ),
            null
        )
    }

    it("1분이 안 되거나 90분이 넘은 주문은 빼고 센다. 10건이 안 되면 시간을 주지 않는다") {
        val withTooLate = servedAt + (1L to orders.first().createdAt!!.plusMinutes(91))

        ServingTimesCalculator.calculate(day, orders, withTooLate) shouldBe
            ServingTimesDto(day, null, 9, emptyList(), UnavailableReason.NOT_ENOUGH_RECORDS)
    }

    it("주문이 없던 날이면 NO_ORDERS다") {
        ServingTimesCalculator.calculate(day, emptyList(), emptyMap()).unavailableReason shouldBe UnavailableReason.NO_ORDERS
    }
})
