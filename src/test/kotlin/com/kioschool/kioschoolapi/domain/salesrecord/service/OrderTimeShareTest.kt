package com.kioschool.kioschoolapi.domain.salesrecord.service

import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe

class OrderTimeShareTest : DescribeSpec({
    fun minuteOf(hour: Int, minute: Int = 0) = (hour - 9) * 60.0 + minute

    fun share(openMinute: Double, closeMinute: Double) = OrderTimeShare.between(OpeningHours(openMinute, closeMinute))

    it("그 시간에 든 30분 칸의 몫을 더한다") {
        share(minuteOf(18, 30), minuteOf(24)) shouldBe (88.0 plusOrMinus 1e-9)
        share(minuteOf(18, 30), minuteOf(22)) shouldBe (66.0 plusOrMinus 1e-9)
    }

    it("칸 중간에 열거나 닫으면 그만큼만 센다") {
        share(minuteOf(20, 10), minuteOf(20, 25)) shouldBe (5.5 plusOrMinus 1e-9)
    }

    it("비중을 적지 않은 시간도 0은 아니다") {
        share(minuteOf(12), minuteOf(15)) shouldBe (6.0 plusOrMinus 1e-9)
        share(minuteOf(24), minuteOf(25)) shouldBe (2.0 plusOrMinus 1e-9)
    }

    it("닫는 시각이 여는 시각보다 빠르면 0이다") {
        share(minuteOf(22), minuteOf(20)) shouldBe 0.0
    }
})
