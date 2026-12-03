package com.kioschool.kioschoolapi.user.dto

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import com.kioschool.kioschoolapi.domain.user.dto.request.RegisterRequestBody
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import jakarta.validation.Validation

class RegisterRequestBodyTest : DescribeSpec({
    val validator = Validation.buildDefaultValidatorFactory().validator

    fun body(
        ageOver14: Boolean = true,
        privacyConsent: Boolean = true,
        privacyPolicyVersion: String = "2026년 11월 10일",
    ) = RegisterRequestBody(
        id = "kio1234",
        password = "password1!",
        name = "박지인",
        email = "kio@test.ac.kr",
        ageOver14 = ageOver14,
        privacyConsent = privacyConsent,
        privacyPolicyVersion = privacyPolicyVersion,
    )

    fun violatedFields(body: RegisterRequestBody) = validator.validate(body).map { it.propertyPath.toString() }

    describe("동의 항목 검증") {
        it("만 14세 확인과 개인정보 동의, 방침 시행일이 모두 있으면 통과한다") {
            validator.validate(body()).shouldBeEmpty()
        }

        it("만 14세 확인이 없으면 거절한다") {
            val violations = validator.validate(body(ageOver14 = false))

            violations.size shouldBe 1
            violations.first().propertyPath.toString() shouldBe "ageOver14"
            violations.first().message shouldBe "만 14세 이상만 이용할 수 있습니다."
        }

        it("개인정보 동의가 없으면 거절한다") {
            val violations = validator.validate(body(privacyConsent = false))

            violations.size shouldBe 1
            violations.first().propertyPath.toString() shouldBe "privacyConsent"
            violations.first().message shouldBe "개인정보 수집·이용에 동의해야 합니다."
        }

        it("동의한 방침 시행일이 비어 있으면 거절한다") {
            violatedFields(body(privacyPolicyVersion = " ")) shouldBe listOf("privacyPolicyVersion")
        }

        it("동의한 방침 시행일이 30자를 넘으면 거절한다") {
            violatedFields(body(privacyPolicyVersion = "가".repeat(31))) shouldBe listOf("privacyPolicyVersion")
        }

        // 동의 항목을 모르는 예전 화면이 보낸 요청도 가입시키지 않는다
        it("동의 항목이 빠진 요청은 거절한다") {
            val json = """{"id":"kio1234","password":"password1!","name":"박지인","email":"kio@test.ac.kr"}"""
            val parsed = jacksonObjectMapper().readValue<RegisterRequestBody>(json)

            violatedFields(parsed) shouldContainExactlyInAnyOrder listOf("ageOver14", "privacyConsent", "privacyPolicyVersion")
        }
    }
})
