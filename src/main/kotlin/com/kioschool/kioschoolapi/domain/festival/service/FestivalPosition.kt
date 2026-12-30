package com.kioschool.kioschoolapi.domain.festival.service

import com.kioschool.kioschoolapi.domain.festival.dto.FestivalDto
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalPhase
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** "축제 둘째 날", "축제 3일 전"처럼 오늘이 축제의 어디쯤인지. */
data class FestivalPosition(val phase: FestivalPhase, val dayNumber: Int?, val daysUntilStart: Int?) {
    companion object {
        fun of(festivals: List<FestivalDto>, today: LocalDate): FestivalPosition? {
            val ongoing = festivals.find { it.phase == FestivalPhase.ONGOING }
            if (ongoing != null) {
                // 적지 않은 축제는 마지막 날 다음에도 진행 중일 수 있다
                val dayNumber = minOf(daysBetween(ongoing.startDate, today) + 1, ongoing.days.size)
                return FestivalPosition(FestivalPhase.ONGOING, dayNumber, null)
            }

            val nearest = festivals.minWithOrNull(
                compareBy<FestivalDto> { distance(it, today) }.thenBy { it.phase != FestivalPhase.UPCOMING }
            ) ?: return null

            val daysUntilStart = if (nearest.phase == FestivalPhase.UPCOMING) distance(nearest, today) else null
            return FestivalPosition(nearest.phase, null, daysUntilStart)
        }

        private fun distance(festival: FestivalDto, today: LocalDate): Int =
            if (festival.phase == FestivalPhase.UPCOMING) daysBetween(today, festival.startDate)
            else daysBetween(festival.endDate, today)

        private fun daysBetween(from: LocalDate, to: LocalDate): Int = ChronoUnit.DAYS.between(from, to).toInt()
    }
}
