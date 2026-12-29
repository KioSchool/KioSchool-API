package com.kioschool.kioschoolapi.domain.recap.facade

import com.kioschool.kioschoolapi.domain.festival.dto.FestivalDto
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalPhase
import com.kioschool.kioschoolapi.domain.festival.service.FestivalFinder
import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPass
import com.kioschool.kioschoolapi.domain.festivalpass.repository.FestivalPassRepository
import com.kioschool.kioschoolapi.domain.recap.entity.FestivalRecap
import com.kioschool.kioschoolapi.domain.recap.service.RecapService
import com.kioschool.kioschoolapi.domain.workspace.entity.Workspace
import com.kioschool.kioschoolapi.domain.workspace.repository.WorkspaceRepository
import com.kioschool.kioschoolapi.global.common.util.BusinessDay
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import org.slf4j.LoggerFactory
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Component
import java.time.LocalDate
import java.time.LocalDateTime

/** RECAP을 만들 축제를 등록한다. 등록해 두면 만드는 프로그램이 꺼내 간다. */
@Component
class RecapRegistrar(
    private val festivalFinder: FestivalFinder,
    private val recapService: RecapService,
    private val festivalPassRepository: FestivalPassRepository,
    private val workspaceRepository: WorkspaceRepository
) {
    private val log = LoggerFactory.getLogger(javaClass)

    /** 축제가 끝난 뒤에 산 주점이 누른다. 기다리고 있으므로 포스터를 바로 그린다. */
    fun register(workspace: Workspace, startDate: LocalDate, now: LocalDateTime): FestivalRecap {
        val festival = festivalFinder.find(workspace.id, now).find { it.startDate == startDate }
            ?: throw CustomException(ErrorCode.FESTIVAL_NOT_FOUND)
        if (festival.phase != FestivalPhase.ENDED) throw CustomException(ErrorCode.FESTIVAL_NOT_ENDED)
        if (!festival.hasOrders()) throw CustomException(ErrorCode.INVALID_INPUT, "주문이 없는 축제입니다.")

        return try {
            recapService.register(workspace, startDate, festival.endDate, immediate = true)
        } catch (e: DataIntegrityViolationException) {
            recapService.find(workspace.id, startDate) ?: throw e
        }
    }

    /** 패스가 있는 주점의 끝난 축제를 등록한다. 하루 돌지 못했어도 다음 날 챙기도록 일주일 전까지 본다. */
    fun registerEnded(now: LocalDateTime) {
        val today = BusinessDay.of(now)
        val since = today.minusDays(LOOKBACK_DAYS)

        festivalPassRepository.findAllIssuedInSeasonsBetween(since, today).forEach { pass ->
            workspaceRepository.findAllByOwnerId(pass.user.id).forEach { workspace ->
                runCatching { registerEnded(workspace, pass, since, now) }
                    .onFailure { log.error("RECAP을 등록하지 못했습니다. workspaceId={}", workspace.id, it) }
            }
        }
    }

    private fun registerEnded(workspace: Workspace, pass: FestivalPass, since: LocalDate, now: LocalDateTime) {
        festivalFinder.find(workspace.id, now)
            .filter { it.phase == FestivalPhase.ENDED && it.endDate >= since && it.startDate in pass.season && it.hasOrders() }
            .forEach { recapService.register(workspace, it.startDate, it.endDate, immediate = false) }
    }

    private fun FestivalDto.hasOrders() = days.any { it.orderCount > 0 }

    companion object {
        private const val LOOKBACK_DAYS = 7L
    }
}
