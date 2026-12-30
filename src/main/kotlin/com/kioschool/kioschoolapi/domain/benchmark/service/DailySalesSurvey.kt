package com.kioschool.kioschoolapi.domain.benchmark.service

import com.kioschool.kioschoolapi.domain.benchmark.dto.LastDayGrowthDto
import com.kioschool.kioschoolapi.domain.festival.service.FestivalSeason
import java.time.LocalDate

/** 축제를 조사해 적어 둔 값. 다시 조사하면 값과 SURVEYED_UNTIL을 같이 고친다. 날짜를 고쳐야 다시 조사하라는 알림이 꺼진다. */
object DailySalesSurvey {
    /** 조사에 든 마지막 시즌이 끝난 날. */
    val SURVEYED_UNTIL: LocalDate = LocalDate.of(2026, 12, 31)

    const val REVENUE_PER_EXTRA_TABLE = 50_000

    val LAST_DAY_GROWTH = LastDayGrowthDto(
        moreTables = 0.41, sameTables = 0.12, moreTablesCount = 6, sameTablesCount = 41
    )

    /** 조사에 들지 않은 시즌이 하나라도 끝났으면 true. */
    fun isOutdated(today: LocalDate, surveyedUntil: LocalDate = SURVEYED_UNTIL): Boolean =
        FestivalSeason.startOf(today) > surveyedUntil.plusDays(1)
}
