package com.kioschool.kioschoolapi.domain.festival.service

import com.kioschool.kioschoolapi.domain.festival.dto.FestivalDayDto
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalDto
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalPhase
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalSource
import com.kioschool.kioschoolapi.global.common.util.BusinessDay
import java.time.LocalDate
import java.time.LocalDateTime

/** 축제는 저장하지 않고, 적은 날짜와 주문 기록으로 매번 계산한다. */
object FestivalCalculator {
    private const val MIN_ORDERS_PER_DAY = 15
    private const val HOURS_UNTIL_ENDED = 24L

    /**
     * @param orderTimes 취소 아닌 주문의 시각
     * @return startDate 오름차순
     */
    fun calculate(
        plannedDates: Collection<LocalDate>,
        orderTimes: Collection<LocalDateTime>,
        hiddenDates: Set<LocalDate>,
        now: LocalDateTime
    ): List<FestivalDto> {
        val planned = plannedDates.toSet()
        val orderTimesByDate = orderTimes.groupBy { BusinessDay.of(it) }
        val busyDates = orderTimesByDate.filterValues { it.size >= MIN_ORDERS_PER_DAY }.keys
        val today = BusinessDay.of(now)

        return (planned + (busyDates - hiddenDates)).toConsecutiveRuns().map { dates ->
            FestivalDto(
                startDate = dates.first(),
                endDate = dates.last(),
                season = FestivalSeason.codeOf(dates.first()),
                source = if (dates.any { it in planned }) FestivalSource.PLANNED else FestivalSource.RECORDED,
                phase = phaseOf(dates, planned, orderTimesByDate, now),
                days = dates.map { FestivalDayDto(it, orderTimesByDate[it]?.size ?: 0, it < today) }
            )
        }
    }

    private fun phaseOf(
        dates: List<LocalDate>,
        planned: Set<LocalDate>,
        orderTimesByDate: Map<LocalDate, List<LocalDateTime>>,
        now: LocalDateTime
    ): FestivalPhase {
        val today = BusinessDay.of(now)
        if (today < dates.first()) return FestivalPhase.UPCOMING
        if (today <= dates.last()) return FestivalPhase.ONGOING

        // 적지 않은 마지막 날은 다음 날도 영업할 수 있어 마지막 주문 뒤 하루를 더 기다린다
        val mayContinue = dates.last() !in planned &&
            now < orderTimesByDate.getValue(dates.last()).max().plusHours(HOURS_UNTIL_ENDED)
        return if (mayContinue) FestivalPhase.ONGOING else FestivalPhase.ENDED
    }
}
