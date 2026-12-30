package com.kioschool.kioschoolapi.domain.festivalpass.service

import com.kioschool.kioschoolapi.domain.festival.dto.FestivalPhase
import com.kioschool.kioschoolapi.domain.festivalpass.dto.FestivalPassSalesDto
import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPass
import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPassRequest
import com.kioschool.kioschoolapi.domain.festivalpass.enums.FestivalPassRequestStatus
import kotlin.math.roundToInt

/** 한 시즌의 판매 현황. */
object FestivalPassSales {
    private const val QUICK_MINUTES = 60L

    fun calculate(
        requests: List<FestivalPassRequest>,
        passes: List<FestivalPass>,
        openedWorkspaceCount: Int
    ): FestivalPassSalesDto {
        val issued = requests.filter { it.status == FestivalPassRequestStatus.ISSUED }
        val handlingMinutes = issued
            .map { WaitingTime.minutesBetween(it.requestedAt, it.handledAt!!) }
            .sorted()

        return FestivalPassSalesDto(
            issuedCount = issued.size,
            freeIssuedCount = passes.count { it.request == null && it.revokedAt == null },
            revenue = issued.sumOf { it.amount.toLong() },
            refundedCount = requests.count { it.status == FestivalPassRequestStatus.REFUNDED },
            medianHandlingMinutes = medianOf(handlingMinutes),
            handledWithinHourCount = handlingMinutes.count { it <= QUICK_MINUTES },
            openedWorkspaceCount = openedWorkspaceCount,
            requestedCount = requests.distinctBy { it.user.id }.size,
            byPhase = FestivalPhase.values().associateWith { phase -> issued.count { it.phase == phase } },
            bySource = issued.groupingBy { it.source }.eachCount()
        )
    }

    private fun medianOf(sorted: List<Long>): Int? {
        if (sorted.isEmpty()) return null

        // 홀수 개면 두 자리가 같은 값을 가리킨다
        return ((sorted[(sorted.size - 1) / 2] + sorted[sorted.size / 2]) / 2.0).roundToInt()
    }
}
