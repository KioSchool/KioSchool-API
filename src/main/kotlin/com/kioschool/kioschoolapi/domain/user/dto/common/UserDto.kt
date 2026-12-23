package com.kioschool.kioschoolapi.domain.user.dto.common

import com.kioschool.kioschoolapi.domain.account.dto.common.AccountDto
import com.kioschool.kioschoolapi.domain.user.entity.User
import com.kioschool.kioschoolapi.global.common.enums.UserRole
import com.kioschool.kioschoolapi.global.logging.annotation.LogMasked
import java.time.LocalDateTime

data class UserDto(
    val id: Long,
    @LogMasked
    val name: String,
    val email: String?,
    val role: UserRole,
    val accountUrl: String?,
    val account: AccountDto?,
    val createdAt: LocalDateTime?,
    val updatedAt: LocalDateTime?,
    // 동의 기능 전에 가입해 개인정보 수집·이용 동의 기록이 없는 계정. 관리자 화면에 들어올 때 동의를 받는다.
    val privacyConsentRequired: Boolean,
) {
    companion object {
        fun of(user: User): UserDto {
            return UserDto(
                id = user.id,
                name = user.name,
                email = user.email,
                role = user.role,
                accountUrl = user.accountUrl,
                account = user.account?.let { AccountDto.of(it) },
                createdAt = user.createdAt,
                updatedAt = user.updatedAt,
                privacyConsentRequired = user.privacyConsentedAt == null,
            )
        }
    }
}
