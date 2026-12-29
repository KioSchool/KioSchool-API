package com.kioschool.kioschoolapi.domain.festivalpass.service

import com.kioschool.kioschoolapi.domain.festivalpass.dto.FestivalPassVisit
import com.kioschool.kioschoolapi.domain.festivalpass.dto.FestivalPassVisits
import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPassSeason
import com.kioschool.kioschoolapi.global.cache.constant.CacheNames
import com.kioschool.kioschoolapi.global.googleanalytics.service.GoogleAnalyticsClient
import org.springframework.cache.annotation.Cacheable
import org.springframework.stereotype.Component
import java.time.LocalDate

/** 화면을 본 기록은 DB에 남기지 않아 GA에서 읽는다. 읽지 못하면 예외라 저장되지 않는다. */
@Component
class FestivalPassVisitReader(
    private val googleAnalyticsClient: GoogleAnalyticsClient
) {
    @Cacheable(cacheNames = ["${CacheNames.FESTIVAL_PASS_FUNNEL}#1h"], key = "#season.code")
    fun read(season: FestivalPassSeason, today: LocalDate): FestivalPassVisits {
        if (today < season.startsOn) return FestivalPassVisits(emptyList())

        val rows = googleAnalyticsClient.readEvents(
            season.startsOn, minOf(season.endsOn, today), listOf(VIEW, CHECKOUT_OPEN), listOf("workspace_id", "location")
        )
        return FestivalPassVisits(
            rows.mapNotNull { row ->
                val (workspaceId, location) = row.parameters
                workspaceId.toLongOrNull()?.let {
                    FestivalPassVisit(it, location.takeIf { value -> value != NOT_SET }, row.eventName == CHECKOUT_OPEN)
                }
            }
        )
    }

    companion object {
        private const val VIEW = "festival_pass_view"
        private const val CHECKOUT_OPEN = "festival_pass_checkout_open"
        private const val NOT_SET = "(not set)"
    }
}
