package com.kioschool.kioschoolapi.domain.statistics.service

import com.kioschool.kioschoolapi.global.common.util.median
import java.time.Duration
import kotlin.math.roundToInt

/** 하루의 가운데 값을 낼 수 있는 최소 개수. */
const val MIN_DURATION_COUNT = 10

/** 초 단위로 가운데 값을 구한 뒤 마지막에 분으로 반올림한다. 비어 있으면 안 된다. */
fun Collection<Duration>.medianMinutes(): Int = (map { it.seconds.toDouble() }.median() / 60).roundToInt()
