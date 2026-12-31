package com.kioschool.kioschoolapi.domain.recap.dto

import com.kioschool.kioschoolapi.domain.recap.entity.FestivalRecap
import com.kioschool.kioschoolapi.domain.recap.enums.PosterStatus
import java.time.LocalDate

/** 주소를 아는 사람은 누구나 본다. 매출과 주점 번호는 넣지 않는다. */
data class SharedRecapDto(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val displayName: String?,
    val facts: RecapFacts?,
    val video: RecapVideo?,
    val nicknameCardUrl: String?,
    val posters: List<SharedPosterDto>
) {
    companion object {
        fun of(recap: FestivalRecap) = SharedRecapDto(
            startDate = recap.festivalStartDate,
            endDate = recap.festivalEndDate,
            displayName = recap.displayName,
            facts = recap.facts,
            video = recap.video,
            nicknameCardUrl = recap.nicknameCardUrl,
            posters = recap.posters.filter { it.status == PosterStatus.READY }
                .map { SharedPosterDto(it.kind, it.selectedUrl!!) }
        )
    }
}

data class SharedPosterDto(val kind: String, val url: String)
