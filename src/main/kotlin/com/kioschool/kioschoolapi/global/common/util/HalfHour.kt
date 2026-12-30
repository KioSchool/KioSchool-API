package com.kioschool.kioschoolapi.global.common.util

import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/** 정각과 30분에 시작하는 30분 칸. */
object HalfHour {
    const val MINUTES = 30L

    fun startOf(dateTime: LocalDateTime): LocalDateTime =
        dateTime.truncatedTo(ChronoUnit.HOURS).plusMinutes(dateTime.minute / MINUTES * MINUTES)
}
