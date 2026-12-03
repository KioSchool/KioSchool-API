package com.kioschool.kioschoolapi.user.dto

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import com.kioschool.kioschoolapi.domain.user.dto.admin.PrivacyConsentRequestBody
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import jakarta.validation.Validation

class PrivacyConsentRequestBodyTest : DescribeSpec({
    val validator = Validation.buildDefaultValidatorFactory().validator

    fun violatedFields(body: PrivacyConsentRequestBody) = validator.validate(body).map { it.propertyPath.toString() }

    describe("동의 항목 검증") {
        it("만 14세 확인과 개인정보 동의, 방침 시행일이 모두 있으면 통과한다") {
            validator.validate(PrivacyConsentRequestBody(true, true, "2026년 11월 10일")).shouldBeEmpty()
        }

        it("만 14세 확인이 없으면 거절한다") {
            violatedFields(PrivacyConsentRequestBody(false, true, "2026년 11월 10일")) shouldBe listOf("ageOver14")
        }

        it("개인정보 동의가 없으면 거절한다") {
            violatedFields(PrivacyConsentRequestBody(true, false, "2026년 11월 10일")) shouldBe listOf("privacyConsent")
        }

        it("빈 요청은 세 항목 모두 거절한다") {
            val parsed = jacksonObjectMapper().readValue<PrivacyConsentRequestBody>("{}")

            violatedFields(parsed) shouldContainExactlyInAnyOrder listOf("ageOver14", "privacyConsent", "privacyPolicyVersion")
        }
    }
})
