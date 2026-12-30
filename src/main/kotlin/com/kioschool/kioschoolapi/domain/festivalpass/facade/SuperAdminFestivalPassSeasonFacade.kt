package com.kioschool.kioschoolapi.domain.festivalpass.facade

import com.kioschool.kioschoolapi.domain.festivalpass.dto.FestivalPassSeasonDto
import com.kioschool.kioschoolapi.domain.festivalpass.dto.SaveFestivalPassSeasonRequestBody
import com.kioschool.kioschoolapi.domain.festivalpass.service.FestivalPassSeasonService
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component

@Component
class SuperAdminFestivalPassSeasonFacade(
    private val festivalPassSeasonService: FestivalPassSeasonService
) {
    private val log = LoggerFactory.getLogger(javaClass)

    fun getSeasons(): List<FestivalPassSeasonDto> = festivalPassSeasonService.getSeasons()

    fun create(username: String, body: SaveFestivalPassSeasonRequestBody): FestivalPassSeasonDto =
        festivalPassSeasonService.create(body)
            .also { log.info("[AUDIT] action=CREATE_FESTIVAL_PASS_SEASON season={} by={}", it, username) }

    fun update(username: String, seasonId: Long, body: SaveFestivalPassSeasonRequestBody): FestivalPassSeasonDto =
        festivalPassSeasonService.update(seasonId, body)
            .also { log.info("[AUDIT] action=UPDATE_FESTIVAL_PASS_SEASON season={} by={}", it, username) }
}
