package com.kioschool.kioschoolapi.domain.benchmark.schedule

import com.kioschool.kioschoolapi.domain.benchmark.facade.BenchmarkFacade
import io.kotest.core.spec.style.DescribeSpec
import io.mockk.*

class MenuPriceSchedulerTest : DescribeSpec({
    val benchmarkFacade = mockk<BenchmarkFacade>()
    val sut = MenuPriceScheduler(benchmarkFacade)

    afterTest { clearAllMocks() }

    it("실패하면 세 번까지 다시 한다") {
        every { benchmarkFacade.refreshMenuPrices(any()) } throws IllegalStateException("DB") andThen Unit

        sut.refresh()

        verify(exactly = 2) { benchmarkFacade.refreshMenuPrices(any()) }
    }

    it("세 번 다 실패해도 예외를 밖으로 던지지 않는다") {
        every { benchmarkFacade.refreshMenuPrices(any()) } throws IllegalStateException("DB")

        sut.refresh()

        verify(exactly = 3) { benchmarkFacade.refreshMenuPrices(any()) }
    }
})
