package com.kioschool.kioschoolapi.domain.benchmark.dto

import java.time.LocalDate
import java.time.LocalDateTime

/** 다른 주점과 비교할 때 쓰는 주점의 하루. */
data class BenchmarkDay(
    val workspaceId: Long,
    val ownerId: Long,
    val date: LocalDate,
    val usedTableCount: Int,
    val totalOrders: Int,
    val totalRevenue: Long,
    val firstOrderAt: LocalDateTime,
    val lastOrderAt: LocalDateTime
)
