package com.kioschool.kioschoolapi.domain.salesrecord.service

import com.kioschool.kioschoolapi.domain.changelog.entity.ChangeLog
import com.kioschool.kioschoolapi.domain.changelog.entity.ChangeTargetType
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import java.time.LocalDate
import java.time.LocalDateTime

class TableCountHistoryTest : DescribeSpec({
    val day = LocalDate.of(2027, 5, 20)

    fun changed(at: LocalDateTime, from: Int, to: Int) =
        ChangeLog(1, ChangeTargetType.WORKSPACE, 1, "table_count", "$from", "$to").apply { createdAt = at }

    it("바꾼 기록이 없으면 지금 테이블 수다") {
        TableCountHistory(emptyList(), 25).at(day.atTime(20, 0)) shouldBe 25
    }

    it("축제가 끝나고 5개로 줄였어도 그날의 30개로 본다") {
        TableCountHistory(listOf(changed(day.plusDays(3).atTime(12, 0), 30, 5)), 5).at(day.atTime(20, 0)) shouldBe 30
    }

    it("영업 중에 늘렸으면 늘린 때부터 늘어난 수로 본다") {
        val history = TableCountHistory(
            listOf(changed(day.atTime(20, 0), 20, 25), changed(day.plusDays(1).atTime(12, 0), 25, 10)), 10
        )

        history.at(day.atTime(19, 59)) shouldBe 20
        history.at(day.atTime(20, 0)) shouldBe 25
    }
})
