package com.kioschool.kioschoolapi.domain.benchmark.service

import com.kioschool.kioschoolapi.domain.benchmark.benchmarkDay
import com.kioschool.kioschoolapi.domain.benchmark.enums.BenchmarkGroupCode
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import java.time.LocalDate

class BenchmarkGroupTest : DescribeSpec({
    val date = LocalDate.of(2026, 10, 1)

    describe("daysByOtherWorkspace") {
        it("우리를 빼고 주점마다 묶는다") {
            val days = listOf(
                benchmarkDay(1, date),
                benchmarkDay(2, date),
                benchmarkDay(3, date),
                benchmarkDay(2, date.plusDays(1))
            )

            BenchmarkGroup(BenchmarkGroupCode.SIMILAR_TABLES, days).daysByOtherWorkspace(1) shouldBe
                listOf(listOf(days[1], days[3]), listOf(days[2]))
        }
    }
})
