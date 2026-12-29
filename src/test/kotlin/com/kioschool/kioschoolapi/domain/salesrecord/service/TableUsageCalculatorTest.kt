package com.kioschool.kioschoolapi.domain.salesrecord.service

import com.kioschool.kioschoolapi.domain.changelog.entity.ChangeLog
import com.kioschool.kioschoolapi.domain.changelog.entity.ChangeTargetType
import com.kioschool.kioschoolapi.domain.order.entity.GhostType
import com.kioschool.kioschoolapi.domain.order.entity.Order
import com.kioschool.kioschoolapi.domain.salesrecord.dto.FullTablesDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.StayDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.TableSlotDto
import com.kioschool.kioschoolapi.factory.SampleEntity
import com.kioschool.kioschoolapi.factory.SampleEntity.SalesItem
import com.kioschool.kioschoolapi.factory.SampleEntity.newSalesOrder
import com.kioschool.kioschoolapi.global.common.enums.UnavailableReason
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import java.time.LocalDate
import java.time.LocalDateTime

class TableUsageCalculatorTest : DescribeSpec({
    val day = LocalDate.of(2027, 5, 20)
    val nextMorning = day.plusDays(1).atTime(10, 0)
    var nextId = 1L

    beforeEach { nextId = 1 }

    fun at(hour: Int, minute: Int = 0): LocalDateTime =
        if (hour < 24) day.atTime(hour, minute) else day.plusDays(1).atTime(hour - 24, minute)

    /** 주문 한 건을 받은 이용. 주문은 앉자마자 넣는다. */
    fun use(
        table: Int,
        from: LocalDateTime,
        until: LocalDateTime?,
        orderedAt: LocalDateTime = from,
        ghostType: GhostType = GhostType.NONE
    ): Order {
        val id = nextId++
        val session = SampleEntity.orderSessionWithId(id, tableNumber = table).apply {
            createdAt = from
            endAt = until
            this.ghostType = ghostType
        }
        return newSalesOrder(id, orderedAt, SalesItem(11), tableNumber = table, orderSession = session)
    }

    fun calculate(
        orders: List<Order>,
        tableCount: Int = 25,
        logs: List<ChangeLog> = emptyList(),
        now: LocalDateTime = nextMorning,
        date: LocalDate = day
    ) = TableUsageCalculator.calculate(date, orders, TableCountHistory(logs, tableCount), now)

    describe("쓴 테이블") {
        it("30분 칸마다 걸친 이용이 있는 테이블을 센다. 정각에 끝난 이용은 그 칸에 넣지 않는다") {
            val usage = calculate(listOf(use(1, at(20, 10), at(21, 0)), use(2, at(20, 40), at(21, 20))))

            usage.slots shouldBe listOf(
                TableSlotDto(at(20, 0), 1), TableSlotDto(at(20, 30), 2), TableSlotDto(at(21, 0), 1)
            )
            usage.maxUsedTables shouldBe 2
            usage.tableCount shouldBe 25
        }

        it("같은 칸에서 한 테이블에 두 팀이 앉았어도 한 개로 센다") {
            calculate(listOf(use(1, at(20, 0), at(20, 10)), use(1, at(20, 15), at(20, 29)))).maxUsedTables shouldBe 1
        }

        it("장난이나 연습으로 표시된 이용은 뺀다") {
            calculate(listOf(use(1, at(20, 0), at(20, 20)), use(2, at(20, 0), at(20, 20), ghostType = GhostType.USER)))
                .maxUsedTables shouldBe 1
        }

        it("종료를 잊었다가 2시간 넘게 지나 누른 이용은 마지막 주문까지만 쓴 것으로 본다") {
            calculate(listOf(use(1, at(20, 0), at(24, 0), orderedAt = at(20, 40)))).slots.last().startAt shouldBe at(20, 30)
        }

        it("지금 앉아 있는 팀은 지금까지 쓴 것으로 본다. 마지막 주문이 2시간 전이면 거기까지만 본다") {
            val usage = calculate(listOf(use(1, at(20, 0), null), use(2, at(18, 0), null)), now = at(21, 10))

            usage.slots.last() shouldBe TableSlotDto(at(21, 0), 1)
            usage.slots.first() shouldBe TableSlotDto(at(18, 0), 1)
            usage.slots.first { it.startAt == at(18, 30) }.usedTables shouldBe 0
        }

        it("이용 기록이 없으면 비어 있다") {
            val usage = calculate(emptyList())

            usage.slots shouldBe emptyList()
            usage.maxUsedTables shouldBe 0
            usage.peakFrom shouldBe null
            usage.stay shouldBe StayDto(null, 0, UnavailableReason.NO_ORDERS)
            usage.full shouldBe FullTablesDto(null, null, null, UnavailableReason.NO_ORDERS)
        }
    }

    it("손님이 몰리는 시간은 쓴 테이블이 가장 많을 때의 75% 이상인 첫 칸부터 마지막 칸까지다") {
        // 19시 2개, 19시 30분 3개, 20시 4개, 20시 30분 2개, 21시 3개, 21시 30분 1개
        val usage = calculate(
            listOf(
                use(1, at(19, 0), at(22, 0), orderedAt = at(20, 30)), use(2, at(19, 0), at(21, 0)), use(3, at(19, 30), at(20, 30)),
                use(4, at(20, 0), at(20, 30)), use(5, at(21, 0), at(21, 30)), use(6, at(21, 0), at(21, 30))
            )
        )

        usage.slots.map { it.usedTables } shouldBe listOf(2, 3, 4, 2, 3, 1)
        usage.peakFrom shouldBe at(19, 30)
        usage.peakUntil shouldBe at(21, 30)
    }

    describe("머문 시간") {
        it("직접 끝낸 이용이 10팀이면 가운데 값을 준다") {
            calculate((1..10).map { use(it, at(20, 0), at(21, 3)) }).stay shouldBe StayDto(63, 10, null)
        }

        it("9팀이면 사용 종료를 잘 안 눌렀다고 한다") {
            val orders = (1..9).map { use(it, at(20, 0), at(21, 3)) } + use(10, at(20, 0), at(20, 0))

            calculate(orders).stay shouldBe StayDto(null, 9, UnavailableReason.SESSION_END_NOT_RECORDED)
        }
    }

    describe("모두 찬 시간") {
        // 테이블 2개. 1번은 20:00~20:50에 쓰고 21:00에 다시 차고, 2번은 20:10~22:00
        fun fullDay() = listOf(
            use(1, at(20, 0), at(20, 50)), use(2, at(20, 10), at(22, 0)), use(1, at(21, 0), at(21, 45))
        )

        it("모든 테이블을 쓴 시간과, 그동안 난 자리, 15분 안에 다시 찬 자리를 센다") {
            // 20:10~20:50 40분, 21:00~21:45 45분
            calculate(fullDay(), tableCount = 2).full shouldBe FullTablesDto(85, 2, 1, null)
        }

        it("15분이 지나 다시 찬 자리는 다시 찼다고 보지 않는다") {
            val orders = listOf(
                use(1, at(20, 0), at(20, 50)), use(2, at(20, 0), at(22, 0)), use(1, at(21, 6), at(21, 45))
            )

            calculate(orders, tableCount = 2).full.refilledCount shouldBe 0
        }

        it("테이블이 남으면 0분이다") {
            calculate(fullDay(), tableCount = 3).full shouldBe FullTablesDto(0, 0, 0, null)
        }

        it("영업 중에 테이블을 늘렸으면 늘린 뒤로는 모두 찬 것이 아니다") {
            val log = ChangeLog(1, ChangeTargetType.WORKSPACE, 1, "table_count", "2", "3").apply { createdAt = at(20, 30) }

            val usage = calculate(fullDay(), tableCount = 3, logs = listOf(log))

            usage.full.minutes shouldBe 20
            usage.tableCount shouldBe 3
        }

        it("모두 찬 뒤에 테이블을 늘리고 새 번호를 썼어도, 그 전에 찬 시간은 그대로다") {
            val log = ChangeLog(1, ChangeTargetType.WORKSPACE, 1, "table_count", "2", "3").apply { createdAt = at(22, 0) }

            calculate(fullDay() + use(3, at(22, 10), at(23, 0)), tableCount = 3, logs = listOf(log)).full shouldBe
                FullTablesDto(85, 2, 1, null)
        }

        it("테이블 수를 기록하기 전의 날은 그날 쓴 가장 큰 테이블 번호보다 작게 보지 않는다") {
            val orders = listOf(use(1, at(20, 0), at(21, 0)), use(30, at(20, 0), at(21, 0)))
            val usage = calculate(orders, tableCount = 1, date = LocalDate.of(2026, 10, 9))

            usage.tableCount shouldBe 30
            usage.full.minutes shouldBe 0
        }

        it("직접 끝낸 이용이 80%가 안 되면 주지 않는다") {
            val closedByHand = (1..7).map { use(it, at(20, 0), at(21, 0)) }
            val closedByBatch = (8..10).map { use(it, at(20, 0), at(20, 0)) }

            calculate(closedByHand + closedByBatch, tableCount = 10).full shouldBe
                FullTablesDto(null, null, null, UnavailableReason.SESSION_END_NOT_RECORDED)
            calculate(closedByHand + use(8, at(20, 0), at(21, 0)) + closedByBatch.take(2), tableCount = 10)
                .full.unavailableReason shouldBe null
        }

        it("지금 앉아 있는 팀은 종료를 안 누른 것으로 치지 않는다") {
            val orders = listOf(use(1, at(20, 0), at(20, 50)), use(2, at(20, 0), null), use(1, at(20, 55), null))

            calculate(orders, tableCount = 2, now = at(21, 5)).full shouldBe FullTablesDto(60, 1, 1, null)
        }
    }
})
