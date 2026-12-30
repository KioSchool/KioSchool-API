package com.kioschool.kioschoolapi.domain.salesrecord.service

import com.kioschool.kioschoolapi.global.common.util.HalfHour
import kotlin.math.max
import kotlin.math.min

/**
 * 하루 주문 가운데 그 시간에 들어오는 몫. 크기는 뜻이 없고 두 영업시간의 비율로만 쓴다.
 * 지난 축제들의 30분마다 평균 비중(%)을 어림한 값이다.
 */
object OrderTimeShare {
    // 오전 9시에서 17칸 뒤인 17시 30분부터
    private const val FIRST_SLOT = 17
    private val EVENING_SHARES = listOf(2, 8, 9, 9, 10, 11, 10, 9, 8, 8, 7, 4, 3)

    // 낮이나 새벽에만 여는 주점도 나눌 수 있게 0으로 두지 않는다
    private const val OTHER_SHARE = 1

    private val SLOT_SHARES = List(48) { slot -> EVENING_SHARES.getOrElse(slot - FIRST_SLOT) { OTHER_SHARE } }

    fun between(hours: OpeningHours): Double =
        SLOT_SHARES.withIndex().sumOf { (slot, share) ->
            val slotStart = slot * HalfHour.MINUTES.toDouble()
            val openMinutes =
                min(hours.closeMinute, slotStart + HalfHour.MINUTES) - max(hours.openMinute, slotStart)
            share * max(openMinutes, 0.0) / HalfHour.MINUTES
        }
}
