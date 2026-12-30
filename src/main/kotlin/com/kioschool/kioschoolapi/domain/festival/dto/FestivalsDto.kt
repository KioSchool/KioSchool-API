package com.kioschool.kioschoolapi.domain.festival.dto

import com.fasterxml.jackson.annotation.JsonUnwrapped
import java.time.LocalDate

/** PLANNED는 운영자가 적은 날이 하루라도 있는 축제, RECORDED는 주문 기록만으로 잡힌 축제. */
enum class FestivalSource { PLANNED, RECORDED }

enum class FestivalPhase { UPCOMING, ONGOING, ENDED }

data class FestivalsDto(val festivals: List<FestivalAccessDto>)

/** unlocked는 그 축제의 패스 기능이 열려 있는지. 화면은 시즌을 따지지 않고 이 값만 본다. */
data class FestivalAccessDto(
    @get:JsonUnwrapped
    val festival: FestivalDto,
    val unlocked: Boolean
)

data class FestivalDto(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val source: FestivalSource,
    val phase: FestivalPhase,
    val days: List<FestivalDayDto>
)

/** closed는 그 날의 영업이 끝났는지. */
data class FestivalDayDto(val date: LocalDate, val orderCount: Int, val closed: Boolean)
