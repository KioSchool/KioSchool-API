package com.kioschool.kioschoolapi.domain.festivalpass.service

import com.kioschool.kioschoolapi.domain.festivalpass.enums.FestivalPassHistoryStatus
import com.kioschool.kioschoolapi.domain.festivalpass.enums.FestivalPassRequestStatus
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import java.time.LocalDateTime

class FestivalPassHistoryTest : DescribeSpec({
    fun at(day: Int, hour: Int, minute: Int = 0) = LocalDateTime.of(2027, 5, day, hour, minute)

    describe("build") {
        it("지난 기록은 요청과 무료 발급을 처리한 순서로 합친다") {
            val issued = fixtureRequest(11L, FestivalPassRequestStatus.ISSUED, handledAt = at(10, 11, 40))
            val notFound = fixtureRequest(12L, FestivalPassRequestStatus.DEPOSIT_NOT_FOUND, handledAt = at(9, 22, 40))
            val paid = fixturePass(21L, issued)
            val free = fixturePass(22L, issuedAt = at(10, 9, 5))

            val rows = FestivalPassHistory.build(listOf(notFound, issued), listOf(free, paid), null, null, 0, 20)
                .rows.content

            rows.map { it.status } shouldBe listOf(
                FestivalPassHistoryStatus.ISSUED,
                FestivalPassHistoryStatus.ISSUED_FREE,
                FestivalPassHistoryStatus.DEPOSIT_NOT_FOUND
            )
            rows.map { it.requestId } shouldBe listOf(11L, null, 12L)
            rows.map { it.passId } shouldBe listOf(21L, 22L, null)
            rows.map { it.season } shouldBe List(3) { "2027-SPRING" }
            rows[1].amount shouldBe 0
            rows[1].reason shouldBe "행사 지원"
        }

        it("확인 중인 요청은 지난 기록에 없다") {
            val requested = fixtureRequest(11L, FestivalPassRequestStatus.REQUESTED)

            val history = FestivalPassHistory.build(listOf(requested), emptyList(), null, null, 0, 20)

            history.rows.content shouldBe emptyList()
            history.rows.totalElements shouldBe 0L
        }

        it("돈이 안 들어와 닫은 요청도 지난 기록에 남는다") {
            val cancelled = fixtureRequest(11L, FestivalPassRequestStatus.CANCELLED, handledAt = at(10, 11))

            val history = FestivalPassHistory.build(listOf(cancelled), emptyList(), null, null, 0, 20)

            history.rows.content.single().status shouldBe FestivalPassHistoryStatus.CANCELLED
            history.counts[FestivalPassHistoryStatus.CANCELLED] shouldBe 1
        }

        it("취소한 무료 패스는 취소한 때로 나온다") {
            val free = fixturePass(22L, issuedAt = at(10, 9)).apply {
                revokedAt = at(11, 15)
                revokedBy = "다른 관리자"
                revokedReason = "잘못 발급"
            }

            val row = FestivalPassHistory.build(emptyList(), listOf(free), null, null, 0, 20).rows.content.single()

            row.status shouldBe FestivalPassHistoryStatus.REVOKED
            row.handledAt shouldBe at(11, 15)
            row.handledBy shouldBe "다른 관리자"
            row.reason shouldBe "잘못 발급"
        }

        val of88 = fixtureRequest(11L, FestivalPassRequestStatus.ISSUED, workspaceId = 88L, handledAt = at(10, 11))
        val of188 = fixtureRequest(12L, FestivalPassRequestStatus.ISSUED, workspaceId = 188L, handledAt = at(10, 12))

        fun search(keyword: String) =
            FestivalPassHistory.build(listOf(of88, of188), emptyList(), null, keyword, 0, 20)
                .rows.content.map { it.workspace.id }

        it("무료 발급은 K를 붙인 주점 번호로도 찾는다") {
            val free = fixturePass(22L, workspaceId = 490L)

            fun found(keyword: String) =
                FestivalPassHistory.build(emptyList(), listOf(free), null, keyword, 0, 20)
                    .rows.content.map { it.workspace.id }

            found("490") shouldBe listOf(490L)
            found("K490") shouldBe listOf(490L)
            found("k490") shouldBe listOf(490L)
            found("K49") shouldBe emptyList()
        }

        it("주점 ID로 찾으면 그 주점만 나온다") {
            search("88") shouldBe listOf(88L)
        }

        it("입금자 이름 모양으로 찾으면 똑같은 것만 나온다") {
            search("K188") shouldBe listOf(188L)
            search(" k188 ") shouldBe listOf(188L)
        }

        it("빈 검색어는 거르지 않는다") {
            search("  ") shouldBe listOf(188L, 88L)
        }

        it("주점 이름과 통장에 찍힌 이름, 다시 적은 이름의 일부로도 찾는다") {
            val bank = fixtureRequest(
                13L, FestivalPassRequestStatus.ISSUED, handledAt = at(10, 11), bankDepositorName = "홍길동"
            )
            val reported = fixtureRequest(
                14L, FestivalPassRequestStatus.REFUNDED, handledAt = at(10, 12),
                reportedDepositorName = "김하늘", workspaceName = "Physics Bar"
            )

            fun ids(keyword: String) =
                FestivalPassHistory.build(listOf(bank, reported), emptyList(), null, keyword, 0, 20)
                    .rows.content.map { it.requestId }

            ids("홍길동") shouldBe listOf(13L)
            ids("하늘") shouldBe listOf(14L)
            ids("physics") shouldBe listOf(14L)
        }

        it("상태를 골라도 개수는 모두 준다") {
            val issued = fixtureRequest(11L, FestivalPassRequestStatus.ISSUED, handledAt = at(10, 11))
            val refunded = fixtureRequest(12L, FestivalPassRequestStatus.REFUNDED, handledAt = at(10, 12))

            val history = FestivalPassHistory.build(
                listOf(issued, refunded), emptyList(), FestivalPassHistoryStatus.REFUNDED, null, 0, 20
            )

            history.rows.content.map { it.requestId } shouldBe listOf(12L)
            history.counts shouldBe mapOf(
                FestivalPassHistoryStatus.ISSUED to 1,
                FestivalPassHistoryStatus.ISSUED_FREE to 0,
                FestivalPassHistoryStatus.DEPOSIT_NOT_FOUND to 0,
                FestivalPassHistoryStatus.REFUNDED to 1,
                FestivalPassHistoryStatus.REVOKED to 0,
                FestivalPassHistoryStatus.CANCELLED to 0
            )
        }

        it("둘째 쪽") {
            val requests = (1L..25L).map {
                fixtureRequest(it, FestivalPassRequestStatus.ISSUED, handledAt = at(10, 10, it.toInt()))
            }

            val rows = FestivalPassHistory.build(requests, emptyList(), null, null, 1, 20).rows

            rows.content.map { it.requestId } shouldBe listOf(5L, 4L, 3L, 2L, 1L)
            rows.totalElements shouldBe 25L
        }
    }
})
