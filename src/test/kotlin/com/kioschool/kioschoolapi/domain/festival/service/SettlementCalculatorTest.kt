package com.kioschool.kioschoolapi.domain.festival.service

import com.kioschool.kioschoolapi.domain.festival.dto.SettlementItemDto
import com.kioschool.kioschoolapi.domain.festival.dto.SettlementTotalsDto
import com.kioschool.kioschoolapi.domain.festival.enums.SettlementItemKind.EXPENSE
import com.kioschool.kioschoolapi.domain.festival.enums.SettlementItemKind.INCOME
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe

class SettlementCalculatorTest : DescribeSpec({
    val expenses = listOf(
        SettlementItemDto(EXPENSE, "재료비", 1_320_000, 1),
        SettlementItemDto(EXPENSE, "술, 음료", 38_000, 14),
        SettlementItemDto(EXPENSE, "테이블, 천막 대여", 450_000, 1),
        SettlementItemDto(EXPENSE, "일회용품", 2_100, 60)
    )

    it("매출에서 쓴 돈과 따로 남길 돈을 빼고 사람 수로 나눈다") {
        SettlementCalculator.calculate(6_376_000, expenses, reserveAmount = 348_000, memberCount = 12) shouldBe
            SettlementTotalsDto(income = 6_376_000, expense = 2_428_000, remaining = 3_948_000, perMember = 300_000, leftover = 0)
    }

    it("들어온 돈 항목은 매출에 더한다") {
        val items = listOf(SettlementItemDto(INCOME, "지원금", 100_000, 2), SettlementItemDto(EXPENSE, "재료비", 50_000, 1))

        SettlementCalculator.calculate(300_000, items, reserveAmount = 0, memberCount = 4) shouldBe
            SettlementTotalsDto(income = 500_000, expense = 50_000, remaining = 450_000, perMember = 112_500, leftover = 0)
    }

    it("나누어떨어지지 않으면 내리고 남은 돈을 준다") {
        SettlementCalculator.calculate(100_000, emptyList(), reserveAmount = 0, memberCount = 3).run {
            perMember shouldBe 33_333
            leftover shouldBe 1
        }
    }

    it("사람 수가 0이면 나누지 않는다") {
        SettlementCalculator.calculate(100_000, emptyList(), reserveAmount = 0, memberCount = 0) shouldBe
            SettlementTotalsDto(income = 100_000, expense = 0, remaining = 100_000, perMember = null, leftover = null)
    }

    it("쓴 돈이 더 많거나 남길 돈까지 빼면 나눌 돈이 없을 때도 나누지 않는다") {
        SettlementCalculator.calculate(1_000_000, expenses, reserveAmount = 0, memberCount = 3).run {
            remaining shouldBe -1_428_000
            perMember shouldBe null
            leftover shouldBe null
        }
        SettlementCalculator.calculate(100_000, emptyList(), reserveAmount = 100_000, memberCount = 3).perMember shouldBe null
    }

    it("큰 금액도 넘치지 않는다") {
        val items = listOf(SettlementItemDto(EXPENSE, "대여", 100_000_000, 100_000))

        SettlementCalculator.calculate(0, items, reserveAmount = 0, memberCount = 1).expense shouldBe 10_000_000_000_000
    }
})
