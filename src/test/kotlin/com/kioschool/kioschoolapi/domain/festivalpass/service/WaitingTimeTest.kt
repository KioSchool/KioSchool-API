package com.kioschool.kioschoolapi.domain.festivalpass.service

import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import java.time.LocalDateTime

class WaitingTimeTest : DescribeSpec({
    fun at(day: Int, hour: Int, minute: Int) = LocalDateTime.of(2027, 5, day, hour, minute)

    fun minutes(from: LocalDateTime, to: LocalDateTime) = WaitingTime.minutesBetween(from, to)

    describe("minutesBetween") {
        it("낮에는 그대로 센다") {
            minutes(at(20, 12, 12), at(20, 13, 12)) shouldBe 60L
        }

        it("자정부터 오전 9시는 세지 않는다") {
            minutes(at(20, 23, 30), at(21, 9, 10)) shouldBe 40L
        }

        it("새벽에 요청하면 9시부터 센다") {
            minutes(at(21, 2, 0), at(21, 9, 30)) shouldBe 30L
        }

        it("새벽 안에서는 0이다") {
            minutes(at(21, 3, 0), at(21, 5, 0)) shouldBe 0L
        }

        it("이틀을 넘겨도 된다") {
            minutes(at(20, 22, 0), at(22, 10, 0)) shouldBe 1080L
        }
    }
})
