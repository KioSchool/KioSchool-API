package com.kioschool.kioschoolapi.domain.benchmark.service

import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkAvailabilityDto
import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkComparisonDto
import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkDay
import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkGroupDto
import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkMetricDto
import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkMetricsDto
import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkTarget
import com.kioschool.kioschoolapi.domain.benchmark.dto.DailySalesDto
import com.kioschool.kioschoolapi.domain.benchmark.dto.DailySalesRangeDto
import com.kioschool.kioschoolapi.domain.benchmark.dto.DailySalesRowDto
import com.kioschool.kioschoolapi.domain.benchmark.enums.BenchmarkGroupCode
import com.kioschool.kioschoolapi.domain.benchmark.enums.BenchmarkMetric
import com.kioschool.kioschoolapi.domain.statistics.repository.DailyOrderStatisticRepository
import com.kioschool.kioschoolapi.domain.workspace.entity.Workspace
import com.kioschool.kioschoolapi.domain.workspace.repository.WorkspaceTableRepository
import com.kioschool.kioschoolapi.global.common.enums.UnavailableReason
import com.kioschool.kioschoolapi.global.common.util.BusinessDay
import com.kioschool.kioschoolapi.global.common.util.BusinessPeriod
import com.kioschool.kioschoolapi.global.common.util.median
import com.kioschool.kioschoolapi.global.common.util.quantile
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import org.springframework.stereotype.Service
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.roundToLong

@Service
class BenchmarkService(
    private val dailyOrderStatisticRepository: DailyOrderStatisticRepository,
    private val workspaceTableRepository: WorkspaceTableRepository
) {
    /** 비교할 주점이 묶음마다 몇 곳인지. 날짜가 없으면 같은 날 영업한 주점은 뺀다. */
    fun getAvailability(workspace: Workspace, date: LocalDate?, now: LocalDateTime): BenchmarkAvailabilityDto {
        val target = targetOf(workspace)
        val days = findDays()

        return BenchmarkAvailabilityDto(
            listOfNotNull(
                date?.let { sameDay(days, target, it, now) },
                toDto(BenchmarkGrouping.similarTables(days, target, findMadeTableCounts(), BusinessDay.of(now))),
                toDto(BenchmarkGrouping.allTime(days, target))
            )
        )
    }

    /** 그 날짜가 든 시즌의 직전 두 시즌에 영업했고 테이블 수가 비슷한 주점. */
    fun getSimilarTables(workspace: Workspace, date: LocalDate): BenchmarkGroup =
        BenchmarkGrouping.similarTables(findDays(), targetOf(workspace), findMadeTableCounts(), date)

    /**
     * 그 기간의 우리 기록을 지표마다 다른 주점과 비교한다. 하루를 물으면 같은 날 영업한 주점과도 비교한다.
     * 우리 기록도 다른 주점과 똑같이 하루 15건 이상인 날만 센다.
     */
    fun compare(
        workspace: Workspace,
        period: BusinessPeriod,
        metrics: List<BenchmarkMetric>,
        now: LocalDateTime
    ): BenchmarkMetricsDto {
        val isOneDay = period.startDate == period.endDate
        if (!isOneDay && BenchmarkMetric.ORDER_CHANGE_FROM_FIRST_DAY in metrics) {
            throw CustomException(ErrorCode.INVALID_INPUT, "첫날보다 는 주문은 하루씩만 볼 수 있습니다.")
        }

        val target = targetOf(workspace)
        val days = findDays()
        val groups = listOfNotNull(
            if (isOneDay) BenchmarkGrouping.sameDay(days, target, period.startDate) else null,
            BenchmarkGrouping.allTime(days, target)
        )
        val ourDays = groups.last().days
            .filter { it.workspaceId == workspace.id && it.date in period.startDate..period.endDate }
            .filter { isStatisticReady(it.date, now) }
            .sortedBy { it.date }
        if (ourDays.isEmpty()) return notComparable(metrics, groups, period.startDate, now)

        val comparator = BenchmarkComparator(days)
        return BenchmarkMetricsDto(metrics.map { comparator.compare(it, ourDays, groups, workspace.id) })
    }

    private fun notComparable(
        metrics: List<BenchmarkMetric>,
        groups: List<BenchmarkGroup>,
        startDate: LocalDate,
        now: LocalDateTime
    ): BenchmarkMetricsDto {
        val reason = if (isStatisticReady(startDate, now)) UnavailableReason.NOT_ENOUGH_RECORDS
        else UnavailableReason.DAY_NOT_CLOSED
        val comparisons = groups.map { BenchmarkComparisonDto(it.code, null, null, null, null, null, reason) }
        return BenchmarkMetricsDto(metrics.map { BenchmarkMetricDto(it, null, comparisons, reason) })
    }

    fun getAllTime(workspace: Workspace): BenchmarkGroup = BenchmarkGrouping.allTime(findDays(), targetOf(workspace))

    /** 테이블 수마다 비슷한 주점이 보통 하루에 얼마나 팔았는지. 우리 기록은 넣지 않는다. */
    fun getDailySales(workspace: Workspace, tableCounts: List<Int>, today: LocalDate): DailySalesDto {
        if (tableCounts.size > MAX_TABLE_COUNT_ROWS || tableCounts.any { it !in 1..MAX_TABLE_COUNT }) {
            throw CustomException(ErrorCode.INVALID_INPUT, "테이블 수는 1~300개로 20개까지 보낼 수 있습니다.")
        }

        val days = findDays().filter { it.workspaceId != workspace.id }
        val madeTableCounts = findMadeTableCounts()
        return DailySalesDto(
            rows = tableCounts.ifEmpty { listOf(workspace.tableCount) }.distinct().map { tableCount ->
                val target = targetOf(workspace).copy(tableCount = tableCount)
                toDailySalesRow(
                    tableCount, BenchmarkGrouping.similarTablesOnly(days, target, madeTableCounts, today), workspace.id
                )
            },
            revenuePerExtraTable = DailySalesSurvey.REVENUE_PER_EXTRA_TABLE,
            lastDayGrowth = DailySalesSurvey.LAST_DAY_GROWTH
        )
    }

    private fun toDailySalesRow(tableCount: Int, group: BenchmarkGroup, workspaceId: Long): DailySalesRowDto {
        if (!group.hasEnoughWorkspaces) {
            return DailySalesRowDto(tableCount, group.workspaceCount, null, null, UnavailableReason.NOT_ENOUGH_PEERS)
        }
        val workspaces = group.daysByOtherWorkspace(workspaceId)
        return DailySalesRowDto(
            tableCount = tableCount,
            workspaceCount = group.workspaceCount,
            revenue = rangeOf(workspaces.map { days -> days.map { it.totalRevenue }.average() }),
            orders = rangeOf(workspaces.map { days -> days.map { it.totalOrders }.average() }),
            unavailableReason = null
        )
    }

    private fun rangeOf(values: List<Double>) = DailySalesRangeDto(
        values.quantile(0.25).roundToLong(), values.median().roundToLong(), values.quantile(0.75).roundToLong()
    )

    private fun targetOf(workspace: Workspace) =
        BenchmarkTarget(workspace.id, workspace.owner.id, workspace.tableCount)

    private fun findDays(): List<BenchmarkDay> = dailyOrderStatisticRepository.findBenchmarkDays(MIN_ORDERS_PER_DAY)

    private fun findMadeTableCounts(): Map<Long, Int> =
        workspaceTableRepository.countByEachWorkspace().associate { it.workspaceId to it.tableCount.toInt() }

    private fun sameDay(
        days: List<BenchmarkDay>,
        target: BenchmarkTarget,
        date: LocalDate,
        now: LocalDateTime
    ): BenchmarkGroupDto {
        if (!isStatisticReady(date, now)) {
            return BenchmarkGroupDto(BenchmarkGroupCode.SAME_DAY, null, null, null, UnavailableReason.DAY_NOT_CLOSED)
        }
        return toDto(BenchmarkGrouping.sameDay(days, target, date))
    }

    // 영업일은 오전 9시에 끝나고 그날 통계는 9시 5분에 만든다(Scheduler). 만드는 동안 0곳으로 보이지 않게 9시 10분부터 센다
    private fun isStatisticReady(date: LocalDate, now: LocalDateTime): Boolean =
        date < BusinessDay.of(now.minusMinutes(STATISTIC_DELAY_MINUTES))

    private fun toDto(group: BenchmarkGroup) = BenchmarkGroupDto(
        group = group.code,
        workspaceCount = group.workspaceCount,
        tableCountFrom = group.tableCountFrom,
        tableCountTo = group.tableCountTo,
        unavailableReason = if (group.hasEnoughWorkspaces) null else UnavailableReason.NOT_ENOUGH_PEERS
    )

    companion object {
        const val MIN_ORDERS_PER_DAY = 15
        private const val STATISTIC_DELAY_MINUTES = 10L
        private const val MAX_TABLE_COUNT = 300
        private const val MAX_TABLE_COUNT_ROWS = 20
    }
}
