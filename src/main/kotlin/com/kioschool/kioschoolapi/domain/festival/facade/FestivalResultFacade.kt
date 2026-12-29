package com.kioschool.kioschoolapi.domain.festival.facade

import com.kioschool.kioschoolapi.domain.benchmark.service.BenchmarkService
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalDto
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalPhase
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalResultDto
import com.kioschool.kioschoolapi.domain.festival.dto.SettlementDto
import com.kioschool.kioschoolapi.domain.festival.dto.SettlementItemDto
import com.kioschool.kioschoolapi.domain.festival.dto.UpdateSettlementRequestBody
import com.kioschool.kioschoolapi.domain.festival.entity.FestivalSettlement
import com.kioschool.kioschoolapi.domain.festival.service.FestivalFinder
import com.kioschool.kioschoolapi.domain.festival.service.FestivalResultCalculator
import com.kioschool.kioschoolapi.domain.festival.service.FestivalSettlementService
import com.kioschool.kioschoolapi.domain.festival.service.SettlementCalculator
import com.kioschool.kioschoolapi.domain.festivalpass.service.FestivalPassService
import com.kioschool.kioschoolapi.domain.order.entity.Order
import com.kioschool.kioschoolapi.domain.order.repository.OrderRepository
import com.kioschool.kioschoolapi.domain.user.service.UserService
import com.kioschool.kioschoolapi.domain.workspace.entity.Workspace
import com.kioschool.kioschoolapi.domain.workspace.service.WorkspaceService
import com.kioschool.kioschoolapi.global.common.util.BusinessDay
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Component
import java.time.LocalDate
import java.time.LocalDateTime

/** 축제가 끝난 뒤에 보는 성과와 결산. 축제는 첫날로 가리킨다. */
@Component
class FestivalResultFacade(
    private val userService: UserService,
    private val workspaceService: WorkspaceService,
    private val festivalPassService: FestivalPassService,
    private val benchmarkService: BenchmarkService,
    private val festivalSettlementService: FestivalSettlementService,
    private val festivalFinder: FestivalFinder,
    private val orderRepository: OrderRepository
) {
    fun getResults(username: String, workspaceId: Long, startDate: LocalDate): FestivalResultDto {
        val workspace = getUnlockedWorkspace(username, workspaceId, startDate)
        val festival = getStartedFestival(workspaceId, startDate)
        return FestivalResultCalculator.calculate(
            festival, findOrders(workspaceId, festival), benchmarkService.getAllTime(workspace), workspaceId
        )
    }

    fun getSettlement(username: String, workspaceId: Long, startDate: LocalDate): SettlementDto {
        val workspace = getUnlockedWorkspace(username, workspaceId, startDate)
        val festival = getStartedFestival(workspaceId, startDate)
        val settlement = festivalSettlementService.find(workspaceId, startDate)
            ?: FestivalSettlement(workspace, startDate)
        return toDto(settlement, festival)
    }

    fun updateSettlement(
        username: String,
        workspaceId: Long,
        startDate: LocalDate,
        body: UpdateSettlementRequestBody
    ): SettlementDto {
        val workspace = getUnlockedWorkspace(username, workspaceId, startDate)
        val festival = getStartedFestival(workspaceId, startDate)
        val settlement = try {
            festivalSettlementService.replace(workspace, startDate, body)
        } catch (e: DataIntegrityViolationException) {
            // 두 기기가 처음으로 같이 저장하면 잠글 줄이 없어 유일 조건에서 걸린다
            throw CustomException(ErrorCode.SETTLEMENT_CONFLICT)
        }
        return toDto(settlement, festival)
    }

    private fun getUnlockedWorkspace(username: String, workspaceId: Long, startDate: LocalDate): Workspace {
        workspaceService.checkAccessible(username, workspaceId)
        val workspace = workspaceService.getWorkspace(workspaceId)
        festivalPassService.checkUnlocked(userService.getUser(username), workspace, startDate)
        return workspace
    }

    private fun getStartedFestival(workspaceId: Long, startDate: LocalDate): FestivalDto {
        val festival = festivalFinder.find(workspaceId, LocalDateTime.now()).find { it.startDate == startDate }
            ?: throw CustomException(ErrorCode.FESTIVAL_NOT_FOUND)
        if (festival.phase == FestivalPhase.UPCOMING) throw CustomException(ErrorCode.FESTIVAL_NOT_STARTED)
        return festival
    }

    private fun findOrders(workspaceId: Long, festival: FestivalDto): List<Order> = orderRepository.findValidOrders(
        workspaceId, BusinessDay.startOf(festival.startDate), BusinessDay.endOf(festival.endDate)
    )

    private fun toDto(settlement: FestivalSettlement, festival: FestivalDto): SettlementDto {
        val orderRevenue = findOrders(settlement.workspace.id, festival).sumOf { it.totalPrice.toLong() }
        val items = settlement.items.map { SettlementItemDto.of(it) }
        return SettlementDto(
            startDate = festival.startDate,
            endDate = festival.endDate,
            version = settlement.version,
            orderRevenue = orderRevenue,
            items = items,
            reserveAmount = settlement.reserveAmount,
            memberCount = settlement.memberCount,
            memo = settlement.memo,
            totals = SettlementCalculator.calculate(orderRevenue, items, settlement.reserveAmount, settlement.memberCount)
        )
    }
}
