package com.kioschool.kioschoolapi.domain.benchmark.service

import com.kioschool.kioschoolapi.domain.benchmark.benchmarkDay
import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkDay
import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkGroupDto
import com.kioschool.kioschoolapi.domain.benchmark.enums.BenchmarkGroupCode
import com.kioschool.kioschoolapi.domain.statistics.repository.DailyOrderStatisticRepository
import com.kioschool.kioschoolapi.domain.workspace.dto.common.WorkspaceTableCount
import com.kioschool.kioschoolapi.domain.workspace.repository.WorkspaceTableRepository
import com.kioschool.kioschoolapi.factory.SampleEntity
import com.kioschool.kioschoolapi.global.common.enums.UnavailableReason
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
