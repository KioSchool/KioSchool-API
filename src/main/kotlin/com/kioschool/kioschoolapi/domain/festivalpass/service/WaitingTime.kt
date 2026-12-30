package com.kioschool.kioschoolapi.domain.festivalpass.service

import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime

/** 입금 확인을 기다린 시간. 확인하는 사람이 없는 자정~오전 9시는 세지 않는다. */
object WaitingTime {
    private val COUNTING_FROM = LocalTime.of(9, 0)

    fun minutesBetween(from: LocalDateTime, to: LocalDateTime): Long =
        generateSequence(from.toLocalDate()) { it.plusDays(1) }
            .takeWhile { it <= to.toLocalDate() }
            .fold(Duration.ZERO) { total, date ->
                val start = maxOf(from, date.atTime(COUNTING_FROM))
                val end = minOf(to, date.plusDays(1).atStartOfDay())
                if (start < end) total + Duration.between(start, end) else total
            }
            .toMinutes()
}
