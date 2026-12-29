package com.kioschool.kioschoolapi.domain.recap.facade

import com.kioschool.kioschoolapi.domain.festivalpass.repository.FestivalPassSeasonRepository
import com.kioschool.kioschoolapi.domain.recap.dto.SuperAdminRecapDto
import com.kioschool.kioschoolapi.domain.recap.service.RecapService
import com.kioschool.kioschoolapi.domain.workspace.service.WorkspaceService
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import org.springframework.stereotype.Component
import java.time.LocalDate
import java.time.LocalDateTime

@Component
class SuperAdminRecapFacade(
    private val recapService: RecapService,
    private val recapRegistrar: RecapRegistrar,
    private val workspaceService: WorkspaceService,
    private val seasonRepository: FestivalPassSeasonRepository
) {
    fun getRecaps(seasonCode: String): List<SuperAdminRecapDto> {
        val season = seasonRepository.findByCode(seasonCode)
            ?: throw CustomException(ErrorCode.FESTIVAL_PASS_NOT_ON_SALE)
        val now = LocalDateTime.now()
        return recapService.findAll(season.startsOn, season.endsOn).map { SuperAdminRecapDto.of(it, now) }
    }

    /** 패스를 보지 않는다. 팔기 전에 만들어 보거나 빠진 주점을 챙길 때 쓴다. */
    fun create(workspaceId: Long, startDate: LocalDate): SuperAdminRecapDto {
        val now = LocalDateTime.now()
        return SuperAdminRecapDto.of(recapRegistrar.register(workspaceService.getWorkspace(workspaceId), startDate, now), now)
    }

    fun retry(recapId: Long): SuperAdminRecapDto {
        val now = LocalDateTime.now()
        return SuperAdminRecapDto.of(recapService.retry(recapId, now), now)
    }
}
