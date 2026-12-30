package com.kioschool.kioschoolapi.domain.benchmark.service

import com.kioschool.kioschoolapi.domain.benchmark.benchmarkDay
import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkDay
import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkTarget
import com.kioschool.kioschoolapi.domain.benchmark.enums.BenchmarkGroupCode
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import java.time.LocalDate

class BenchmarkGroupingTest : DescribeSpec({
    val date = LocalDate.of(2027, 5, 20)
    val target = BenchmarkTarget(workspaceId = 1, ownerId = 1, tableCount = 25)

    fun day(workspaceId: Long, on: LocalDate = date, usedTables: Int = 10, ownerId: Long = workspaceId) =
        benchmarkDay(workspaceId, on, ownerId, usedTables)

    describe("비교에 넣는 주점") {
        it("우리도 기록이 있으면 센다") {
            BenchmarkGrouping.sameDay(listOf(day(1), day(2)), target, date).workspaceCount shouldBe 2
        }

        it("우리 기록이 없으면 다른 주점만 센다") {
            BenchmarkGrouping.sameDay(listOf(day(2)), target, date).workspaceCount shouldBe 1
        }

        it("같은 주인의 다른 주점은 뺀다") {
            val group = BenchmarkGrouping.allTime(listOf(day(1), day(9, ownerId = 1)), target)

            group.days.map { it.workspaceId } shouldBe listOf(1L)
        }

        it("테이블을 평균 3개보다 적게 쓴 주점은 뺀다") {
            val days = listOf(day(2, date, usedTables = 2), day(2, date.plusDays(1), usedTables = 3))

            BenchmarkGrouping.allTime(days, target).workspaceCount shouldBe 0
        }

        it("테이블을 평균 3개 쓴 주점은 넣는다") {
            val days = listOf(day(2, date, usedTables = 1), day(2, date.plusDays(1), usedTables = 5))

            BenchmarkGrouping.allTime(days, target).workspaceCount shouldBe 1
        }

        it("이틀 영업한 주점은 한 곳으로 센다") {
            val group = BenchmarkGrouping.allTime(listOf(day(2, date), day(2, date.plusDays(1))), target)

            group.workspaceCount shouldBe 1
            group.days.size shouldBe 2
        }

        it("같은 날 영업한 주점만 센다") {
            val group = BenchmarkGrouping.sameDay(listOf(day(2, date), day(3, date.plusDays(1))), target, date)

            group.code shouldBe BenchmarkGroupCode.SAME_DAY
            group.days.map { it.workspaceId } shouldBe listOf(2L)
        }
    }

    describe("similarTables") {
        val lastFall = LocalDate.of(2026, 10, 1)

        // 만든 테이블 수마다 주점을 몇 곳씩 만든다. 주점 id는 2부터.
        fun tableCountsOf(vararg workspacesByTableCount: Pair<Int, Int>): Map<Long, Int> =
            workspacesByTableCount.flatMap { (tableCount, workspaces) -> List(workspaces) { tableCount } }
                .withIndex().associate { (index, tableCount) -> index + 2L to tableCount }

        fun group(
            madeTableCounts: Map<Long, Int>,
            target: BenchmarkTarget = BenchmarkTarget(1, 1, 25),
            days: List<BenchmarkDay> = madeTableCounts.keys.map { day(it, lastFall) },
            today: LocalDate = date
        ) = BenchmarkGrouping.similarTables(days, target, madeTableCounts, today)

        it("0.75배부터 1.33배까지 센다") {
            val group = group(tableCountsOf(19 to 5, 33 to 5, 18 to 1, 34 to 1))

            group.code shouldBe BenchmarkGroupCode.SIMILAR_TABLES
            group.workspaceCount shouldBe 10
            group.tableCountFrom shouldBe 19
            group.tableCountTo shouldBe 33
        }

        it("딱 4분의 3과 3분의 4도 센다") {
            val group = group(tableCountsOf(9 to 5, 16 to 5), BenchmarkTarget(1, 1, 12))

            group.workspaceCount shouldBe 10
            group.tableCountFrom shouldBe 9
            group.tableCountTo shouldBe 16
        }

        it("10곳이 안 되면 0.5배부터 2배까지 넓힌다") {
            val group = group(tableCountsOf(19 to 9, 13 to 1, 50 to 1, 12 to 1, 51 to 1))

            group.code shouldBe BenchmarkGroupCode.SIMILAR_TABLES
            group.workspaceCount shouldBe 11
            group.tableCountFrom shouldBe 13
            group.tableCountTo shouldBe 50
        }

        it("그래도 모자라면 최근 두 시즌 전체를 준다") {
            val group = group(tableCountsOf(19 to 5, 100 to 7))

            group.code shouldBe BenchmarkGroupCode.RECENT_SEASONS
            group.workspaceCount shouldBe 12
            group.tableCountFrom shouldBe null
            group.tableCountTo shouldBe null
        }

        it("최근 두 시즌도 모자라면 그대로 준다") {
            val group = group(tableCountsOf(100 to 3))

            group.code shouldBe BenchmarkGroupCode.RECENT_SEASONS
            group.workspaceCount shouldBe 3
            group.hasEnoughWorkspaces shouldBe false
        }

        it("테이블이 1개인 새 주점은 최근 두 시즌 전체를 받는다") {
            val group = group(tableCountsOf(25 to 12), BenchmarkTarget(1, 1, 1))

            group.code shouldBe BenchmarkGroupCode.RECENT_SEASONS
            group.workspaceCount shouldBe 12
            group.hasEnoughWorkspaces shouldBe true
        }

        it("만든 테이블 수를 모르는 주점은 뺀다") {
            val tableCounts = tableCountsOf(25 to 10)

            group(tableCounts, days = (tableCounts.keys + 99L).map { day(it, lastFall) }).workspaceCount shouldBe 10
        }

        it("우리는 예전에 테이블을 더 만들었어도 넣는다") {
            val tableCounts = tableCountsOf(25 to 10) + (1L to 60)

            val group = group(tableCounts)

            group.code shouldBe BenchmarkGroupCode.SIMILAR_TABLES
            group.workspaceCount shouldBe 11
        }

        describe("직전 두 시즌만 본다") {
            val spring = LocalDate.of(2027, 5, 20)
            val fall = LocalDate.of(2027, 10, 1)

            listOf(
                Triple(spring, LocalDate.of(2026, 1, 1), 10),
                Triple(spring, LocalDate.of(2026, 12, 31), 10),
                Triple(spring, LocalDate.of(2025, 12, 31), 0),
                Triple(spring, LocalDate.of(2027, 1, 1), 0),
                Triple(fall, LocalDate.of(2026, 7, 1), 10),
                Triple(fall, LocalDate.of(2027, 6, 30), 10),
                Triple(fall, LocalDate.of(2026, 6, 30), 0),
                Triple(fall, LocalDate.of(2027, 7, 1), 0),
            ).forEach { (today, openedOn, expected) ->
                it("오늘이 ${today}이면 ${openedOn}에 영업한 주점은 ${expected}곳이다") {
                    val tableCounts = tableCountsOf(25 to 10)

                    group(tableCounts, days = tableCounts.keys.map { day(it, openedOn) }, today = today)
                        .workspaceCount shouldBe expected
                }
            }
        }
    }
})
