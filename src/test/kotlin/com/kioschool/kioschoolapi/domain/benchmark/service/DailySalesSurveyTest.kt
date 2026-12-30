package com.kioschool.kioschoolapi.domain.benchmark.service

import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import java.time.LocalDate

class DailySalesSurveyTest : DescribeSpec({
    describe("isOutdated") {
        fun outdatedOn(today: LocalDate, surveyedUntil: LocalDate = LocalDate.of(2026, 12, 31)) =
            DailySalesSurvey.isOutdated(today, surveyedUntil)

        it("조사한 뒤 아직 끝난 시즌이 없으면 그대로 쓴다") {
            outdatedOn(LocalDate.of(2026, 12, 31)) shouldBe false
            outdatedOn(LocalDate.of(2027, 1, 1)) shouldBe false
            outdatedOn(LocalDate.of(2027, 6, 30)) shouldBe false
        }

        it("조사에 들지 않은 시즌이 끝나면 다시 조사할 때다") {
            outdatedOn(LocalDate.of(2027, 7, 1)) shouldBe true
        }

        it("새로 조사하고 날짜를 고치면 알림이 꺼진다") {
            outdatedOn(LocalDate.of(2027, 7, 1), LocalDate.of(2027, 6, 30)) shouldBe false
        }

        it("봄까지 조사했으면 가을이 끝난 다음 날부터 다시 조사할 때다") {
            outdatedOn(LocalDate.of(2027, 12, 31), LocalDate.of(2027, 6, 30)) shouldBe false
            outdatedOn(LocalDate.of(2028, 1, 1), LocalDate.of(2027, 6, 30)) shouldBe true
        }
    }
})
