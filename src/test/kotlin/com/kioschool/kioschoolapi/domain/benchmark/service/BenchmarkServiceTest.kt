package com.kioschool.kioschoolapi.domain.benchmark.service

import com.kioschool.kioschoolapi.domain.benchmark.benchmarkDay
import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkDay
import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkGroupDto
import com.kioschool.kioschoolapi.domain.benchmark.dto.DailySalesRangeDto
import com.kioschool.kioschoolapi.domain.benchmark.dto.DailySalesRowDto
import com.kioschool.kioschoolapi.domain.benchmark.enums.BenchmarkGroupCode
import com.kioschool.kioschoolapi.domain.benchmark.enums.BenchmarkMetric
import com.kioschool.kioschoolapi.domain.statistics.repository.DailyOrderStatisticRepository
import com.kioschool.kioschoolapi.domain.workspace.dto.common.WorkspaceTableCount
import com.kioschool.kioschoolapi.domain.workspace.repository.WorkspaceTableRepository
import com.kioschool.kioschoolapi.factory.SampleEntity
import com.kioschool.kioschoolapi.global.common.enums.UnavailableReason
import com.kioschool.kioschoolapi.global.common.util.BusinessPeriod
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.time.LocalDate
import java.time.LocalDateTime

class BenchmarkServiceTest : DescribeSpec({
    val statisticRepository = mockk<DailyOrderStatisticRepository>()
    val tableRepository = mockk<WorkspaceTableRepository>()
    val sut = BenchmarkService(statisticRepository, tableRepository)

    val festivalDay = LocalDate.of(2027, 5, 20)
    val lastFall = LocalDate.of(2026, 10, 1)
    val nextNoon = LocalDateTime.of(2027, 5, 21, 12, 0)
    val workspace = SampleEntity.newWorkspace(1).apply { tableCount = 25 }
    val others = 101L..112L

    fun opened(workspaceIds: Iterable<Long>, date: LocalDate) =
        workspaceIds.map { benchmarkDay(it, date) }

    fun givenDays(days: List<BenchmarkDay>) {
        every { statisticRepository.findBenchmarkDays(any()) } returns days
    }

    beforeEach {
        givenDays(opened(others, festivalDay) + opened(others, lastFall))
        every { tableRepository.countByEachWorkspace() } returns others.map { WorkspaceTableCount(it, 25) }
    }
    afterEach { clearAllMocks() }

    fun sameDay(date: LocalDate, now: LocalDateTime) =
        sut.getAvailability(workspace, date, now).groups.single { it.group == BenchmarkGroupCode.SAME_DAY }

    describe("getDailySales") {
        val today = LocalDate.of(2027, 5, 21)
        val secondDay = lastFall.plusDays(1)

        fun givenSales(tableCount: Int = 25) {
            // 101번 주점은 하루 평균 100만 원 50건, 102번은 110만 원 51건, ...
            givenDays(
                others.flatMapIndexed { index, id ->
                    listOf(
                        benchmarkDay(id, lastFall, totalOrders = 40 + index, totalRevenue = 800_000L + index * 100_000),
                        benchmarkDay(id, secondDay, totalOrders = 60 + index, totalRevenue = 1_200_000L + index * 100_000)
                    )
                } + benchmarkDay(1, lastFall, totalOrders = 900, totalRevenue = 90_000_000)
            )
            every { tableRepository.countByEachWorkspace() } returns others.map { WorkspaceTableCount(it, tableCount.toLong()) }
        }

        it("테이블 수가 비슷한 주점의 하루 평균 매출과 주문 수를 범위로 준다. 우리 기록은 넣지 않는다") {
            givenSales()

            sut.getDailySales(workspace, listOf(25), today).rows shouldBe listOf(
                DailySalesRowDto(
                    tableCount = 25,
                    workspaceCount = 12,
                    revenue = DailySalesRangeDto(p25 = 1_275_000, median = 1_550_000, p75 = 1_825_000),
                    orders = DailySalesRangeDto(p25 = 53, median = 56, p75 = 58),
                    unavailableReason = null
                )
            )
        }

        it("테이블 수를 안 보내면 우리 테이블 수로 준다") {
            givenSales()

            sut.getDailySales(workspace, emptyList(), today).rows.map { it.tableCount } shouldBe listOf(25)
        }

        it("비슷한 주점이 모자라면 모든 주점 값으로 대신하지 않고 비워 둔다") {
            givenSales()

            sut.getDailySales(workspace, listOf(25, 60), today).rows.last() shouldBe
                DailySalesRowDto(60, 0, null, null, UnavailableReason.NOT_ENOUGH_PEERS)
        }

        it("같은 테이블 수를 두 번 보내면 한 번만 준다") {
            givenSales()

            sut.getDailySales(workspace, listOf(30, 25, 30), today).rows.map { it.tableCount } shouldBe listOf(30, 25)
        }

        it("0개나 너무 많은 테이블 수, 너무 많은 줄은 받지 않는다") {
            listOf(listOf(0), listOf(301), (1..21).toList()).forEach { tableCounts ->
                shouldThrow<CustomException> { sut.getDailySales(workspace, tableCounts, today) }
                    .errorCode shouldBe ErrorCode.INVALID_INPUT
            }
        }
    }

    describe("getAvailability") {
        it("같은 날, 비슷한 테이블 수, 역대 순으로 준다") {
            sut.getAvailability(workspace, festivalDay, nextNoon).groups shouldBe listOf(
                BenchmarkGroupDto(BenchmarkGroupCode.SAME_DAY, 12, null, null, null),
                BenchmarkGroupDto(BenchmarkGroupCode.SIMILAR_TABLES, 12, 19, 33, null),
                BenchmarkGroupDto(BenchmarkGroupCode.ALL_TIME, 12, null, null, null)
            )
        }

        it("날짜가 없으면 같은 날은 뺀다") {
            sut.getAvailability(workspace, null, nextNoon).groups.map { it.group } shouldBe
                listOf(BenchmarkGroupCode.SIMILAR_TABLES, BenchmarkGroupCode.ALL_TIME)
        }

        it("10곳이 안 되면 주점 수와 까닭을 같이 준다") {
            givenDays(opened(others.take(4), festivalDay) + opened(others, lastFall))

            sameDay(festivalDay, nextNoon) shouldBe
                BenchmarkGroupDto(BenchmarkGroupCode.SAME_DAY, 4, null, null, UnavailableReason.NOT_ENOUGH_PEERS)
        }

        it("오늘은 아직 비교할 수 없다") {
            sameDay(nextNoon.toLocalDate(), nextNoon) shouldBe
                BenchmarkGroupDto(BenchmarkGroupCode.SAME_DAY, null, null, null, UnavailableReason.DAY_NOT_CLOSED)
        }

        it("통계를 만드는 동안은 어제도 비교할 수 없다") {
            val group = sameDay(festivalDay, LocalDateTime.of(2027, 5, 21, 9, 9))

            group.workspaceCount shouldBe null
            group.unavailableReason shouldBe UnavailableReason.DAY_NOT_CLOSED
        }

        it("9시 10분부터 어제를 비교한다") {
            val group = sameDay(festivalDay, LocalDateTime.of(2027, 5, 21, 9, 10))

            group.workspaceCount shouldBe 12
            group.unavailableReason shouldBe null
        }

        it("주문 15건을 기준으로 읽는다") {
            sut.getAvailability(workspace, festivalDay, nextNoon)

            verify(exactly = 1) { statisticRepository.findBenchmarkDays(15) }
        }

        it("7월 1일 새벽은 봄으로 본다") {
            givenDays(opened(others, LocalDate.of(2026, 3, 1)))

            val similar = sut.getAvailability(workspace, null, LocalDateTime.of(2027, 7, 1, 1, 0)).groups.first()

            similar.group shouldBe BenchmarkGroupCode.SIMILAR_TABLES
            similar.workspaceCount shouldBe 12
        }
    }

    describe("compare") {
        val metrics = listOf(BenchmarkMetric.REVENUE_PER_USED_TABLE)
        val oneDay = BusinessPeriod(festivalDay, festivalDay)

        fun compare(period: BusinessPeriod = oneDay, now: LocalDateTime = nextNoon) =
            sut.compare(workspace, period, metrics, now).metrics.single()

        it("하루를 물으면 같은 날 영업한 주점과 역대 주점 둘 다와 비교한다") {
            givenDays(opened(others, festivalDay) + opened(others, lastFall) + opened(listOf(1), festivalDay))

            compare().run {
                value shouldBe 160_000L
                groups.map { it.group to it.workspaceCount } shouldBe
                    listOf(BenchmarkGroupCode.SAME_DAY to 13, BenchmarkGroupCode.ALL_TIME to 13)
            }
        }

        it("여러 날을 물으면 그 기간의 우리 기록을 역대 주점하고만 비교한다") {
            givenDays(
                opened(others, festivalDay) + opened(listOf(1), lastFall) +
                    benchmarkDay(1, festivalDay, totalRevenue = 1_000_000) +
                    benchmarkDay(1, festivalDay.plusDays(1), totalRevenue = 2_000_000)
            )

            compare(BusinessPeriod(festivalDay, festivalDay.plusDays(1)), nextNoon.plusDays(1)).run {
                value shouldBe 150_000L
                groups.map { it.group } shouldBe listOf(BenchmarkGroupCode.ALL_TIME)
            }
        }

        it("아직 안 끝난 날은 비교하지 않는다") {
            givenDays(opened(others, festivalDay) + opened(listOf(1), festivalDay))

            compare(now = LocalDateTime.of(2027, 5, 21, 9, 9)).run {
                value shouldBe null
                unavailableReason shouldBe UnavailableReason.DAY_NOT_CLOSED
                groups.map { it.unavailableReason }.distinct() shouldBe listOf(UnavailableReason.DAY_NOT_CLOSED)
            }
        }

        it("축제 중에 기간으로 물으면 끝난 날까지만 센다") {
            givenDays(
                opened(others, festivalDay) + benchmarkDay(1, festivalDay, totalRevenue = 1_000_000) +
                    benchmarkDay(1, festivalDay.plusDays(1), totalRevenue = 2_000_000)
            )

            compare(BusinessPeriod(festivalDay, festivalDay.plusDays(2)), LocalDateTime.of(2027, 5, 22, 9, 5))
                .value shouldBe 100_000L
        }

        it("우리 기록이 비교에 넣을 만큼 안 되면 까닭을 준다") {
            compare().run {
                value shouldBe null
                unavailableReason shouldBe UnavailableReason.NOT_ENOUGH_RECORDS
                groups.map { it.group } shouldBe listOf(BenchmarkGroupCode.SAME_DAY, BenchmarkGroupCode.ALL_TIME)
            }
        }

        it("첫날보다 는 주문은 하루만 물을 수 있다") {
            shouldThrow<CustomException> {
                sut.compare(
                    workspace,
                    BusinessPeriod(festivalDay, festivalDay.plusDays(1)),
                    listOf(BenchmarkMetric.ORDER_CHANGE_FROM_FIRST_DAY),
                    nextNoon
                )
            }.errorCode shouldBe ErrorCode.INVALID_INPUT
        }
    }

    describe("getAllTime") {
        it("지금 시즌까지 모든 날을 준다") {
            val group = sut.getAllTime(workspace)

            group.code shouldBe BenchmarkGroupCode.ALL_TIME
            group.days.map { it.date }.toSet() shouldBe setOf(lastFall, festivalDay)
        }
    }

    describe("getSimilarTables") {
        it("그 날짜의 직전 두 시즌에서 테이블 수가 비슷한 주점을 고른다") {
            val group = sut.getSimilarTables(workspace, festivalDay.plusDays(1))

            group.code shouldBe BenchmarkGroupCode.SIMILAR_TABLES
            group.workspaceCount shouldBe 12
            // 지금 하고 있는 봄 시즌의 5/20은 넣지 않는다
            group.days.map { it.date }.distinct() shouldBe listOf(lastFall)
        }

        it("가을 첫날을 준비하면 방금 끝난 봄도 넣는다") {
            val group = sut.getSimilarTables(workspace, LocalDate.of(2027, 7, 1))

            group.days.map { it.date }.toSet() shouldBe setOf(lastFall, festivalDay)
        }
    }
})
