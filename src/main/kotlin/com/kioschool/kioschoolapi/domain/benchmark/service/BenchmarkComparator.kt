package com.kioschool.kioschoolapi.domain.benchmark.service

import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkComparisonDto
import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkDay
import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkMetricDto
import com.kioschool.kioschoolapi.domain.benchmark.enums.BenchmarkMetric
import com.kioschool.kioschoolapi.domain.benchmark.enums.BenchmarkSide
import com.kioschool.kioschoolapi.domain.festival.service.toConsecutiveRuns
import com.kioschool.kioschoolapi.global.common.enums.UnavailableReason
import com.kioschool.kioschoolapi.global.common.util.median
import java.time.LocalDate
import kotlin.math.ceil
import kotlin.math.roundToLong

/**
 * 우리 값을 다른 주점들과 견준다. 다른 주점의 금액 하나하나는 돌려주지 않는다.
 *
 * @param allDays 비교에 넣는 모든 날. 며칠째 영업인지 셀 때 쓴다
 */
class BenchmarkComparator(private val allDays: List<BenchmarkDay>) {
    private val growths: Map<Pair<Long, LocalDate>, Growth> by lazy(::calculateGrowths)

    /** @param ourDays 물어본 기간에 든 우리의 날. 비어 있으면 안 된다 */
    fun compare(
        metric: BenchmarkMetric,
        ourDays: List<BenchmarkDay>,
        groups: List<BenchmarkGroup>,
        workspaceId: Long
    ): BenchmarkMetricDto {
        val dayNumber = growthOf(ourDays.last())?.dayNumber
        val value = valueOf(metric, ourDays, dayNumber)
        val missingReason = if (value == null) missingReasonOf(metric) else null

        return BenchmarkMetricDto(
            metric = metric,
            value = value?.let { round(metric, it) },
            groups = groups.map { group ->
                val otherValues = group.daysByOtherWorkspace(workspaceId).mapNotNull { valueOf(metric, it, dayNumber) }
                if (value == null) unavailable(group, otherValues.size, missingReason)
                else compareIn(group, metric, value, otherValues)
            },
            unavailableReason = missingReason
        )
    }

    private fun unavailable(group: BenchmarkGroup, workspaceCount: Int, reason: UnavailableReason?) =
        BenchmarkComparisonDto(group.code, workspaceCount, null, null, null, null, reason)

    private fun compareIn(
        group: BenchmarkGroup,
        metric: BenchmarkMetric,
        value: Double,
        otherValues: List<Double>
    ): BenchmarkComparisonDto {
        val workspaceCount = otherValues.size + 1
        val rank = if (metric.ranked) otherValues.count { it > value } + 1 else null
        // 주점이 두세 곳일 때 차이를 주면 다른 주점의 금액이 드러난다
        if (workspaceCount < BenchmarkGroup.MIN_WORKSPACES) {
            return BenchmarkComparisonDto(
                group.code, workspaceCount, rank, null, null, null, UnavailableReason.NOT_ENOUGH_PEERS
            )
        }

        val side = rank?.let { if (it * 2 <= workspaceCount) BenchmarkSide.TOP else BenchmarkSide.BOTTOM }
        val rankFromSide = if (side == BenchmarkSide.BOTTOM) workspaceCount - rank!! + 1 else rank
        return BenchmarkComparisonDto(
            group = group.code,
            workspaceCount = workspaceCount,
            rank = rank,
            differenceFromMedian = round(metric, value - otherValues.median()),
            side = side,
            percent = rankFromSide?.let { ceil(it * 100.0 / workspaceCount).toInt() },
            unavailableReason = null
        )
    }

    private fun valueOf(metric: BenchmarkMetric, days: List<BenchmarkDay>, dayNumber: Int?): Double? = when (metric) {
        BenchmarkMetric.REVENUE_PER_USED_TABLE ->
            days.sumOf { it.totalRevenue }.toDouble() / days.sumOf { it.usedTableCount }
        BenchmarkMetric.AVERAGE_ORDER_AMOUNT ->
            days.sumOf { it.totalRevenue }.toDouble() / days.sumOf { it.totalOrders }
        BenchmarkMetric.STAY_MINUTES -> medianOrNull(days.mapNotNull { it.stayMinutes?.toDouble() })
        BenchmarkMetric.SERVING_MINUTES -> medianOrNull(days.mapNotNull { it.servingMinutes?.toDouble() })
        BenchmarkMetric.ORDER_CHANGE_FROM_FIRST_DAY -> medianOrNull(
            days.mapNotNull { growthOf(it) }
                .filter { it.dayNumber == dayNumber && it.dayNumber > 1 }
                .map { it.change }
        )
    }

    private fun medianOrNull(values: List<Double>): Double? = if (values.isEmpty()) null else values.median()

    private fun missingReasonOf(metric: BenchmarkMetric): UnavailableReason =
        if (metric == BenchmarkMetric.STAY_MINUTES) UnavailableReason.SESSION_END_NOT_RECORDED
        else UnavailableReason.NOT_ENOUGH_RECORDS

    /** 돈과 시간은 정수로, 비율은 1% 단위로 보낸다. */
    private fun round(metric: BenchmarkMetric, value: Double): Number =
        if (metric == BenchmarkMetric.ORDER_CHANGE_FROM_FIRST_DAY) (value * 100).roundToLong() / 100.0
        else value.roundToLong()

    private fun growthOf(day: BenchmarkDay): Growth? = growths[day.workspaceId to day.date]

    private fun calculateGrowths(): Map<Pair<Long, LocalDate>, Growth> =
        allDays.groupBy { it.workspaceId }.flatMap { (workspaceId, days) ->
            val orders = days.associate { it.date to it.totalOrders }
            days.map { it.date }.toConsecutiveRuns().flatMap { run ->
                val firstOrders = orders.getValue(run.first())
                run.mapIndexed { index, date ->
                    (workspaceId to date) to Growth(index + 1, orders.getValue(date).toDouble() / firstOrders - 1)
                }
            }
        }.toMap()

    /** 이어서 영업한 며칠째이고, 첫날보다 주문이 얼마나 늘었는지. */
    private class Growth(val dayNumber: Int, val change: Double)
}
