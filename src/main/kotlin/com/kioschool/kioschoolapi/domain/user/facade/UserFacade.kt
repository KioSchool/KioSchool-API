package com.kioschool.kioschoolapi.domain.user.facade

import com.kioschool.kioschoolapi.domain.account.event.AccountChangedEvent
import com.kioschool.kioschoolapi.domain.account.event.AccountSnapshot
import com.kioschool.kioschoolapi.domain.email.service.EmailService
import com.kioschool.kioschoolapi.domain.festivalpass.service.FestivalPassService
import com.kioschool.kioschoolapi.domain.mailbox.signature.service.MailSignatureService
import com.kioschool.kioschoolapi.domain.user.dto.common.SuperAdminUserDto
import com.kioschool.kioschoolapi.domain.user.dto.common.UserDto
import com.kioschool.kioschoolapi.domain.user.entity.User
import com.kioschool.kioschoolapi.domain.user.service.SessionRefreshResult
import com.kioschool.kioschoolapi.domain.user.service.UserService
import com.kioschool.kioschoolapi.domain.user.service.UserSessionService
import com.kioschool.kioschoolapi.domain.workspace.event.WorkspaceUpdatedEvent
import com.kioschool.kioschoolapi.domain.workspace.service.WorkspaceService
import com.kioschool.kioschoolapi.global.common.enums.AcquisitionChannel
import com.kioschool.kioschoolapi.global.common.enums.UserAccountFilter
import com.kioschool.kioschoolapi.global.common.enums.UserRole
import com.kioschool.kioschoolapi.global.discord.service.DiscordService
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import com.kioschool.kioschoolapi.global.security.AuthCookieManager
import com.kioschool.kioschoolapi.global.security.JwtProvider
import com.kioschool.kioschoolapi.global.template.TemplateService
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.slf4j.LoggerFactory
import org.springframework.context.ApplicationEventPublisher
import org.springframework.data.domain.Page
import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager
import java.time.LocalDateTime

@Component
class UserFacade(
    private val userService: UserService,
    private val userSessionService: UserSessionService,
    private val emailService: EmailService,
    private val templateService: TemplateService,
    private val discordService: DiscordService,
    private val jwtProvider: JwtProvider,
    private val authCookieManager: AuthCookieManager,
    private val eventPublisher: ApplicationEventPublisher,
    private val mailSignatureService: MailSignatureService,
    private val workspaceService: WorkspaceService,
    private val festivalPassService: FestivalPassService,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    fun login(
        loginId: String,
        loginPassword: String,
        response: HttpServletResponse
    ): ResponseEntity<String> {
        val user = userService.getUser(loginId)
        userService.checkPassword(user, loginPassword)

        issueTokens(user, response)
        return ResponseEntity.ok().body("login success")
    }

    fun logout(request: HttpServletRequest, response: HttpServletResponse): ResponseEntity<String> {
        userSessionService.delete(authCookieManager.resolveRefreshToken(request))
        authCookieManager.clearTokens(response)
        return ResponseEntity.ok().body("logout success")
    }

    fun refresh(request: HttpServletRequest, response: HttpServletResponse): ResponseEntity<String> {
        when (val result = userSessionService.refresh(authCookieManager.resolveRefreshToken(request))) {
            is SessionRefreshResult.Rotated ->
                authCookieManager.setTokens(response, jwtProvider.createToken(result.user), result.refreshToken)

            is SessionRefreshResult.Grace ->
                authCookieManager.setAccessToken(response, jwtProvider.createToken(result.user))

            is SessionRefreshResult.Rejected -> {
                authCookieManager.clearTokens(response)
                throw CustomException(ErrorCode.AUTHENTICATION_REQUIRED)
            }
        }
        return ResponseEntity.ok().body("refresh success")
    }

    fun register(
        response: HttpServletResponse,
        loginId: String,
        loginPassword: String,
        name: String,
        email: String,
        privacyPolicyVersion: String
    ): ResponseEntity<String> {
        userService.validateLoginId(loginId)
        userService.validateEmail(email)
        emailService.deleteRegisterCode(email)

        val user = userService.saveUser(loginId, loginPassword, name, email, privacyPolicyVersion)

        discordService.sendUserRegister(user)

        issueTokens(user, response)
        return ResponseEntity.ok().body("register success")
    }

    private fun issueTokens(user: User, response: HttpServletResponse) {
        authCookieManager.setTokens(response, jwtProvider.createToken(user), userSessionService.create(user))
    }

    fun isDuplicateLoginId(loginId: String): Boolean {
        return userService.isDuplicateLoginId(loginId)
    }

    fun sendRegisterEmail(emailAddress: String) {
        emailService.validateEmailDomainVerified(emailAddress)

        val code = emailService.generateRegisterCode()
        emailService.sendEmail(
            emailAddress,
            "키오스쿨 회원가입 인증 코드",
            templateService.getRegisterEmailTemplate(code)
        )

        emailService.createOrUpdateRegisterEmailCode(emailAddress, code)
    }

    fun verifyRegisterCode(email: String, code: String): Boolean {
        return emailService.verifyRegisterCode(email, code)
    }

    fun sendResetPasswordEmail(loginId: String, email: String) {
        val user = userService.getUser(loginId)
        userService.checkEmailAddress(user, email)

        val code = emailService.generateResetPasswordCode()
        emailService.sendEmail(
            email,
            "키오스쿨 비밀번호 재설정",
            templateService.getResetPasswordEmailTemplate(code)
        )

        emailService.createOrUpdateResetPasswordEmailCode(email, code)
    }

    fun resetPassword(code: String, password: String) {
        val email = emailService.getEmailByCode(code)
        val user = userService.getUserByEmail(email)
        userService.savePassword(user, password)
        // 비밀번호가 새어 나가 재설정한 경우가 있으므로 모든 기기를 로그아웃시킨다.
        userSessionService.deleteAllOf(user)
        emailService.deleteResetPasswordCode(code)
    }

    fun getUser(loginId: String) = UserDto.of(userService.getUser(loginId))

    // getUser는 쓰기 요청마다 불릴 수 있어, 패스 조회는 내 정보 화면에만 붙인다.
    fun getMyUser(loginId: String): UserDto {
        val user = userService.getUser(loginId)
        return UserDto.of(user).copy(festivalPass = festivalPassService.getStatus(user, LocalDateTime.now()))
    }

    // 동의 기능 전에 가입한 계정이 관리자 화면에 들어올 때 받는 동의. 다시 보내면 마지막 동의로 덮어쓴다.
    fun recordPrivacyConsent(loginId: String, privacyPolicyVersion: String): UserDto {
        val user = userService.getUser(loginId)
        val saved = userService.recordPrivacyConsent(user, privacyPolicyVersion)
        log.info("[AUDIT] action=PRIVACY_CONSENT userId={} policyVersion={}", saved.id, privacyPolicyVersion)
        return UserDto.of(saved)
    }

    /**
     * 탈퇴. 계정의 개인정보는 지우거나 익명값으로 바꾸고, 운영한 주점과 주문 기록은 매출 통계로 남긴다.
     */
    @Transactional
    fun withdraw(loginId: String, password: String, response: HttpServletResponse) {
        val user = userService.getUser(loginId)
        userService.checkPassword(user, password)

        val workspaceIds = user.getWorkspaces().map { it.id }
        val accountBefore = AccountSnapshot.of(user.account)
        userSessionService.deleteAllOf(user)
        user.email?.let { emailService.deleteAllEmailCodes(it) }
        mailSignatureService.deleteMine(user)
        festivalPassService.clearDepositorNames(user)
        userService.withdraw(user)
        // 탈퇴하면 계좌가 지워져 그 사람이 주인인 주점의 손님 화면에서 계좌가 빠진다.
        val accountAfter = AccountSnapshot.of(user.account)
        if (accountBefore != accountAfter) {
            val ownedWorkspaceIds = workspaceService.getOwnedWorkspaceIds(user)
            eventPublisher.publishEvent(AccountChangedEvent(ownedWorkspaceIds, accountBefore, accountAfter))
        }

        evictWorkspaceCachesAfterCommit(workspaceIds)
        authCookieManager.clearTokens(response)

        log.info("[AUDIT] action=WITHDRAW_USER userId={} workspaceCount={}", user.id, workspaceIds.size)
        discordService.sendUserWithdraw(user.id, workspaceIds.size)
    }

    // 주점 캐시(WorkspaceDto)에 주인 이름·이메일이 들어 있다. 커밋 전에 지우면 그 사이 요청이 옛 값을 다시 캐시한다.
    private fun evictWorkspaceCachesAfterCommit(workspaceIds: List<Long>) {
        val evict = { workspaceIds.forEach { eventPublisher.publishEvent(WorkspaceUpdatedEvent(it)) } }
        if (!TransactionSynchronizationManager.isSynchronizationActive()) return evict()

        TransactionSynchronizationManager.registerSynchronization(object : TransactionSynchronization {
            override fun afterCommit() = evict()
        })
    }

    fun createSuperAdminUser(username: String, id: String): UserDto {
        val superAdminUser = userService.getUser(username)
        userService.checkHasSuperAdminPermission(superAdminUser)

        val user = userService.getUser(id)
        user.role = UserRole.SUPER_ADMIN
        val saved = userService.saveUser(user)
        log.info("[AUDIT] action=GRANT_SUPER_ADMIN loginId={}", id)
        return UserDto.of(saved)
    }

    // 예전 경로(/user/toss-account). 링크 형식이 정해져 있지 않아 계좌번호는 남기지 않는다.
    fun registerAccountUrl(username: String, accountUrl: String): UserDto {
        val user = userService.getUser(username)
        user.accountUrl = userService.removeAmountQueryFromAccountUrl(accountUrl)

        val saved = userService.saveUser(user)
        log.info("[AUDIT] action=REGISTER_ACCOUNT_URL loginId={}", username)
        return UserDto.of(saved)
    }

    fun getAllUsers(keyword: String?, accountFilter: UserAccountFilter?, page: Int, size: Int): Page<SuperAdminUserDto> {
        val schoolResolver = emailService.getSchoolResolver()
        return userService.getAllUsers(keyword, schoolResolver.domainsMatching(keyword), accountFilter, page, size)
            .map { SuperAdminUserDto.of(it, schoolResolver.schoolOf(it.email)) }
    }

    fun isAcquisitionSurveyAnswered(username: String): Boolean {
        val user = userService.getUser(username)
        // 건너뛴 응답도 row로 남는다(channel = null). 다시 묻지 않기 위해 값이 아니라 존재 여부로 판단한다.
        return userService.hasAcquisitionSurvey(user)
    }

    fun saveAcquisitionSurvey(
        username: String,
        channel: AcquisitionChannel?,
        channelEtc: String?,
        context: String?
    ) {
        val user = userService.getUser(username)
        // 클라이언트가 보낸 조합을 그대로 믿지 않는다. ETC가 아닌 행에 자유입력이 섞이면 집계 해석이 흔들린다.
        val normalizedChannelEtc =
            channelEtc?.trim()?.takeIf { it.isNotEmpty() && channel == AcquisitionChannel.ETC }
        val normalizedContext = context?.trim()?.takeIf { it.isNotEmpty() }

        userService.saveAcquisitionSurvey(user, channel, normalizedChannelEtc, normalizedContext)
    }
}