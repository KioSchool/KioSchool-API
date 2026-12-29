package com.kioschool.kioschoolapi.domain.festivalpass.dto

import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import jakarta.validation.Validation

class CreateFestivalPassRequestBodyTest : DescribeSpec({
    val validator = Validation.buildDefaultValidatorFactory().validator

    fun violatedFields(agreed: Boolean) =
        validator.validate(CreateFestivalPassRequestBody(207L, "PRODUCT_PAGE", agreed))
            .map { it.propertyPath.toString() }

    describe("환불 규정 동의") {
        it("동의하지 않으면 걸린다") {
            violatedFields(false) shouldBe listOf("refundPolicyAgreed")
        }

        it("동의하면 통과한다") {
            violatedFields(true) shouldBe emptyList()
        }
    }
})
