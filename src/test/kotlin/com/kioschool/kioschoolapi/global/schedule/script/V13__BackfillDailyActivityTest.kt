package com.kioschool.kioschoolapi.global.schedule.script

import com.kioschool.kioschoolapi.domain.statistics.dto.DailyActivity
import com.kioschool.kioschoolapi.domain.statistics.dto.OrdersByHalfHour
import com.kioschool.kioschoolapi.domain.statistics.dto.PopularProducts
import com.kioschool.kioschoolapi.domain.statistics.entity.DailyOrderStatistic
import com.kioschool.kioschoolapi.domain.statistics.repository.DailyOrderStatisticRepository
import com.kioschool.kioschoolapi.domain.statistics.service.StatisticsCalculator
import com.kioschool.kioschoolapi.domain.workspace.entity.Workspace
import com.kioschool.kioschoolapi.global.common.entity.BaseEntity
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.mockk.*
import jakarta.persistence.EntityManager
import java.time.LocalDate
import java.time.LocalDateTime

class V13__BackfillDailyActivityTest : DescribeSpec({
    val dailyOrderStatisticRepository = mockk<DailyOrderStatisticRepository>()
    val statisticsCalculator = mockk<StatisticsCalculator>()
    val entityManager = mockk<EntityManager>(relaxed = true)
    val sut = V13__BackfillDailyActivity(dailyOrderStatisticRepository, statisticsCalculator, entityManager)

    val day = LocalDate.of(2026, 5, 19)
    val originalUpdatedAt = LocalDateTime.of(2026, 5, 20, 9, 5)
    val activity = DailyActivity(
        firstOrderAt = day.atTime(18, 3),
        lastOrderAt = day.atTime(23, 41),
        usedTableCount = 18,
        soldMenuCount = 12,
        stayMinutesMedian = 95,
        servingMinutesMedian = 14,
        ordersByHalfHour = listOf(mockk<OrdersByHalfHour>())
    )

    fun statistic(id: Long, excludedFromCalendar: Boolean = false): DailyOrderStatistic {
        val statistic = DailyOrderStatistic(
            workspace = mockk<Workspace> { every { this@mockk.id } returns id * 100 },
            referenceDate = day,
            totalSalesVolume = 0,
            totalRevenue = 0,
            averageOrderAmount = 0,
            totalOrders = 20,
            averageOrdersPerTable = 0.0,
            tableTurnoverRate = 0.0,
            averageStayTimeMinutes = 0.0,
            previousDayComparison = null,
            salesByHour = emptyList(),
            popularProducts = PopularProducts(emptyList(), emptyList(), emptyList()),
            excludedFromCalendar = excludedFromCalendar
        )
        // id는 DB가 매기는 값이라 직접 넣는다
        BaseEntity::class.java.getDeclaredField("id").apply { isAccessible = true }.set(statistic, id)
        statistic.updatedAt = originalUpdatedAt.plusMinutes(id - 1)
        return statistic
    }

    fun rows(vararg statistics: DailyOrderStatistic) {
        val byId = statistics.associateBy { it.id }
        every { dailyOrderStatisticRepository.findIdsWithoutActivity() } returns statistics.map { it.id }
        every { dailyOrderStatisticRepository.findAllById(any()) } answers {
            firstArg<Iterable<Long>>().map { byId.getValue(it) }
        }
    }

    beforeTest {
        every { dailyOrderStatisticRepository.restoreUpdatedAt(any(), any()) } returns 1
        every { statisticsCalculator.calculateActivity(any(), any()) } returns activity
    }
    afterTest { clearAllMocks() }

    describe("run") {
        it("새 칸을 채우고 updatedAt을 원래 값으로 되돌린다") {
            val statistic = statistic(1L)
            rows(statistic)

            sut.run()

            statistic.firstOrderAt shouldBe activity.firstOrderAt
            statistic.lastOrderAt shouldBe activity.lastOrderAt
            statistic.usedTableCount shouldBe 18
            statistic.soldMenuCount shouldBe 12
            statistic.stayMinutesMedian shouldBe 95
            statistic.servingMinutesMedian shouldBe 14
            statistic.ordersByHalfHour shouldBe activity.ordersByHalfHour
            verify { statisticsCalculator.calculateActivity(100L, day) }
            verifyOrder {
                entityManager.flush()
                dailyOrderStatisticRepository.restoreUpdatedAt(1L, originalUpdatedAt)
                entityManager.clear()
            }
        }

        it("달력에서 숨긴 줄은 숨긴 채로 둔다") {
            val statistic = statistic(1L, excludedFromCalendar = true)
            rows(statistic)

            sut.run()

            statistic.usedTableCount shouldBe 18
            statistic.excludedFromCalendar shouldBe true
        }

        it("한 줄이 실패해도 나머지를 채운다") {
            val failing = statistic(1L)
            val next = statistic(2L)
            rows(failing, next)
            every { statisticsCalculator.calculateActivity(100L, day) } throws IllegalStateException("broken")

            sut.run()

            failing.firstOrderAt shouldBe null
            next.firstOrderAt shouldBe activity.firstOrderAt
            verify(exactly = 1) { dailyOrderStatisticRepository.restoreUpdatedAt(any(), any()) }
            verify { dailyOrderStatisticRepository.restoreUpdatedAt(2L, originalUpdatedAt.plusMinutes(1)) }
        }

        it("51줄이면 두 번에 나눠 flush한다") {
            rows(*(1L..51L).map { statistic(it) }.toTypedArray())

            sut.run()

            verify(exactly = 2) { entityManager.flush() }
            verify(exactly = 2) { entityManager.clear() }
            verify(exactly = 51) { dailyOrderStatisticRepository.restoreUpdatedAt(any(), any()) }
        }

        it("채울 줄이 없으면 아무것도 하지 않는다") {
            rows()

            sut.run()

            verify(exactly = 0) { statisticsCalculator.calculateActivity(any(), any()) }
            verify(exactly = 0) { entityManager.flush() }
        }
    }
})
