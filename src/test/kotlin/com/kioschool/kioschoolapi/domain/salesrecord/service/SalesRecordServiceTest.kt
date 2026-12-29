package com.kioschool.kioschoolapi.domain.salesrecord.service

import com.kioschool.kioschoolapi.domain.changelog.entity.ChangeLog
import com.kioschool.kioschoolapi.domain.changelog.entity.ChangeTargetType
import com.kioschool.kioschoolapi.domain.changelog.repository.ChangeLogRepository
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalDayDto
import com.kioschool.kioschoolapi.domain.order.repository.OrderRepository
import com.kioschool.kioschoolapi.domain.statistics.service.ServedTimeReader
import com.kioschool.kioschoolapi.factory.SampleEntity
import com.kioschool.kioschoolapi.factory.SampleEntity.SalesItem
import com.kioschool.kioschoolapi.factory.SampleEntity.newSalesOrder
import com.kioschool.kioschoolapi.global.common.util.BusinessPeriod
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.mockk
import java.time.LocalDate
import java.time.LocalDateTime

class SalesRecordServiceTest : DescribeSpec({
    val orderRepository = mockk<OrderRepository>()
    val changeLogRepository = mockk<ChangeLogRepository>()
    val sut = SalesRecordService(orderRepository, changeLogRepository, ServedTimeReader(changeLogRepository))

    val day = LocalDate.of(2027, 5, 20)
    val nextDay = day.plusDays(1)

    afterTest { clearAllMocks() }

    // 하루에 12건. 마지막 두 건은 자정을 넘긴다
    fun ordersOf(date: LocalDate, firstId: Long) = (0 until 12).map { index ->
        val at = if (index < 10) date.atTime(19, index) else date.plusDays(1).atTime(0, index)
        newSalesOrder(firstId + index, at, SalesItem(11))
    }

    fun soldOut(at: LocalDateTime) =
        ChangeLog(1, ChangeTargetType.PRODUCT, 11, "status", "SELLING", "SOLD_OUT").apply { createdAt = at }

    describe("getSoldOuts") {
        it("기간을 영업일로 나눠 날마다 계산한다") {
            val period = BusinessPeriod(day, day.plusDays(2))
            every { orderRepository.findValidOrders(1, period.startAt, period.endAt) } returns
                ordersOf(day, 1) + ordersOf(nextDay, 101)
            // 자정을 넘겨 누른 품절도 전날 것이다
            every { changeLogRepository.findProductStatusLogs(1, period.startAt, period.endAt) } returns
                listOf(soldOut(nextDay.atTime(0, 5)))

            val days = sut.getSoldOuts(1, period).days

            days.map { it.date } shouldBe listOf(day, nextDay, day.plusDays(2))
            days.map { it.items.size } shouldBe listOf(1, 0, 0)
            days.first().items.single().ordersAfter shouldBe 2
        }
    }

    describe("getTableUsage") {
        it("그날이 시작한 뒤로 테이블 수를 바꾼 기록으로 그날의 테이블 수를 되돌려 본다") {
            val workspace = SampleEntity.newWorkspace(1).apply { tableCount = 5 }
            every { orderRepository.findValidOrders(1, day.atTime(9, 0), nextDay.atTime(9, 0)) } returns emptyList()
            every { changeLogRepository.findTableCountLogsSince(1, day.atTime(9, 0)) } returns listOf(
                ChangeLog(1, ChangeTargetType.WORKSPACE, 1, "table_count", "30", "5").apply { createdAt = nextDay.atTime(12, 0) }
            )

            sut.getTableUsage(workspace, day, nextDay.atTime(20, 0)).tableCount shouldBe 30
        }
    }

    describe("getSoldOutSummary") {
        it("주문이 없던 날인지까지 본다") {
            every { orderRepository.findValidOrders(1, any(), any()) } returns emptyList()
            every { changeLogRepository.findProductStatusLogs(1, any(), any()) } returns emptyList()

            sut.getSoldOutSummary(1, day).unavailableReason?.name shouldBe "NO_ORDERS"
        }
    }

    describe("getPrepBase") {
        val festivalDay = FestivalDayDto(day, orderCount = 12, closed = false)

        beforeTest {
            every { changeLogRepository.findProductStatusLogs(1, any(), any()) } returns
                listOf(soldOut(nextDay.atTime(0, 5)))
        }

        it("그날 주문과 품절을 준다") {
            val orders = ordersOf(day, 1)
            every { orderRepository.findValidOrders(1, day.atTime(9, 0), nextDay.atTime(9, 0)) } returns orders

            val base = sut.getPrepBase(1, festivalDay)

            base?.date shouldBe day
            base?.closed shouldBe false
            base?.orders shouldBe orders
            base?.soldOuts?.single()?.ordersAfter shouldBe 2
        }

        it("그 사이 주문이 모두 취소됐으면 기록이 없는 것으로 본다") {
            every { orderRepository.findValidOrders(1, any(), any()) } returns emptyList()

            sut.getPrepBase(1, festivalDay) shouldBe null
        }
    }
})
