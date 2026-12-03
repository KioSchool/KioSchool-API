package com.kioschool.kioschoolapi.domain.user.dto.admin

import jakarta.validation.constraints.AssertTrue
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class PrivacyConsentRequestBody(
    @field:AssertTrue(message = "만 14세 이상만 이용할 수 있습니다.")
    val ageOver14: Boolean = false,
    @field:AssertTrue(message = "개인정보 수집·이용에 동의해야 합니다.")
    val privacyConsent: Boolean = false,
    @field:NotBlank(message = "동의한 개인정보처리방침 시행일이 필요합니다.")
    @field:Size(max = 30, message = "개인정보처리방침 시행일은 30자를 넘을 수 없습니다.")
    val privacyPolicyVersion: String = "",
)
