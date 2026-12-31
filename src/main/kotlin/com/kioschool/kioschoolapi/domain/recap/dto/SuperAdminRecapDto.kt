package com.kioschool.kioschoolapi.domain.recap.dto

import com.kioschool.kioschoolapi.domain.recap.entity.FestivalRecap
import com.kioschool.kioschoolapi.domain.recap.enums.PosterStatus
import com.kioschool.kioschoolapi.domain.recap.enums.RecapStatus
import java.time.LocalDate
import java.time.LocalDateTime

data class SuperAdminRecapDto(
    val id: Long,
    val workspaceId: Long,
    val workspaceName: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val status: RecapStatus,
    /** 프로그램이 지금 이 일감을 잡고 있다. */
    val working: Boolean,
    val failureReason: String?,
    /** 숫자와 메뉴 이름 읽기가 끝났으면 있다. */
    val facts: RecapFacts?,
    val video: RecapVideo?,
    val nicknameCardUrl: String?,
    val posters: List<SuperAdminRecapPosterDto>,
    val redrawsLeft: Int,
    val openedAt: LocalDateTime?
) {
    companion object {
        fun of(recap: FestivalRecap, now: LocalDateTime) = SuperAdminRecapDto(
            id = recap.id,
            workspaceId = recap.workspace.id,
            workspaceName = recap.workspace.name,
            startDate = recap.festivalStartDate,
            endDate = recap.festivalEndDate,
            status = recap.status,
            working = recap.isLeased(now),
            failureReason = recap.failureReason,
            facts = recap.facts,
            video = recap.video,
            nicknameCardUrl = recap.nicknameCardUrl,
            posters = recap.posters.map { SuperAdminRecapPosterDto(it.kind, it.status, it.selectedUrl, it.redrawing) },
            redrawsLeft = recap.redrawsLeft,
            openedAt = recap.openedAt
        )
    }
}

data class SuperAdminRecapPosterDto(
    val kind: String,
    val status: PosterStatus,
    val url: String?,
    val redrawing: Boolean
)
