package com.kioschool.kioschoolapi.domain.recap.dto

import com.kioschool.kioschoolapi.domain.recap.entity.FestivalRecap
import com.kioschool.kioschoolapi.domain.recap.enums.PosterChoice
import com.kioschool.kioschoolapi.domain.recap.enums.PosterStatus
import com.kioschool.kioschoolapi.domain.recap.enums.RecapStatus
import java.time.LocalDate

/** 열리기 전(READY가 아닐 때)에는 상태와 시작일만 있다. */
data class RecapDto(
    val status: RecapStatus,
    val startDate: LocalDate,
    val endDate: LocalDate? = null,
    val displayName: String? = null,
    val facts: RecapFacts? = null,
    val video: RecapVideo? = null,
    /** 없으면 별명 카드를 보여 주지 않는다. */
    val nicknameCardUrl: String? = null,
    val posters: List<RecapPosterDto> = emptyList(),
    val redrawsLeft: Int? = null,
    val shareToken: String? = null
) {
    companion object {
        fun of(recap: FestivalRecap): RecapDto {
            if (recap.status != RecapStatus.READY) return RecapDto(recap.status, recap.festivalStartDate)

            return RecapDto(
                status = recap.status,
                startDate = recap.festivalStartDate,
                endDate = recap.festivalEndDate,
                displayName = recap.displayName,
                facts = recap.facts,
                video = recap.video,
                nicknameCardUrl = recap.nicknameCardUrl,
                posters = recap.posters.filter { it.status == PosterStatus.READY }.map {
                    RecapPosterDto(it.id, it.kind, it.selected, it.originalUrl!!, it.redrawnUrl, it.redrawing)
                },
                redrawsLeft = recap.redrawsLeft,
                shareToken = recap.shareToken
            )
        }
    }
}

data class RecapPosterDto(
    val id: Long,
    val kind: String,
    val selected: PosterChoice,
    val originalUrl: String,
    val redrawnUrl: String?,
    /** 다시 그리는 중. */
    val redrawing: Boolean
)
