package com.kioschool.kioschoolapi.global.common.util

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** 영업일은 그날 09:00부터 다음 날 09:00까지다. 자정을 넘긴 주점 영업을 하루로 묶는다. */
object BusinessDay {
    private val OPENING_TIME = LocalTime.of(9, 0)

    fun of(dateTime: LocalDateTime): LocalDate =
        if (dateTime.toLocalTime() < OPENING_TIME) dateTime.toLocalDate().minusDays(1)
        else dateTime.toLocalDate()

    fun startOf(date: LocalDate): LocalDateTime = date.atTime(OPENING_TIME)

    fun endOf(date: LocalDate): LocalDateTime = startOf(date.plusDays(1))
}
