package com.kioschool.kioschoolapi.domain.recap.service

import com.kioschool.kioschoolapi.domain.recap.dto.PosterReport
import com.kioschool.kioschoolapi.domain.recap.dto.RecapReportRequestBody
import com.kioschool.kioschoolapi.domain.recap.entity.FestivalRecap
import com.kioschool.kioschoolapi.domain.recap.entity.FestivalRecapPoster
import com.kioschool.kioschoolapi.domain.recap.enums.PosterChoice
import com.kioschool.kioschoolapi.domain.recap.enums.PosterStatus
import com.kioschool.kioschoolapi.domain.recap.enums.RecapStatus
import com.kioschool.kioschoolapi.domain.recap.repository.FestivalRecapRepository
import com.kioschool.kioschoolapi.domain.workspace.entity.Workspace
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID

@Service
class RecapService(
    private val recapRepository: FestivalRecapRepository
) {
    fun find(workspaceId: Long, startDate: LocalDate): FestivalRecap? =
        recapRepository.findByWorkspaceIdAndFestivalStartDate(workspaceId, startDate)

    fun get(id: Long): FestivalRecap =
        recapRepository.findById(id).orElseThrow { CustomException(ErrorCode.RECAP_NOT_FOUND) }

    fun findByShareToken(shareToken: String): FestivalRecap? = recapRepository.findByShareToken(shareToken)

    fun findAll(from: LocalDate, until: LocalDate): List<FestivalRecap> =
        recapRepository.findAllByStartDateBetween(from, until)

    fun getStartDateOfPoster(workspaceId: Long, posterId: Long): LocalDate =
        recapRepository.findStartDateByPosterId(workspaceId, posterId)
            ?: throw CustomException(ErrorCode.RECAP_POSTER_NOT_FOUND)

    /** 이미 있으면 있는 것을 준다. 동시에 부르면 늦은 쪽은 유일 조건에 걸린다. */
    @Transactional
    fun register(workspace: Workspace, startDate: LocalDate, endDate: LocalDate, immediate: Boolean): FestivalRecap =
        find(workspace.id, startDate) ?: recapRepository.saveAndFlush(
            FestivalRecap(workspace, startDate, endDate, immediate, UUID.randomUUID().toString().replace("-", ""))
        )

    @Transactional
    fun redraw(workspaceId: Long, posterId: Long): FestivalRecap {
        val recap = getForUpdate(workspaceId, posterId)
        val poster = recap.findOpenedPoster(posterId)
        if (poster.redrawing) throw CustomException(ErrorCode.RECAP_POSTER_REDRAWING)
        if (recap.redrawsLeft <= 0) throw CustomException(ErrorCode.RECAP_REDRAW_LIMIT_EXCEEDED)

        recap.redrawCount++
        poster.startRedraw()
        return recap
    }

    @Transactional
    fun selectPoster(workspaceId: Long, posterId: Long, choice: PosterChoice): FestivalRecap {
        val recap = getForUpdate(workspaceId, posterId)
        val poster = recap.findOpenedPoster(posterId)
        if (choice == PosterChoice.REDRAWN && poster.redrawnUrl == null) {
            throw CustomException(ErrorCode.INVALID_INPUT, "다시 그린 포스터가 없습니다.")
        }

        poster.selected = choice
        return recap
    }

    /** 할 일이 남은 것을 내준다. 10분 동안 소식이 없으면 꺼진 것으로 보고 다시 내준다. */
    @Transactional
    fun claim(workingIds: List<Long>, now: LocalDateTime): List<FestivalRecap> {
        val until = now.plus(LEASE)
        if (workingIds.isNotEmpty()) recapRepository.renewLeases(workingIds, until)

        val claimedIds = recapRepository.findClaimableIds(now).filter { recapRepository.lease(it, now, until) == 1 }
        return if (claimedIds.isEmpty()) emptyList() else recapRepository.findAllWithWorkspaceByIdIn(claimedIds)
    }

    @Transactional
    fun report(id: Long, body: RecapReportRequestBody, now: LocalDateTime) {
        val recap = getForUpdate(id)
        if (body.status == RecapStatus.READY && listOf(body.displayName, body.facts, body.video).any { it == null }) {
            throw CustomException(ErrorCode.INVALID_INPUT, "이름, 숫자, 영상이 있어야 RECAP을 열 수 있습니다.")
        }

        recap.progress = body.progress.toString()
        recap.leasedUntil = if (body.finished) null else now.plus(LEASE)
        recap.retryRequested = false
        recap.displayName = body.displayName ?: recap.displayName
        recap.facts = body.facts ?: recap.facts
        recap.videoUrl = body.video?.url ?: recap.videoUrl
        recap.videoSeconds = body.video?.durationSeconds ?: recap.videoSeconds
        recap.nicknameCardUrl = body.nicknameCardUrl ?: recap.nicknameCardUrl
        // 길다고 거절하면 그사이 그린 포스터의 기록까지 잃는다
        recap.failureReason = body.failureReason?.take(FestivalRecap.MAX_FAILURE_REASON_LENGTH)
        body.posters.forEach { recap.apply(it) }

        // 한 번 연 것은 안 된 포스터를 다시 돌리는 중에도 계속 보여 준다
        if (recap.openedAt == null) {
            recap.status = body.status
            if (body.status == RecapStatus.READY) recap.openedAt = now
        }
    }

    @Transactional
    fun retry(id: Long, now: LocalDateTime): FestivalRecap {
        val recap = getForUpdate(id)
        val lacksNicknameCard = recap.status == RecapStatus.READY && recap.nicknameCardUrl == null
        val failed = recap.status == RecapStatus.FAILED || lacksNicknameCard ||
            recap.posters.any { it.status == PosterStatus.EXCLUDED }
        if (!failed || recap.isLeased(now)) throw CustomException(ErrorCode.RECAP_NOT_RETRYABLE)

        recap.retryRequested = true
        if (recap.status == RecapStatus.FAILED) recap.status = RecapStatus.CREATING
        return recap
    }

    private fun getForUpdate(id: Long): FestivalRecap =
        recapRepository.findByIdForUpdate(id) ?: throw CustomException(ErrorCode.RECAP_NOT_FOUND)

    private fun getForUpdate(workspaceId: Long, posterId: Long): FestivalRecap =
        recapRepository.findByPosterIdForUpdate(workspaceId, posterId)
            ?: throw CustomException(ErrorCode.RECAP_POSTER_NOT_FOUND)

    private fun FestivalRecap.findOpenedPoster(posterId: Long): FestivalRecapPoster =
        posters.find { it.id == posterId && status == RecapStatus.READY && it.status == PosterStatus.READY }
            ?: throw CustomException(ErrorCode.RECAP_POSTER_NOT_FOUND)

    /** 매번 전부 오므로 이미 받은 그림은 바꾸지 않는다. 다시 그린 뒤에는 전 그림이 처음 그림과 다를 수 있다. */
    private fun FestivalRecap.apply(report: PosterReport) {
        val poster = posters.find { it.kind == report.kind } ?: FestivalRecapPoster(this, report.kind).also { posters += it }
        if (poster.status != PosterStatus.READY) {
            if (report.status == PosterStatus.READY && report.url == null) {
                throw CustomException(ErrorCode.INVALID_INPUT, "다 된 포스터에는 주소가 있어야 합니다.")
            }
            poster.status = report.status
            poster.originalUrl = report.url
        }

        val redraw = report.redraw ?: return
        if (!poster.redrawing || redraw.number != poster.redrawNumber) return
        when (redraw.status) {
            PosterStatus.CREATING -> return
            PosterStatus.READY -> poster.redrawnUrl = redraw.url
                ?: throw CustomException(ErrorCode.INVALID_INPUT, "다 된 포스터에는 주소가 있어야 합니다.")
            // 끝내 못 그렸으면 횟수를 돌려준다
            PosterStatus.EXCLUDED -> redrawCount--
        }
        poster.redrawing = false
    }

    companion object {
        private val LEASE = Duration.ofMinutes(10)
    }
}
