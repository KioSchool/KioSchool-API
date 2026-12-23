package com.kioschool.kioschoolapi.domain.user.dto.request

import com.kioschool.kioschoolapi.global.logging.annotation.LogMasked
import com.kioschool.kioschoolapi.global.logging.annotation.Masked
import jakarta.validation.constraints.AssertTrue
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import org.hibernate.validator.constraints.Length

data class RegisterRequestBody(
    @field:NotBlank(message = "아이디는 필수 입력값입니다.")
    @field:Length(min = 4, max = 20, message = "아이디는 4자 이상 20자 이하로 입력해주세요.")
    val id: String,
    @field:NotBlank(message = "비밀번호는 필수 입력값입니다.")
    @field:Length(min = 8, max = 20, message = "비밀번호는 8자 이상 20자 이하로 입력해주세요.")
    @Masked
    val password: String,
    @field:NotBlank(message = "이름은 필수 입력값입니다.")
    @LogMasked
    val name: String,
    @field:Email(message = "이메일 형식이 올바르지 않습니다.")
    val email: String,
    // 동의 항목이 빠진 요청(예전 화면)은 false·빈 값으로 읽혀 검증에서 거절된다
    @field:AssertTrue(message = "만 14세 이상만 이용할 수 있습니다.")
    val ageOver14: Boolean = false,
    @field:AssertTrue(message = "개인정보 수집·이용에 동의해야 합니다.")
    val privacyConsent: Boolean = false,
    @field:NotBlank(message = "동의한 개인정보처리방침 시행일이 필요합니다.")
    @field:Size(max = 30, message = "개인정보처리방침 시행일은 30자를 넘을 수 없습니다.")
    val privacyPolicyVersion: String = "",
)
