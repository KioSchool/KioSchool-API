package com.kioschool.kioschoolapi.domain.festival.service

import com.kioschool.kioschoolapi.domain.festival.dto.FestivalDayDto
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalDto
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalPhase
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalSource
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import java.time.LocalDate

class FestivalPositionTest : DescribeSpec({
    fun day(dayOfMonth: Int) = LocalDate.of(2027, 5, dayOfMonth)

    fun festival(from: Int, to: Int, phase: FestivalPhase) = FestivalDto(
        startDate = day(from),
        endDate = day(to),
        season = "2027-SPRING",
        source = FestivalSource.PLANNED,
        phase = phase,
        days = (from..to).map { FestivalDayDto(day(it), 0, false) }
    )

    describe("of") {
        it("축제 첫날은 1이다") {
            FestivalPosition.of(listOf(festival(20, 22, FestivalPhase.ONGOING)), day(20)) shouldBe
                FestivalPosition(FestivalPhase.ONGOING, 1, null)
        }

        it("하루 전은 1일 남음이다") {
            FestivalPosition.of(listOf(festival(20, 22, FestivalPhase.UPCOMING)), day(19)) shouldBe
                FestivalPosition(FestivalPhase.UPCOMING, null, 1)
        }

        it("마지막 날 뒤에도 진행 중이면 축제 날 수를 넘지 않는다") {
            FestivalPosition.of(listOf(festival(20, 22, FestivalPhase.ONGOING)), day(23)) shouldBe
                FestivalPosition(FestivalPhase.ONGOING, 3, null)
        }

        it("끝난 축제보다 가까운 다음 축제를 고른다") {
            val festivals = listOf(
                festival(1, 2, FestivalPhase.ENDED),
                festival(20, 22, FestivalPhase.UPCOMING)
            )

            FestivalPosition.of(festivals, day(18)) shouldBe
                FestivalPosition(FestivalPhase.UPCOMING, null, 2)
        }

        it("가까운 쪽이 끝난 축제면 끝남이다") {
            val festivals = listOf(
                festival(1, 2, FestivalPhase.ENDED),
                festival(20, 22, FestivalPhase.UPCOMING)
            )

            FestivalPosition.of(festivals, day(4)) shouldBe FestivalPosition(FestivalPhase.ENDED, null, null)
        }

        it("거리가 같으면 앞으로 올 축제를 고른다") {
            val festivals = listOf(
                festival(1, 2, FestivalPhase.ENDED),
                festival(20, 22, FestivalPhase.UPCOMING)
            )

            FestivalPosition.of(festivals, day(11)) shouldBe
                FestivalPosition(FestivalPhase.UPCOMING, null, 9)
        }

        it("축제가 없으면 null이다") {
            FestivalPosition.of(emptyList(), day(11)) shouldBe null
        }
    }
})
