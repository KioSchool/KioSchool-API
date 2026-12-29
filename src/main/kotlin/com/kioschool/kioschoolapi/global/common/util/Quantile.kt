package com.kioschool.kioschoolapi.global.common.util

/** 작은 값부터 줄 세웠을 때 ratio(0~1) 지점의 값. 두 값 사이면 거리만큼 섞는다. 비어 있으면 안 된다. */
fun Collection<Double>.quantile(ratio: Double): Double {
    val sorted = sorted()
    val position = (sorted.size - 1) * ratio
    val lower = position.toInt()
    val upper = minOf(lower + 1, sorted.lastIndex)
    return sorted[lower] + (sorted[upper] - sorted[lower]) * (position - lower)
}

/** 가운데 값. 짝수 개면 가운데 두 값의 평균이다. */
fun Collection<Double>.median(): Double = quantile(0.5)
