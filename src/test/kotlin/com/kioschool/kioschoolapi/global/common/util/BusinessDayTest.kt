package com.kioschool.kioschoolapi.global.common.util

import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import java.time.LocalDate

class BusinessDayTest : DescribeSpec({
    val day = LocalDate.of(2027, 5, 20)

    it("오전 9시 전은 전날 영업일이다") {
        BusinessDay.of(day.plusDays(1).atTime(8, 59, 59)) shouldBe day
        BusinessDay.of(day.atTime(9, 0)) shouldBe day
    }

    it("영업일은 9시부터 다음 날 9시까지다") {
        BusinessDay.startOf(day) shouldBe day.atTime(9, 0)
        BusinessDay.endOf(day) shouldBe day.plusDays(1).atTime(9, 0)
    }
})
