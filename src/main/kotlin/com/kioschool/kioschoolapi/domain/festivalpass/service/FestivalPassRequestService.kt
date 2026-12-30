package com.kioschool.kioschoolapi.domain.festivalpass.service

import com.kioschool.kioschoolapi.domain.festival.dto.FestivalPhase
import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPass
import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPassRequest
import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPassSeason
import com.kioschool.kioschoolapi.domain.festivalpass.enums.FestivalPassRequestStatus
import com.kioschool.kioschoolapi.domain.festivalpass.event.FestivalPassMailEvent
import com.kioschool.kioschoolapi.domain.festivalpass.event.FestivalPassMailType
import com.kioschool.kioschoolapi.domain.festivalpass.event.FestivalPassRequestSubmittedEvent
import com.kioschool.kioschoolapi.domain.festivalpass.repository.FestivalPassRepository
import com.kioschool.kioschoolapi.domain.festivalpass.repository.FestivalPassRequestRepository
import com.kioschool.kioschoolapi.domain.user.entity.User
import com.kioschool.kioschoolapi.domain.workspace.entity.Workspace
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Duration
import java.time.LocalDateTime

@Service
class FestivalPassRequestService(
    private val requestRepository: FestivalPassRequestRepository,
    private val passRepository: FestivalPassRepository,
    private val eventPublisher: ApplicationEventPublisher
) {
    /** "입금했어요". 열린 요청이 있으면 그 요청을 다시 확인 중으로 돌린다. */
    @Transactional
    fun submit(
        user: User,
        workspace: Workspace,
        season: FestivalPassSeason,
        source: String,
        phase: FestivalPhase?,
        now: LocalDateTime
    ) {
        // 패스를 먼저 보면, 발급이 끝나길 기다린 요청이 패스가 생긴 뒤에 새 요청을 만들 수 있다
        val open = requestRepository.findForUpdate(user.id, season.id, FestivalPassRequestStatus.OPEN)
        if (passRepository.existsByUserIdAndSeasonIdAndRevokedAtIsNull(user.id, season.id)) {
            throw CustomException(ErrorCode.FESTIVAL_PASS_ALREADY_ACTIVE)
        }

        if (open == null) {
            create(user, workspace, season, source, phase, now)
            return
        }

        val tappedTwice = open.status == FestivalPassRequestStatus.REQUESTED &&
            Duration.between(open.lastSubmittedAt, now) < DOUBLE_TAP_WINDOW
        if (tappedTwice) return

        markRequested(open, now)
        eventPublisher.publishEvent(FestivalPassRequestSubmittedEvent(open.id, renamed = false))
    }

    @Transactional
    fun reportDepositorName(user: User, requestId: Long, name: String, now: LocalDateTime) {
        val request = requestRepository.findByIdForUpdate(requestId)
            ?.takeIf { it.user.id == user.id }
            ?: throw CustomException(ErrorCode.FESTIVAL_PASS_REQUEST_NOT_FOUND)
        if (request.status !in FestivalPassRequestStatus.OPEN) {
            throw CustomException(ErrorCode.FESTIVAL_PASS_REQUEST_ALREADY_HANDLED)
        }

        val tappedTwice = request.status == FestivalPassRequestStatus.REQUESTED &&
            request.reportedDepositorName == name &&
            Duration.between(request.lastSubmittedAt, now) < DOUBLE_TAP_WINDOW
        if (tappedTwice) return

        request.reportedDepositorName = name
        markRequested(request, now)
        eventPublisher.publishEvent(FestivalPassRequestSubmittedEvent(request.id, renamed = true))
    }

    @Transactional
    fun issue(requestId: Long, bankDepositorName: String, handledBy: String, now: LocalDateTime) {
        val request = findForHandling(requestId, FestivalPassRequestStatus.REQUESTED)

        // 탈퇴한 계정의 사람 이름은 다시 남기지 않는다. 잠근 뒤에 읽어야 방금 끝난 탈퇴가 보인다
        request.bankDepositorName = bankDepositorName.takeIf { request.user.withdrawnAt == null }
        request.handle(FestivalPassRequestStatus.ISSUED, handledBy, now)
        passRepository.saveAndFlush(
            FestivalPass(
                user = request.user,
                season = request.season,
                request = request,
                workspaceId = request.workspaceId,
                workspaceName = request.workspaceName,
                issuedAt = now,
                issuedBy = handledBy
            )
        )
        publishMail(FestivalPassMailType.ISSUED, request)
    }

    @Transactional
    fun markDepositNotFound(requestId: Long, handledBy: String, now: LocalDateTime) {
        val request = findForHandling(requestId, FestivalPassRequestStatus.REQUESTED)

        request.handle(FestivalPassRequestStatus.DEPOSIT_NOT_FOUND, handledBy, now)
        publishMail(FestivalPassMailType.DEPOSIT_NOT_FOUND, request)
    }

    @Transactional
    fun reopen(requestId: Long, handledBy: String, now: LocalDateTime) {
        val request = findForHandling(requestId, FestivalPassRequestStatus.DEPOSIT_NOT_FOUND)

        markRequested(request, now)
        request.handle(FestivalPassRequestStatus.REQUESTED, handledBy, now)
    }

    /** 돈이 들어오지 않은 요청을 닫는다. 입금 없음 메일을 이미 보낸 요청만 닫으므로 메일을 또 보내지 않는다. */
    @Transactional
    fun cancel(requestId: Long, handledBy: String, now: LocalDateTime) {
        val request = findForHandling(requestId, FestivalPassRequestStatus.DEPOSIT_NOT_FOUND)

        request.handle(FestivalPassRequestStatus.CANCELLED, handledBy, now)
    }

    @Transactional
    fun refund(requestId: Long, reason: String, handledBy: String, now: LocalDateTime) {
        val request = findForHandling(
            requestId,
            FestivalPassRequestStatus.REQUESTED,
            FestivalPassRequestStatus.DEPOSIT_NOT_FOUND
        )

        request.handle(FestivalPassRequestStatus.REFUNDED, handledBy, now, reason)
        publishMail(FestivalPassMailType.REFUNDED, request)
    }

    /** 재알림을 보낼 차례를 잡는다. 잡은 쪽만 true를 받는다. */
    @Transactional
    fun claimReminder(requestId: Long, now: LocalDateTime, submittedBefore: LocalDateTime): Boolean =
        requestRepository.markReminded(requestId, now, submittedBefore) == 1

    /** 입금 요청 없이 패스만 만들고 패스 ID를 준다. */
    @Transactional
    fun issueFree(
        owner: User,
        workspace: Workspace,
        season: FestivalPassSeason,
        reason: String,
        handledBy: String,
        now: LocalDateTime
    ): Long {
        // submit과 같은 이유로 요청을 먼저 잠그고 패스를 본다
        val open = requestRepository.findForUpdate(owner.id, season.id, FestivalPassRequestStatus.OPEN)
        if (passRepository.existsByUserIdAndSeasonIdAndRevokedAtIsNull(owner.id, season.id)) {
            throw CustomException(ErrorCode.FESTIVAL_PASS_ALREADY_ACTIVE)
        }
        if (open != null) throw CustomException(ErrorCode.FESTIVAL_PASS_REQUEST_OPEN)

        val pass = passRepository.saveAndFlush(
            FestivalPass(
                user = owner,
                season = season,
                request = null,
                workspaceId = workspace.id,
                workspaceName = workspace.name,
                issuedAt = now,
                issuedBy = handledBy,
                issuedReason = reason
            )
        )
        eventPublisher.publishEvent(
            FestivalPassMailEvent(
                type = FestivalPassMailType.ISSUED_FREE,
                userId = owner.id,
                workspaceId = workspace.id,
                amount = 0,
                depositorName = null,
                expiresOn = season.endsOn
            )
        )
        return pass.id
    }

    @Transactional
    fun revoke(passId: Long, reason: String, handledBy: String, now: LocalDateTime) {
        val pass = findForClosing(passId)

        close(pass, FestivalPassRequestStatus.REVOKED, FestivalPassMailType.REVOKED, reason, handledBy, now)
    }

    /** 돈을 돌려준 패스를 끈다. 돌려준 금액은 요청의 amount다. */
    @Transactional
    fun refundPass(passId: Long, reason: String, handledBy: String, now: LocalDateTime) {
        val pass = findForClosing(passId)
        if (pass.request == null) throw CustomException(ErrorCode.FESTIVAL_PASS_NOT_PAID)

        close(pass, FestivalPassRequestStatus.REFUNDED, FestivalPassMailType.PASS_REFUNDED, reason, handledBy, now)
    }

    private fun findForClosing(passId: Long): FestivalPass {
        val pass = passRepository.findByIdForUpdate(passId)
            ?: throw CustomException(ErrorCode.FESTIVAL_PASS_NOT_FOUND)
        if (pass.revokedAt != null) {
            throw CustomException(ErrorCode.FESTIVAL_PASS_REQUEST_ALREADY_HANDLED)
        }

        return pass
    }

    private fun close(
        pass: FestivalPass,
        requestStatus: FestivalPassRequestStatus,
        mailType: FestivalPassMailType,
        reason: String,
        handledBy: String,
        now: LocalDateTime
    ) {
        pass.revokedAt = now
        pass.revokedBy = handledBy
        pass.revokedReason = reason
        // 지연 로딩이라 id만 읽으면 요청은 아직 읽히지 않는다
        val request = pass.request?.let { requestRepository.findByIdForUpdate(it.id) }
        request?.handle(requestStatus, handledBy, now, reason)
        eventPublisher.publishEvent(
            FestivalPassMailEvent(
                type = mailType,
                userId = pass.user.id,
                workspaceId = pass.workspaceId,
                amount = request?.amount ?: 0,
                depositorName = request?.depositorName,
                expiresOn = pass.season.endsOn
            )
        )
    }

    /** 잠그고 처음 읽은 상태가 처리할 수 있는 상태인지 본다. */
    private fun findForHandling(
        requestId: Long,
        vararg allowed: FestivalPassRequestStatus
    ): FestivalPassRequest {
        val request = requestRepository.findByIdForUpdate(requestId)
            ?: throw CustomException(ErrorCode.FESTIVAL_PASS_REQUEST_NOT_FOUND)
        if (request.status !in allowed) {
            throw CustomException(ErrorCode.FESTIVAL_PASS_REQUEST_ALREADY_HANDLED)
        }

        return request
    }

    private fun FestivalPassRequest.handle(
        next: FestivalPassRequestStatus,
        by: String,
        now: LocalDateTime,
        reason: String? = null
    ) {
        status = next
        handledAt = now
        handledBy = by
        handledReason = reason
    }

    private fun publishMail(type: FestivalPassMailType, request: FestivalPassRequest) {
        eventPublisher.publishEvent(
            FestivalPassMailEvent(
                type = type,
                userId = request.user.id,
                workspaceId = request.workspaceId,
                amount = request.amount,
                depositorName = request.depositorName,
                expiresOn = request.season.endsOn,
                reportedDepositorName = request.reportedDepositorName
                    .takeIf { type == FestivalPassMailType.DEPOSIT_NOT_FOUND }
            )
        )
    }

    private fun create(
        user: User,
        workspace: Workspace,
        season: FestivalPassSeason,
        source: String,
        phase: FestivalPhase?,
        now: LocalDateTime
    ) {
        // 동시에 누른 요청의 유일 조건 위반이 여기서 나도록 바로 넣는다
        val request = requestRepository.saveAndFlush(
            FestivalPassRequest(
                user = user,
                season = season,
                workspaceId = workspace.id,
                workspaceName = workspace.name,
                amount = season.price,
                depositorName = depositorNameOf(workspace.id),
                status = FestivalPassRequestStatus.REQUESTED,
                source = source,
                refundPolicyVersion = season.refundPolicyVersion,
                phase = phase,
                requestedAt = now,
                lastSubmittedAt = now
            )
        )
        eventPublisher.publishEvent(FestivalPassRequestSubmittedEvent(request.id, renamed = false))
    }

    private fun markRequested(request: FestivalPassRequest, now: LocalDateTime) {
        request.status = FestivalPassRequestStatus.REQUESTED
        request.lastSubmittedAt = now
        request.remindedAt = null
    }

    companion object {
        private val DOUBLE_TAP_WINDOW = Duration.ofMinutes(1)

        fun depositorNameOf(workspaceId: Long) = "K$workspaceId"
    }
}
