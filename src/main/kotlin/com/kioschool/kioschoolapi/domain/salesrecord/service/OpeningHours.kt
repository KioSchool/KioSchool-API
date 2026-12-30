package com.kioschool.kioschoolapi.domain.salesrecord.service

import com.kioschool.kioschoolapi.global.common.util.BusinessDay
import com.kioschool.kioschoolapi.global.common.util.HalfHour
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

/** 영업일이 시작한 오전 9시부터 몇 분 뒤에 열고 닫는지. 날짜가 다른 영업시간을 견주려고 시각 대신 분으로 둔다. */
data class OpeningHours(val openMinute: Double, val closeMinute: Double) {
    fun openAt(date: LocalDate): LocalDateTime = BusinessDay.startOf(date).plusMinutes(openMinute.toLong())

    fun closeAt(date: LocalDate): LocalDateTime = BusinessDay.startOf(date).plusMinutes(closeMinute.toLong())

    companion object {
        private val ISOLATED_GAP = Duration.ofHours(1)

        /** 영업시간을 따로 적는 곳이 없어 하루의 주문 시각으로 어림한다. 멀리 떨어진 한두 건은 시험 주문일 때가 많아 뺀다. */
        fun of(orderTimes: List<LocalDateTime>): OpeningHours {
            val withoutEarly = dropIsolated(orderTimes.sorted())
            val times = dropIsolated(withoutEarly.reversed())
            return between(times.last(), times.first())
        }

        fun of(date: LocalDate, openAt: LocalDateTime, closeAt: LocalDateTime) =
            OpeningHours(minutesFromStart(date, openAt), minutesFromStart(date, closeAt))

        /** 첫 주문은 30분 단위로 내리고 마지막 주문은 올린다. */
        fun between(firstOrderAt: LocalDateTime, lastOrderAt: LocalDateTime) = OpeningHours(
            openMinute = minuteOf(HalfHour.startOf(firstOrderAt)),
            closeMinute = minuteOf(HalfHour.startOf(lastOrderAt)) + HalfHour.MINUTES
        )

        fun minuteOf(orderedAt: LocalDateTime): Double = minutesFromStart(BusinessDay.of(orderedAt), orderedAt)

        private fun minutesFromStart(date: LocalDate, dateTime: LocalDateTime): Double =
            Duration.between(BusinessDay.startOf(date), dateTime).toSeconds() / 60.0

        /** 맨 앞의 한두 건이 그다음 주문과 1시간 넘게 떨어져 있으면 뺀다. */
        private fun dropIsolated(times: List<LocalDateTime>): List<LocalDateTime> {
            val isolatedCount = listOf(2, 1).firstOrNull { count ->
                times.size > count * 2 && Duration.between(times[count - 1], times[count]).abs() > ISOLATED_GAP
            }
            return times.drop(isolatedCount ?: 0)
        }
    }
}
