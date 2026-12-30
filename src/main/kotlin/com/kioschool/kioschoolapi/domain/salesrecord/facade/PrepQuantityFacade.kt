package com.kioschool.kioschoolapi.domain.salesrecord.facade

import com.kioschool.kioschoolapi.domain.benchmark.service.BenchmarkService
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalDayDto
import com.kioschool.kioschoolapi.domain.festival.service.FestivalFinder
import com.kioschool.kioschoolapi.domain.festival.service.WorkspaceOperatingDayService
import com.kioschool.kioschoolapi.domain.festivalpass.service.FestivalPassService
import com.kioschool.kioschoolapi.domain.salesrecord.dto.PrepQuantitiesDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.PrepQuantityRequest
import com.kioschool.kioschoolapi.domain.salesrecord.service.PrepQuantityCalculator
import com.kioschool.kioschoolapi.domain.salesrecord.service.SalesRecordService
import com.kioschool.kioschoolapi.domain.statistics.entity.DailyOrderStatistic
import com.kioschool.kioschoolapi.domain.user.service.UserService
import com.kioschool.kioschoolapi.domain.workspace.service.WorkspaceService
import org.springframework.stereotype.Component
import java.time.LocalDate
import java.time.LocalDateTime

@Component
class PrepQuantityFacade(
    private val userService: UserService,
    private val workspaceService: WorkspaceService,
    private val festivalPassService: FestivalPassService,
    private val festivalFinder: FestivalFinder,
    private val workspaceOperatingDayService: WorkspaceOperatingDayService,
    private val salesRecordService: SalesRecordService,
    private val benchmarkService: BenchmarkService
) {
    fun getPrepQuantities(username: String, workspaceId: Long, request: PrepQuantityRequest): PrepQuantitiesDto {
        workspaceService.checkAccessible(username, workspaceId)
        val workspace = workspaceService.getWorkspace(workspaceId)
        festivalPassService.checkUnlocked(userService.getUser(username), workspace, request.date)

        return PrepQuantityCalculator.calculate(
            request = request,
            base = findLastBusinessDay(workspaceId, request.date)
                ?.let { salesRecordService.getPrepBase(workspaceId, it) },
            similarTables = benchmarkService.getSimilarTables(workspace, request.date),
            workspaceId = workspaceId,
            isLastDay = isLastDay(workspaceId, request.date)
        )
    }

    /** 적어 둔 날은 주문이 적어도 축제 날이다. 시험 주문 한두 건이 바탕이 되지 않게 그런 날은 다른 날이 없을 때만 쓴다. */
    private fun findLastBusinessDay(workspaceId: Long, date: LocalDate): FestivalDayDto? {
        val days = festivalFinder.find(workspaceId, LocalDateTime.now())
            .flatMap { it.days }
            .filter { it.orderCount > 0 && it.date < date && it.date >= date.minusDays(MAX_DAYS_BEFORE) }
            .sortedBy { it.date }

        return days.lastOrNull { it.orderCount >= DailyOrderStatistic.MIN_ORDERS_FOR_CALENDAR } ?: days.lastOrNull()
    }

    /** 이틀 이상 적어 둔 축제의 마지막 날. */
    private fun isLastDay(workspaceId: Long, date: LocalDate): Boolean {
        val plannedDates = workspaceOperatingDayService.getDates(workspaceId)
        return date in plannedDates && date.minusDays(1) in plannedDates && date.plusDays(1) !in plannedDates
    }

    companion object {
        // 더 오래된 기록은 다른 행사의 것이라 오늘과 견주기 어렵다
        private const val MAX_DAYS_BEFORE = 7L
    }
}
