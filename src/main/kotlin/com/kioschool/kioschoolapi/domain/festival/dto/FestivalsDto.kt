package com.kioschool.kioschoolapi.domain.festival.dto

import java.time.LocalDate

/** PLANNED는 운영자가 적은 날이 하루라도 있는 축제, RECORDED는 주문 기록만으로 잡힌 축제. */
enum class FestivalSource { PLANNED, RECORDED }

enum class FestivalPhase { UPCOMING, ONGOING, ENDED }

data class FestivalsDto(val festivals: List<FestivalDto>)

data class FestivalDto(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val season: String,
    val source: FestivalSource,
    val phase: FestivalPhase,
    val days: List<FestivalDayDto>
)

/** closed는 그 날의 영업이 끝났는지. */
data class FestivalDayDto(val date: LocalDate, val orderCount: Int, val closed: Boolean)
