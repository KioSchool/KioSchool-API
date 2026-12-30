package com.kioschool.kioschoolapi.domain.festival.facade

import com.kioschool.kioschoolapi.domain.festival.dto.FestivalAccessDto
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalsDto
import com.kioschool.kioschoolapi.domain.festival.dto.OperatingDayDto
import com.kioschool.kioschoolapi.domain.festival.dto.OperatingDaysDto
import com.kioschool.kioschoolapi.domain.festival.service.FestivalFinder
import com.kioschool.kioschoolapi.domain.festival.service.WorkspaceOperatingDayService
import com.kioschool.kioschoolapi.domain.statistics.repository.DailyOrderStatisticRepository
import com.kioschool.kioschoolapi.domain.festivalpass.service.FestivalPassService
import com.kioschool.kioschoolapi.domain.user.service.UserService
import com.kioschool.kioschoolapi.domain.workspace.service.WorkspaceService
import com.kioschool.kioschoolapi.global.common.util.BusinessDay
import org.springframework.stereotype.Component
import java.time.LocalDate
import java.time.LocalDateTime

@Component
class FestivalFacade(
    private val workspaceService: WorkspaceService,
    private val workspaceOperatingDayService: WorkspaceOperatingDayService,
    private val dailyOrderStatisticRepository: DailyOrderStatisticRepository,
    private val festivalFinder: FestivalFinder,
    private val userService: UserService,
    private val festivalPassService: FestivalPassService
) {
    fun getFestivals(username: String, workspaceId: Long): FestivalsDto {
        workspaceService.checkAccessible(username, workspaceId)
        val festivals = festivalFinder.find(workspaceId, LocalDateTime.now())
        val unlockedDates = festivalPassService.findUnlockedDates(
            userService.getUser(username),
            workspaceService.getWorkspace(workspaceId),
            festivals.map { it.startDate }
        )

        return FestivalsDto(festivals.map { FestivalAccessDto(it, unlocked = it.startDate in unlockedDates) })
    }

    fun getOperatingDays(username: String, workspaceId: Long): OperatingDaysDto {
        workspaceService.checkAccessible(username, workspaceId)
        return readOperatingDays(workspaceId)
    }

    fun updateOperatingDays(username: String, workspaceId: Long, dates: List<LocalDate>): OperatingDaysDto {
        workspaceService.checkAccessible(username, workspaceId)
        workspaceOperatingDayService.replaceNotStarted(
            workspaceService.getWorkspace(workspaceId),
            dates,
            BusinessDay.of(LocalDateTime.now())
        )
        return readOperatingDays(workspaceId)
    }

    private fun readOperatingDays(workspaceId: Long): OperatingDaysDto {
        val plannedDates = workspaceOperatingDayService.getDates(workspaceId).toSet()
        // 통계에는 주문이 0건인 줄도 있다
        val statistics = dailyOrderStatisticRepository
            .findAllByWorkspaceIdAndTotalOrdersGreaterThan(workspaceId, 0)
            .associateBy { it.referenceDate }

        val days = (plannedDates + statistics.keys).sorted().map { date ->
            OperatingDayDto(
                date = date,
                planned = date in plannedDates,
                totalOrders = statistics[date]?.totalOrders,
                totalRevenue = statistics[date]?.totalRevenue
            )
        }
        return OperatingDaysDto(days)
    }
}
