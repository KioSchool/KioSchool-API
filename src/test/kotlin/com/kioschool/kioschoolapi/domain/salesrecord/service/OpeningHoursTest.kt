package com.kioschool.kioschoolapi.domain.salesrecord.service

import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import java.time.LocalDate
import java.time.LocalDateTime

class OpeningHoursTest : DescribeSpec({
    val day = LocalDate.of(2027, 5, 20)

    fun hoursOf(vararg orderTimes: LocalDateTime): Pair<LocalDateTime, LocalDateTime> =
        OpeningHours.of(orderTimes.toList()).let { it.openAt(day) to it.closeAt(day) }

    fun at(hour: Int, minute: Int = 0) = day.atTime(9, 0).plusHours(hour - 9L).plusMinutes(minute.toLong())

    // 18:10부터 23:10까지 30분마다 한 건
    val evening = (0..10).map { at(18, 10).plusMinutes(it * 30L) }

    it("첫 주문은 30분 단위로 내리고 마지막 주문은 올린다") {
        hoursOf(at(23, 35), at(18, 46), at(19, 40), at(20, 40), at(21, 40), at(22, 40)) shouldBe (at(18, 30) to at(24))
    }

    it("한 건뿐이면 그 30분이다") {
        hoursOf(at(18, 30)) shouldBe (at(18, 30) to at(19))
    }

    it("자정을 넘긴 주문은 전날 영업에 이어진다") {
        hoursOf(*evening.toTypedArray(), at(24, 5), at(25, 5)) shouldBe (at(18) to at(25, 30))
    }

    it("1시간 넘게 먼저 들어온 한 건은 뺀다") {
        hoursOf(at(14), *evening.toTypedArray()) shouldBe (at(18) to at(23, 30))
    }

    it("1시간 넘게 먼저 들어온 두 건도 뺀다") {
        hoursOf(at(13), at(14), *evening.toTypedArray()) shouldBe (at(18) to at(23, 30))
    }

    it("먼저 들어온 주문이 세 건이면 영업한 것으로 본다") {
        hoursOf(at(13), at(13, 10), at(14), *evening.toTypedArray()) shouldBe (at(13) to at(23, 30))
    }

    it("떨어진 간격이 1시간이면 빼지 않는다") {
        hoursOf(at(17, 10), *evening.toTypedArray()) shouldBe (at(17) to at(23, 30))
    }

    it("1시간 넘게 늦게 들어온 한 건은 뺀다") {
        hoursOf(*evening.toTypedArray(), at(26)) shouldBe (at(18) to at(23, 30))
    }

    it("주문이 몇 건뿐이면 떨어져 있어도 절반 넘게 남긴다") {
        hoursOf(at(14), at(18), at(22)) shouldBe (at(18) to at(22, 30))
    }
})
