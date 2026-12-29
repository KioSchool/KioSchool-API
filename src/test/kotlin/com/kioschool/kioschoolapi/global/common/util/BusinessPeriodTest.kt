package com.kioschool.kioschoolapi.global.common.util

import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import java.time.LocalDate

class BusinessPeriodTest : DescribeSpec({
    val date = LocalDate.of(2027, 5, 20)

    it("마지막 날의 영업이 끝나는 다음 날 오전 9시까지다") {
        val period = BusinessPeriod(date, date.plusDays(2))

        period.dates shouldBe listOf(date, date.plusDays(1), date.plusDays(2))
        period.startAt shouldBe date.atTime(9, 0)
        period.endAt shouldBe date.plusDays(3).atTime(9, 0)
    }

    it("하루도 된다") {
        BusinessPeriod(date, date).dates shouldBe listOf(date)
    }

    it("14일까지 된다") {
        BusinessPeriod(date, date.plusDays(13)).dates.size shouldBe 14

        shouldThrow<CustomException> { BusinessPeriod(date, date.plusDays(14)) }
            .errorCode shouldBe ErrorCode.INVALID_INPUT
    }

    it("마지막 날이 시작일보다 빠르면 안 된다") {
        shouldThrow<CustomException> { BusinessPeriod(date, date.minusDays(1)) }
            .errorCode shouldBe ErrorCode.INVALID_INPUT
    }
})
