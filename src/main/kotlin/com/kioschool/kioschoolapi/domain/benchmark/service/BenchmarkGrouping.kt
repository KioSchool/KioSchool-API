package com.kioschool.kioschoolapi.domain.benchmark.service

import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkDay
import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkTarget
import com.kioschool.kioschoolapi.domain.benchmark.enums.BenchmarkGroupCode
import com.kioschool.kioschoolapi.domain.festival.service.FestivalSeason
import java.time.LocalDate

/** 비교에 넣는 날에서 우리와 비교할 주점을 고른다. */
object BenchmarkGrouping {
    private const val MIN_AVERAGE_USED_TABLES = 3

    fun sameDay(days: List<BenchmarkDay>, target: BenchmarkTarget, date: LocalDate): BenchmarkGroup =
        BenchmarkGroup(BenchmarkGroupCode.SAME_DAY, comparable(days.filter { it.date == date }, target))

    fun allTime(days: List<BenchmarkDay>, target: BenchmarkTarget): BenchmarkGroup =
        BenchmarkGroup(BenchmarkGroupCode.ALL_TIME, comparable(days, target))

    /**
     * 테이블 수가 비슷한 주점. 10곳이 안 되면 폭을 넓히고, 그래도 모자라면 직전 두 시즌의 모든 주점을 준다.
     *
     * @param madeTableCounts 주점마다 지금까지 만든 테이블 수. 시즌이 끝나 테이블을 줄인 주점도 영업하던 때의 크기로 본다
     */
    fun similarTables(
        days: List<BenchmarkDay>,
        target: BenchmarkTarget,
        madeTableCounts: Map<Long, Int>,
        today: LocalDate
    ): BenchmarkGroup =
        similarTablesOnly(days, target, madeTableCounts, today).takeIf { it.hasEnoughWorkspaces }
            ?: recentSeasons(days, target, today)

    /** 직전 두 시즌의 모든 주점. */
    fun recentSeasons(days: List<BenchmarkDay>, target: BenchmarkTarget, today: LocalDate): BenchmarkGroup =
        BenchmarkGroup(BenchmarkGroupCode.RECENT_SEASONS, recentDays(days, target, today))

    /** 폭을 넓혀도 10곳이 안 되면 모든 주점으로 대신하지 않고 모자란 채로 준다. */
    fun similarTablesOnly(
        days: List<BenchmarkDay>,
        target: BenchmarkTarget,
        madeTableCounts: Map<Long, Int>,
        today: LocalDate
    ): BenchmarkGroup {
        val recentDays = recentDays(days, target, today)
        val groups = tableCountRanges(target.tableCount)
            .map { range -> groupByTableCount(recentDays, target, madeTableCounts, range) }
        return groups.firstOrNull { it.hasEnoughWorkspaces } ?: groups.last()
    }

    private fun recentDays(days: List<BenchmarkDay>, target: BenchmarkTarget, today: LocalDate): List<BenchmarkDay> {
        val period = recentSeasons(today)
        return comparable(days.filter { it.date in period }, target)
    }

    /** 오늘이 든 시즌을 뺀 직전 두 시즌, 그러니까 1년. */
    fun recentSeasons(today: LocalDate): ClosedRange<LocalDate> {
        val seasonStart = FestivalSeason.startOf(today)
        return seasonStart.minusYears(1)..seasonStart.minusDays(1)
    }

    private fun groupByTableCount(
        days: List<BenchmarkDay>,
        target: BenchmarkTarget,
        madeTableCounts: Map<Long, Int>,
        range: IntRange
    ): BenchmarkGroup {
        // 우리는 지금 테이블 수로 보므로 예전에 더 많이 만들었어도 늘 폭 안이다
        val similarDays = days.filter { day ->
            day.workspaceId == target.workspaceId || madeTableCounts[day.workspaceId]?.let { it in range } == true
        }
        return BenchmarkGroup(BenchmarkGroupCode.SIMILAR_TABLES, similarDays, range.first, range.last)
    }

    /** 4분의 3배~3분의 4배, 그다음 2분의 1배~2배. 소수로 계산하면 딱 맞는 테이블 수가 빠질 수 있어 정수로 계산한다. */
    private fun tableCountRanges(tableCount: Int): Sequence<IntRange> = sequenceOf(
        (tableCount * 3 + 3) / 4..tableCount * 4 / 3,
        (tableCount + 1) / 2..tableCount * 2
    )

    /** 같은 주인의 다른 주점과, 테이블을 하루 평균 3개보다 적게 쓴 주점을 뺀다. */
    private fun comparable(days: List<BenchmarkDay>, target: BenchmarkTarget): List<BenchmarkDay> =
        withEnoughTables(days.filter { it.workspaceId == target.workspaceId || it.ownerId != target.ownerId })

    /** 테이블을 하루 평균 3개보다 적게 쓴 주점을 뺀다. */
    fun withEnoughTables(days: List<BenchmarkDay>): List<BenchmarkDay> =
        days.groupBy { it.workspaceId }
            .values
            .filter { workspaceDays -> workspaceDays.map { it.usedTableCount }.average() >= MIN_AVERAGE_USED_TABLES }
            .flatten()
}
