package com.kioschool.kioschoolapi.domain.festivalpass.service

import com.kioschool.kioschoolapi.domain.festival.dto.FestivalPhase
import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPassRequest
import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPassSeason
import com.kioschool.kioschoolapi.domain.festivalpass.enums.FestivalPassRequestStatus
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

        reopen(open, now)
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

        request.reportedDepositorName = name
        reopen(request, now)
        eventPublisher.publishEvent(FestivalPassRequestSubmittedEvent(request.id, renamed = true))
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

    private fun reopen(request: FestivalPassRequest, now: LocalDateTime) {
        request.status = FestivalPassRequestStatus.REQUESTED
        request.lastSubmittedAt = now
        request.remindedAt = null
    }

    companion object {
        private val DOUBLE_TAP_WINDOW = Duration.ofMinutes(1)

        fun depositorNameOf(workspaceId: Long) = "K$workspaceId"
    }
}
