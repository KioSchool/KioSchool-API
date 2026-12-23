package com.kioschool.kioschoolapi.domain.user.service

import com.kioschool.kioschoolapi.domain.email.service.EmailService
import com.kioschool.kioschoolapi.domain.user.entity.AcquisitionSurvey
import com.kioschool.kioschoolapi.domain.user.entity.User
import com.kioschool.kioschoolapi.domain.user.repository.AcquisitionSurveyRepository
import com.kioschool.kioschoolapi.domain.user.repository.CustomUserRepository
import com.kioschool.kioschoolapi.domain.user.repository.UserRepository
import com.kioschool.kioschoolapi.global.common.enums.AcquisitionChannel
import com.kioschool.kioschoolapi.global.common.enums.UserAccountFilter
import com.kioschool.kioschoolapi.global.common.enums.UserRole
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageRequest
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import java.time.LocalDateTime
import java.util.UUID

@Service
class UserService(
    private val userRepository: UserRepository,
    private val customUserRepository: CustomUserRepository,
    private val acquisitionSurveyRepository: AcquisitionSurveyRepository,
    private val passwordEncoder: PasswordEncoder,
    private val emailService: EmailService,
) {
    fun checkPassword(user: User, loginPassword: String) {
        if (!passwordEncoder.matches(
                loginPassword,
                user.loginPassword
            )
        ) throw CustomException(ErrorCode.LOGIN_FAILED)
    }

    fun saveUser(user: User): User {
        return userRepository.save(user)
    }

    fun saveUser(
        loginId: String,
        loginPassword: String,
        name: String,
        email: String,
        privacyPolicyVersion: String,
        now: LocalDateTime = LocalDateTime.now()
    ): User {
        val user = User(
            loginId = loginId,
            loginPassword = passwordEncoder.encode(loginPassword),
            name = name,
            email = email,
            role = UserRole.ADMIN,
            members = mutableListOf()
        )
        user.recordPrivacyConsent(privacyPolicyVersion, now)
        return userRepository.save(user)
    }

    fun recordPrivacyConsent(user: User, privacyPolicyVersion: String, now: LocalDateTime = LocalDateTime.now()): User {
        user.recordPrivacyConsent(privacyPolicyVersion, now)
        return userRepository.save(user)
    }

    fun hasAcquisitionSurvey(user: User): Boolean {
        return acquisitionSurveyRepository.findByUser(user) != null
    }

    fun saveAcquisitionSurvey(
        user: User,
        channel: AcquisitionChannel?,
        channelEtc: String?,
        context: String?
    ): AcquisitionSurvey {
        val survey = acquisitionSurveyRepository.findByUser(user) ?: AcquisitionSurvey(user = user)
        survey.channel = channel
        survey.channelEtc = channelEtc
        survey.context = context

        return acquisitionSurveyRepository.save(survey)
    }

    fun validateLoginId(loginId: String) {
        if (isDuplicateLoginId(loginId)) throw CustomException(ErrorCode.DUPLICATE_LOGIN_ID)
    }

    fun validateEmail(email: String) {
        checkIsEmailVerified(email)
        checkIsEmailDuplicate(email)
    }

    fun isDuplicateLoginId(loginId: String): Boolean {
        return userRepository.findByLoginId(loginId) != null
    }

    private fun checkIsEmailVerified(email: String) {
        if (!emailService.isRegisterEmailVerified(email)) throw CustomException(ErrorCode.EMAIL_NOT_VERIFIED)
    }

    private fun checkIsEmailDuplicate(email: String) {
        if (isDuplicateEmail(email)) throw CustomException(ErrorCode.DUPLICATE_EMAIL)
    }

    private fun isDuplicateEmail(email: String): Boolean {
        return userRepository.findByEmail(email) != null
    }

    fun getUser(loginId: String): User {
        return userRepository.findByLoginId(loginId) ?: throw CustomException(ErrorCode.USER_NOT_FOUND)
    }

    fun getUserByEmail(email: String): User {
        return userRepository.findByEmail(email) ?: throw CustomException(ErrorCode.USER_NOT_FOUND)
    }

    fun getAllUsers(
        keyword: String?,
        schoolDomains: Set<String>,
        accountFilter: UserAccountFilter?,
        page: Int,
        size: Int
    ): Page<User> {
        return customUserRepository.findAllByCondition(keyword, schoolDomains, accountFilter, PageRequest.of(page, size))
    }

    fun isSuperAdminUser(username: String): Boolean {
        return getUser(username).role == UserRole.SUPER_ADMIN
    }

    fun checkHasSuperAdminPermission(user: User) {
        if (user.role != UserRole.SUPER_ADMIN) throw CustomException(ErrorCode.NO_PERMISSION)
    }

    fun removeAmountQueryFromAccountUrl(accountUrl: String): String {
        return accountUrl.replace(Regex("amount=\\d+&"), "")
    }

    fun checkEmailAddress(user: User, email: String) {
        if (user.email != email) throw CustomException(ErrorCode.USER_NOT_FOUND)
    }

    /**
     * 탈퇴한 계정의 개인정보를 지우거나 익명값으로 바꾼다.
     * 행은 남긴다 — 주점(owner)·문의 답변이 이 계정을 가리키고, 주점·주문 기록은 매출 통계로 보관한다.
     */
    fun withdraw(user: User, now: LocalDateTime = LocalDateTime.now()): User {
        acquisitionSurveyRepository.findByUser(user)?.let { acquisitionSurveyRepository.delete(it) }
        user.account = null
        user.accountUrl = null
        user.invitations.clear()
        // 가입 아이디는 20자까지라 이보다 길면 새 가입 아이디와 겹치지 않는다
        user.loginId = "$WITHDRAWN_PREFIX${user.id}-${UUID.randomUUID()}"
        user.loginPassword = passwordEncoder.encode(UUID.randomUUID().toString())
        user.name = WITHDRAWN_NAME
        user.email = withdrawnEmail(user)
        user.withdrawnAt = now
        user.mailUnsubscribeToken = null
        user.mailUnsubscribedAt = null
        return userRepository.save(user)
    }

    // 학교 통계는 이메일 도메인으로 묶으므로 도메인만 남긴다. findByEmail이 한 행을 가정해 계정마다 다른 값을 쓴다
    private fun withdrawnEmail(user: User): String? {
        val domain = user.email?.substringAfter("@", missingDelimiterValue = "")
        if (domain.isNullOrEmpty()) return null
        return "$WITHDRAWN_PREFIX${user.id}@$domain"
    }

    fun savePassword(user: User, password: String): User {
        user.loginPassword = passwordEncoder.encode(password)
        return userRepository.save(user)
    }

    companion object {
        const val WITHDRAWN_PREFIX = "withdrawn-"
        const val WITHDRAWN_NAME = "탈퇴한 회원"
    }
}
