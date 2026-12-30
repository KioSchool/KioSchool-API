package com.kioschool.kioschoolapi.domain.festival.service

import com.kioschool.kioschoolapi.domain.festival.dto.FestivalDto
import com.kioschool.kioschoolapi.domain.festival.repository.WorkspaceOperatingDayRepository
import com.kioschool.kioschoolapi.domain.order.repository.OrderRepository
import com.kioschool.kioschoolapi.domain.statistics.entity.DailyOrderStatistic
import com.kioschool.kioschoolapi.domain.statistics.repository.DailyOrderStatisticRepository
import org.springframework.stereotype.Component
import java.time.LocalDateTime

/** 여러 Facade가 주점의 축제를 쓴다. */
@Component
class FestivalFinder(
    private val workspaceOperatingDayRepository: WorkspaceOperatingDayRepository,
    private val dailyOrderStatisticRepository: DailyOrderStatisticRepository,
    private val orderRepository: OrderRepository
) {
    fun find(workspaceId: Long, now: LocalDateTime): List<FestivalDto> =
        FestivalCalculator.calculate(
            plannedDates = workspaceOperatingDayRepository
                .findAllByWorkspaceIdOrderByOperatingDate(workspaceId)
                .map { it.operatingDate },
            orderTimes = orderRepository.findValidOrderTimes(workspaceId),
            hiddenDates = dailyOrderStatisticRepository
                .findManuallyExcludedDates(workspaceId, DailyOrderStatistic.MIN_ORDERS_FOR_CALENDAR)
                .toSet(),
            now = now
        )
}
