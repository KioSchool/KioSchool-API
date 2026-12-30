package com.kioschool.kioschoolapi.domain.salesrecord.service

import com.kioschool.kioschoolapi.domain.changelog.entity.ChangeLog
import java.time.LocalDateTime

/** 지금 테이블 수에서 바꾼 기록을 거꾸로 따라가 그때의 테이블 수를 본다. logs는 오래된 순. */
class TableCountHistory(private val logs: List<ChangeLog>, private val currentCount: Int) {
    val changedAts: List<LocalDateTime> get() = logs.map { it.createdAt!! }

    fun at(dateTime: LocalDateTime): Int =
        logs.firstOrNull { it.createdAt!! > dateTime }?.oldValue?.toInt() ?: currentCount
}
