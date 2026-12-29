package com.kioschool.kioschoolapi.domain.festival.service

import com.kioschool.kioschoolapi.domain.festival.dto.FestivalDayDto
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalDto
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalPhase
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalSource
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import java.time.LocalDate
import java.time.LocalDateTime

class FestivalCalculatorTest : DescribeSpec({
    val may20 = LocalDate.of(2027, 5, 20)
    val may21 = may20.plusDays(1)
    val may22 = may20.plusDays(2)
    val may23 = may20.plusDays(3)

    fun orders(date: LocalDate, count: Int, at: LocalDateTime = date.atTime(20, 0)) = List(count) { at }

    // 목록만 보는 테스트는 모든 날짜가 지난 시점에서 계산한다
    fun rangesOf(
        plannedDates: List<LocalDate>,
        orderTimes: List<LocalDateTime>,
        hiddenDates: Set<LocalDate> = emptySet()
    ) = FestivalCalculator.calculate(plannedDates, orderTimes, hiddenDates, LocalDateTime.of(2027, 6, 30, 12, 0))
        .map { Triple(it.startDate, it.endDate, it.source) }

    describe("calculate") {
        it("설계 문서의 예시대로 나온다") {
            FestivalCalculator.calculate(
                listOf(may20, may21, may22),
                orders(may20, 72), emptySet(), may21.atTime(10, 0)
            ) shouldBe listOf(
                FestivalDto(
                    may20, may22, "2027-SPRING", FestivalSource.PLANNED, FestivalPhase.ONGOING,
                    listOf(
                        FestivalDayDto(may20, 72, true),
                        FestivalDayDto(may21, 0, false),
                        FestivalDayDto(may22, 0, false)
                    )
                )
            )
        }

        it("15건부터 축제로 본다") {
            rangesOf(emptyList(), orders(may20, 15) + orders(may22, 14)) shouldBe
                listOf(Triple(may20, may20, FestivalSource.RECORDED))
        }

        it("적은 마지막 날 뒤에 더 영업한 날을 붙인다") {
            rangesOf(listOf(may20, may21, may22), orders(may23, 15)) shouldBe
                listOf(Triple(may20, may23, FestivalSource.PLANNED))
        }

        it("날짜를 나중에 적어도 앞서 판 날부터다") {
            rangesOf(listOf(may21, may22), orders(may20, 30)) shouldBe
                listOf(Triple(may20, may22, FestivalSource.PLANNED))
        }

        it("떨어진 날은 다른 축제다") {
            rangesOf(listOf(may20, may22), emptyList()) shouldBe listOf(
                Triple(may20, may20, FestivalSource.PLANNED),
                Triple(may22, may22, FestivalSource.PLANNED)
            )
        }

        it("주문으로 잡힌 날은 숨기면 빠진다") {
            rangesOf(emptyList(), orders(may20, 30), setOf(may20)) shouldBe emptyList()
        }

        it("적은 날짜는 숨겨도 남는다") {
            rangesOf(listOf(may20), orders(may20, 30), setOf(may20)) shouldBe
                listOf(Triple(may20, may20, FestivalSource.PLANNED))
        }

        it("새벽 1시 19분 주문은 전날이다") {
            rangesOf(emptyList(), orders(may21, 15, may21.atTime(1, 19))) shouldBe
                listOf(Triple(may20, may20, FestivalSource.RECORDED))
        }
    }

    describe("phase") {
        fun phaseAt(plannedDates: List<LocalDate>, orderTimes: List<LocalDateTime>, now: LocalDateTime) =
            FestivalCalculator.calculate(plannedDates, orderTimes, emptySet(), now).single().phase

        it("적은 5/20~5/22는 첫날 09:00부터 진행 중이다") {
            val planned = listOf(may20, may21, may22)

            phaseAt(planned, emptyList(), may20.atTime(8, 59)) shouldBe FestivalPhase.UPCOMING
            phaseAt(planned, emptyList(), may20.atTime(9, 0)) shouldBe FestivalPhase.ONGOING
        }

        it("적은 5/20~5/22는 5/23 09:00에 끝난다") {
            val planned = listOf(may20, may21, may22)

            phaseAt(planned, emptyList(), may23.atTime(8, 59)) shouldBe FestivalPhase.ONGOING
            phaseAt(planned, emptyList(), may23.atTime(9, 0)) shouldBe FestivalPhase.ENDED
        }

        it("주문으로만 잡힌 5/20은 마지막 주문 24시간 뒤에 끝난다") {
            val orderTimes = orders(may20, 14) + may21.atTime(1, 19)

            phaseAt(emptyList(), orderTimes, may22.atTime(1, 18)) shouldBe FestivalPhase.ONGOING
            phaseAt(emptyList(), orderTimes, may22.atTime(1, 19)) shouldBe FestivalPhase.ENDED
        }

        it("적은 축제 뒤에 더 영업한 날은 마지막 주문 뒤 24시간까지 진행 중이다") {
            val planned = listOf(may20, may21, may22)
            val orderTimes = orders(may23, 15)
            val may24 = may23.plusDays(1)

            phaseAt(planned, orderTimes, may24.atTime(19, 59)) shouldBe FestivalPhase.ONGOING
            phaseAt(planned, orderTimes, may24.atTime(20, 0)) shouldBe FestivalPhase.ENDED
        }

        it("적은 마지막 날은 주문이 있어도 9시에 끝난다") {
            val planned = listOf(may20, may21, may22)

            phaseAt(planned, orders(may22, 1), may23.atTime(9, 0)) shouldBe FestivalPhase.ENDED
        }
    }

    describe("FestivalSeason") {
        it("6월까지는 봄, 7월부터는 가을이다") {
            FestivalSeason.codeOf(LocalDate.of(2027, 6, 30)) shouldBe "2027-SPRING"
            FestivalSeason.codeOf(LocalDate.of(2027, 7, 1)) shouldBe "2027-FALL"
        }
    }
})
