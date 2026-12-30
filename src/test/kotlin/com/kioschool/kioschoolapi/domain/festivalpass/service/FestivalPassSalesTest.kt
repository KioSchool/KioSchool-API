package com.kioschool.kioschoolapi.domain.festivalpass.service

import com.kioschool.kioschoolapi.domain.festival.dto.FestivalPhase
import com.kioschool.kioschoolapi.domain.festivalpass.enums.FestivalPassRequestStatus
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import java.time.LocalDateTime

class FestivalPassSalesTest : DescribeSpec({
    val noon = LocalDateTime.of(2027, 5, 10, 12, 0)

    fun issued(id: Long, minutes: Long, source: String = "TABLE_LIMIT", phase: FestivalPhase? = FestivalPhase.UPCOMING) =
        fixtureRequest(
            id, FestivalPassRequestStatus.ISSUED, handledAt = noon.plusMinutes(minutes), source = source, phase = phase
        )

    describe("calculate") {
        it("판매 현황") {
            val a = issued(11L, 18, "TABLE_LIMIT", FestivalPhase.UPCOMING)
            val b = issued(12L, 70, "SETTLEMENT", null)
            val c = fixtureRequest(13L, FestivalPassRequestStatus.REFUNDED, handledAt = noon)
            val d = fixtureRequest(14L, FestivalPassRequestStatus.DEPOSIT_NOT_FOUND, handledAt = noon)
            val passes = listOf(fixturePass(21L, a), fixturePass(22L, b), fixturePass(23L))

            val sales = FestivalPassSales.calculate(listOf(a, b, c, d), passes, 7)

            sales.issuedCount shouldBe 2
            sales.freeIssuedCount shouldBe 1
            sales.revenue shouldBe 9800L
            sales.refundedCount shouldBe 1
            sales.medianHandlingMinutes shouldBe 44
            sales.handledWithinHourCount shouldBe 1
            sales.openedWorkspaceCount shouldBe 7
            sales.requestedCount shouldBe 4
            sales.byPhase shouldBe mapOf(
                FestivalPhase.UPCOMING to 1, FestivalPhase.ONGOING to 0, FestivalPhase.ENDED to 0
            )
            sales.bySource shouldBe mapOf("TABLE_LIMIT" to 1, "SETTLEMENT" to 1)
        }

        it("환불하고 다시 산 계정은 한 번만 센다") {
            val buyer = fixtureUser(501L)
            val refunded =
                fixtureRequest(11L, FestivalPassRequestStatus.REFUNDED, user = buyer, handledAt = noon)
            val again = fixtureRequest(12L, FestivalPassRequestStatus.ISSUED, user = buyer, handledAt = noon)

            FestivalPassSales.calculate(listOf(refunded, again), emptyList(), 0).requestedCount shouldBe 1
        }

        it("발급한 뒤에 환불한 패스는 판매와 매출에서 빼고 환불로 센다") {
            val refunded = fixtureRequest(11L, FestivalPassRequestStatus.REFUNDED, handledAt = noon)
            val pass = fixturePass(21L, refunded).apply { revokedAt = noon }

            val sales = FestivalPassSales.calculate(listOf(refunded, issued(12L, 18)), listOf(pass), 0)

            sales.issuedCount shouldBe 1
            sales.revenue shouldBe 4900L
            sales.refundedCount shouldBe 1
            sales.freeIssuedCount shouldBe 0
        }

        it("발급이 하나도 없으면 걸린 시간은 비운다") {
            val requested = fixtureRequest(11L, FestivalPassRequestStatus.REQUESTED)

            FestivalPassSales.calculate(listOf(requested), emptyList(), 0).medianHandlingMinutes shouldBe null
        }

        it("중앙값의 평균은 반올림하고 60분은 1시간 안이다") {
            val sales = FestivalPassSales.calculate(listOf(issued(11L, 60), issued(12L, 61)), emptyList(), 0)

            sales.medianHandlingMinutes shouldBe 61
            sales.handledWithinHourCount shouldBe 1
        }

        it("취소한 무료 패스는 무료 발급으로 세지 않는다") {
            val revoked = fixturePass(23L).apply { revokedAt = noon }

            FestivalPassSales.calculate(emptyList(), listOf(revoked), 0).freeIssuedCount shouldBe 0
        }
    }
})
