package com.kioschool.kioschoolapi.domain.benchmark.service

import com.kioschool.kioschoolapi.domain.benchmark.benchmarkDay
import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkComparisonDto
import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkDay
import com.kioschool.kioschoolapi.domain.benchmark.enums.BenchmarkGroupCode
import com.kioschool.kioschoolapi.domain.benchmark.enums.BenchmarkGroupCode.ALL_TIME
import com.kioschool.kioschoolapi.domain.benchmark.enums.BenchmarkGroupCode.SAME_DAY
import com.kioschool.kioschoolapi.domain.benchmark.enums.BenchmarkMetric
import com.kioschool.kioschoolapi.domain.benchmark.enums.BenchmarkMetric.*
import com.kioschool.kioschoolapi.domain.benchmark.enums.BenchmarkSide.BOTTOM
import com.kioschool.kioschoolapi.domain.benchmark.enums.BenchmarkSide.TOP
import com.kioschool.kioschoolapi.global.common.enums.UnavailableReason
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import java.time.LocalDate

class BenchmarkComparatorTest : DescribeSpec({
    val date = LocalDate.of(2027, 5, 20)

    /** 우리(1번)와, 테이블 하나로 1만·2만·3만 원…을 판 다른 주점. */
    fun ours(revenuePerTable: Long = 45_000) = benchmarkDay(1, date, usedTableCount = 10, totalRevenue = revenuePerTable * 10)
    fun others(count: Int) = (1..count).map { benchmarkDay(100L + it, date, usedTableCount = 10, totalRevenue = it * 100_000L) }

    fun compare(metric: BenchmarkMetric, ourDays: List<BenchmarkDay>, days: List<BenchmarkDay>, code: BenchmarkGroupCode = SAME_DAY) =
        BenchmarkComparator(ourDays + days).compare(metric, ourDays, listOf(BenchmarkGroup(code, ourDays + days)), 1L)

    describe("등수를 주는 값") {
        it("우리보다 높은 주점 수에 1을 더한 등수와, 다른 주점의 가운데 값보다 얼마나 높은지 준다") {
            // 다른 주점 11곳은 1만~11만 원이고 가운데 값은 6만 원. 4만 5천 원보다 높은 곳은 7곳
            val result = compare(REVENUE_PER_USED_TABLE, listOf(ours()), others(11))

            result.metric shouldBe REVENUE_PER_USED_TABLE
            result.value shouldBe 45_000L
            result.unavailableReason shouldBe null
            result.groups shouldBe listOf(BenchmarkComparisonDto(SAME_DAY, 12, 8, -15_000L, BOTTOM, 42, null))
        }

        it("절반 위면 위에서부터 몇 %인지 준다") {
            compare(REVENUE_PER_USED_TABLE, listOf(ours(95_000)), others(11)).groups.single().run {
                rank shouldBe 3
                side shouldBe TOP
                percent shouldBe 25
            }
        }

        it("딱 절반이면 위로 보고, 소수점은 올린다") {
            // 11곳 가운데 3등은 27.27…%
            compare(REVENUE_PER_USED_TABLE, listOf(ours(85_000)), others(10)).groups.single().percent shouldBe 28
            // 12곳 가운데 6등
            compare(REVENUE_PER_USED_TABLE, listOf(ours(65_000)), others(11)).groups.single().run {
                side shouldBe TOP
                percent shouldBe 50
            }
        }

        it("값이 같은 주점은 우리 위로 세지 않는다") {
            compare(REVENUE_PER_USED_TABLE, listOf(ours(110_000)), others(11)).groups.single().rank shouldBe 1
        }

        it("10곳이 안 되면 등수까지만 주고 금액 차이는 주지 않는다") {
            compare(REVENUE_PER_USED_TABLE, listOf(ours()), others(8)).groups shouldBe
                listOf(BenchmarkComparisonDto(SAME_DAY, 9, 5, null, null, null, UnavailableReason.NOT_ENOUGH_PEERS))
        }

        it("여러 날이면 매출 합계를 쓴 테이블 합계로 나눈다") {
            val ourDays = listOf(
                benchmarkDay(1, date, usedTableCount = 10, totalRevenue = 1_000_000),
                benchmarkDay(1, date.plusDays(1), usedTableCount = 30, totalRevenue = 1_000_000)
            )

            compare(REVENUE_PER_USED_TABLE, ourDays, others(10), ALL_TIME).value shouldBe 50_000L
        }

        it("평균 주문 금액은 매출 합계를 주문 합계로 나눈다") {
            val day = benchmarkDay(1, date, totalOrders = 70, totalRevenue = 1_000_000)

            compare(AVERAGE_ORDER_AMOUNT, listOf(day), others(10)).value shouldBe 14_286L
        }
    }

    describe("차이만 주는 값") {
        it("머문 시간은 등수 없이 다른 주점과의 차이만 준다") {
            val days = (1..10).map { benchmarkDay(100L + it, date, stayMinutes = 80 + it) }

            compare(STAY_MINUTES, listOf(benchmarkDay(1, date, stayMinutes = 63)), days).run {
                value shouldBe 63L
                // 다른 주점의 가운데 값은 85.5분
                groups shouldBe listOf(BenchmarkComparisonDto(SAME_DAY, 11, null, -22L, null, null, null))
            }
        }

        it("시간을 알 수 없는 주점은 주점 수에서도 뺀다") {
            val days = (1..12).map { benchmarkDay(100L + it, date, servingMinutes = if (it <= 8) 10 else null) }

            compare(SERVING_MINUTES, listOf(benchmarkDay(1, date, servingMinutes = 7)), days).groups shouldBe
                listOf(BenchmarkComparisonDto(SAME_DAY, 9, null, null, null, null, UnavailableReason.NOT_ENOUGH_PEERS))
        }

        it("우리 시간을 알 수 없으면 까닭을 준다") {
            val days = (1..10).map { benchmarkDay(100L + it, date, stayMinutes = 80, servingMinutes = 10) }

            compare(STAY_MINUTES, listOf(ours()), days).run {
                value shouldBe null
                unavailableReason shouldBe UnavailableReason.SESSION_END_NOT_RECORDED
                groups shouldBe listOf(
                    BenchmarkComparisonDto(SAME_DAY, 10, null, null, null, null, UnavailableReason.SESSION_END_NOT_RECORDED)
                )
            }
            compare(SERVING_MINUTES, listOf(ours()), days).unavailableReason shouldBe UnavailableReason.NOT_ENOUGH_RECORDS
        }
    }

    describe("첫날보다 는 주문") {
        fun festival(workspaceId: Long, start: LocalDate, vararg orders: Int) =
            orders.mapIndexed { i, count -> benchmarkDay(workspaceId, start.plusDays(i.toLong()), totalOrders = count) }

        it("같은 둘째 날끼리 비교한다") {
            // 다른 주점 10곳은 둘째 날 20% 늘었고, 그날이 셋째 날인 주점과 첫날인 주점은 뺀다
            val secondDay = date.plusDays(1)
            val days = (1..10).flatMap { festival(100L + it, date, 50, 60) } +
                festival(200, date.minusDays(1), 50, 50, 500) + festival(201, secondDay, 90)
            val ourDays = festival(1, date, 72, 64)
            val all = ourDays + days

            val result = BenchmarkComparator(all).compare(
                ORDER_CHANGE_FROM_FIRST_DAY,
                ourDays.takeLast(1),
                listOf(BenchmarkGroup(SAME_DAY, all.filter { it.date == secondDay }), BenchmarkGroup(ALL_TIME, all)),
                1L
            )

            result.value shouldBe -0.11
            result.groups shouldBe listOf(
                BenchmarkComparisonDto(SAME_DAY, 11, null, -0.31, null, null, null),
                // 역대에는 하루 먼저 시작한 주점의 둘째 날(0%)도 든다
                BenchmarkComparisonDto(ALL_TIME, 12, null, -0.31, null, null, null)
            )
        }

        it("우리 첫날이면 비교할 것이 없다") {
            val days = (1..10).flatMap { festival(100L + it, date, 50, 60) }

            compare(ORDER_CHANGE_FROM_FIRST_DAY, festival(1, date, 72), days).run {
                value shouldBe null
                unavailableReason shouldBe UnavailableReason.NOT_ENOUGH_RECORDS
            }
        }
    }
})
