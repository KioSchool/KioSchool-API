package com.kioschool.kioschoolapi.domain.benchmark

import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkDay
import java.time.LocalDate

/** 비교에 넣는 하루. 기본값은 18:46부터 23:35까지 주문 80건이고, 주인 id는 주점 id와 같다. */
fun benchmarkDay(
    workspaceId: Long,
    date: LocalDate,
    ownerId: Long = workspaceId,
    usedTableCount: Int = 10,
    totalOrders: Int = 80,
    totalRevenue: Long = 1_600_000,
    stayMinutes: Int? = null,
    servingMinutes: Int? = null,
    soldMenuCount: Int? = null
) = BenchmarkDay(
    workspaceId = workspaceId,
    ownerId = ownerId,
    date = date,
    usedTableCount = usedTableCount,
    totalOrders = totalOrders,
    totalRevenue = totalRevenue,
    firstOrderAt = date.atTime(18, 46),
    lastOrderAt = date.atTime(23, 35),
    stayMinutes = stayMinutes,
    servingMinutes = servingMinutes,
    soldMenuCount = soldMenuCount
)
