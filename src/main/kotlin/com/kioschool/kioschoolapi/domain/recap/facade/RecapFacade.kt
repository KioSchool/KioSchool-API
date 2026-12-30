package com.kioschool.kioschoolapi.domain.recap.facade

import com.kioschool.kioschoolapi.domain.festivalpass.facade.FestivalPassGate
import com.kioschool.kioschoolapi.domain.festivalpass.service.FestivalPassService
import com.kioschool.kioschoolapi.domain.recap.dto.RecapDto
import com.kioschool.kioschoolapi.domain.recap.dto.SharedRecapDto
import com.kioschool.kioschoolapi.domain.recap.enums.PosterChoice
import com.kioschool.kioschoolapi.domain.recap.enums.RecapStatus
import com.kioschool.kioschoolapi.domain.recap.service.RecapService
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import org.springframework.stereotype.Component
import java.time.LocalDate
import java.time.LocalDateTime

@Component
class RecapFacade(
    private val festivalPassGate: FestivalPassGate,
    private val festivalPassService: FestivalPassService,
    private val recapService: RecapService,
    private val recapRegistrar: RecapRegistrar
) {
    fun getRecap(username: String, workspaceId: Long, startDate: LocalDate): RecapDto {
        festivalPassGate.open(username, workspaceId, startDate)
        return recapService.find(workspaceId, startDate)?.let { RecapDto.of(it) }
            ?: RecapDto(RecapStatus.NOT_CREATED, startDate)
    }

    fun create(username: String, workspaceId: Long, startDate: LocalDate): RecapDto {
        val workspace = festivalPassGate.open(username, workspaceId, startDate)
        return RecapDto.of(recapRegistrar.register(workspace, startDate, LocalDateTime.now()))
    }

    fun redraw(username: String, workspaceId: Long, posterId: Long): RecapDto {
        festivalPassGate.open(username, workspaceId, recapService.getStartDateOfPoster(workspaceId, posterId))
        return RecapDto.of(recapService.redraw(workspaceId, posterId))
    }

    fun selectPoster(username: String, workspaceId: Long, posterId: Long, choice: PosterChoice): RecapDto {
        festivalPassGate.open(username, workspaceId, recapService.getStartDateOfPoster(workspaceId, posterId))
        return RecapDto.of(recapService.selectPoster(workspaceId, posterId, choice))
    }

    fun getShared(shareToken: String): SharedRecapDto {
        val recap = recapService.findByShareToken(shareToken)
            ?.takeIf { it.status == RecapStatus.READY && festivalPassService.isUnlocked(it.workspace, it.festivalStartDate) }
            ?: throw CustomException(ErrorCode.RECAP_NOT_FOUND)
        return SharedRecapDto.of(recap)
    }
}
