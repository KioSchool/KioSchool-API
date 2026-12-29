package com.kioschool.kioschoolapi.domain.festival.service

import java.time.LocalDate

object FestivalSeason {
    fun codeOf(date: LocalDate): String {
        val half = if (date.monthValue <= 6) "SPRING" else "FALL"
        return "${date.year}-$half"
    }
}
