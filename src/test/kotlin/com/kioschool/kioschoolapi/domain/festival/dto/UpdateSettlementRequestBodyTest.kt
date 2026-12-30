package com.kioschool.kioschoolapi.domain.festival.dto

import com.kioschool.kioschoolapi.domain.festival.enums.SettlementItemKind.EXPENSE
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import jakarta.validation.Validation

class UpdateSettlementRequestBodyTest : DescribeSpec({
    val validator = Validation.buildDefaultValidatorFactory().validator

    fun invalidFields(body: UpdateSettlementRequestBody) = validator.validate(body).map { it.propertyPath.toString() }

    val item = SettlementItemDto(EXPENSE, "재료비", 100, 1)
    val valid = UpdateSettlementRequestBody(listOf(item), 0, 0, "", 0)

    it("쓰는 도중이라 이름이 비었거나 금액이 0이어도 받는다") {
        invalidFields(valid.copy(items = listOf(SettlementItemDto(EXPENSE, "", 0, 0)))) shouldBe emptyList()
    }

    it("항목 200개, 이름 50자, 메모 1,000자까지 받는다") {
        val full = valid.copy(items = List(200) { item.copy(name = "가".repeat(50)) }, memo = "가".repeat(1000))

        invalidFields(full) shouldBe emptyList()
        invalidFields(valid.copy(items = List(201) { item })) shouldBe listOf("items")
        invalidFields(valid.copy(items = listOf(item.copy(name = "가".repeat(51))))) shouldBe listOf("items[0].name")
        invalidFields(valid.copy(memo = "가".repeat(1001))) shouldBe listOf("memo")
    }

    it("음수와 너무 큰 수는 받지 않는다") {
        invalidFields(valid.copy(items = listOf(item.copy(unitPrice = -1)))) shouldBe listOf("items[0].unitPrice")
        invalidFields(valid.copy(items = listOf(item.copy(unitPrice = 100_000_001)))) shouldBe listOf("items[0].unitPrice")
        invalidFields(valid.copy(items = listOf(item.copy(quantity = 100_001)))) shouldBe listOf("items[0].quantity")
        invalidFields(valid.copy(reserveAmount = -1)) shouldBe listOf("reserveAmount")
        invalidFields(valid.copy(memberCount = -1)) shouldBe listOf("memberCount")
    }
})
