package com.kioschool.kioschoolapi.domain.benchmark.dto

import java.time.LocalDate
import java.time.LocalDateTime

/** 다른 주점과 비교할 때 쓰는 주점의 하루. stayMinutes와 servingMinutes는 그날의 가운데 값이고, 기록이 모자라면 null이다. soldMenuCount는 3개 이상 팔린 메뉴의 수다. */
data class BenchmarkDay(
    val workspaceId: Long,
    val ownerId: Long,
    val date: LocalDate,
    val usedTableCount: Int,
    val totalOrders: Int,
    val totalRevenue: Long,
    val firstOrderAt: LocalDateTime,
    val lastOrderAt: LocalDateTime,
    val stayMinutes: Int?,
    val servingMinutes: Int?,
    val soldMenuCount: Int?
)
