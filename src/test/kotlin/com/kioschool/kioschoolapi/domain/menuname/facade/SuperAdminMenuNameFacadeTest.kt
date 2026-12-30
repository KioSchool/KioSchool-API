package com.kioschool.kioschoolapi.domain.menuname.facade

import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkMenuSale
import com.kioschool.kioschoolapi.domain.menuname.dto.MenuGroupDto
import com.kioschool.kioschoolapi.domain.menuname.enums.MenuGroupCode
import com.kioschool.kioschoolapi.domain.menuname.service.MenuNameService
import com.kioschool.kioschoolapi.domain.order.repository.OrderProductRepository
import com.kioschool.kioschoolapi.factory.menuGroup
import com.kioschool.kioschoolapi.factory.menuNameDictionary
import com.kioschool.kioschoolapi.factory.seededMenuGroups
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.mockk.*
import java.time.LocalDate
import java.time.LocalDateTime

class SuperAdminMenuNameFacadeTest : DescribeSpec({
    val menuNameService = mockk<MenuNameService>()
    val orderProductRepository = mockk<OrderProductRepository>()
    val sut = SuperAdminMenuNameFacade(menuNameService, orderProductRepository)

    afterEach { clearAllMocks() }

    describe("getMenuNames") {
        it("직전 두 시즌부터 지금까지 팔린 이름을 본다") {
            val now = LocalDateTime.of(2027, 5, 21, 1, 0)
            val date = LocalDate.of(2027, 5, 20)
            every { menuNameService.getFullDictionary() } returns menuNameDictionary()
            every { menuNameService.getGroup(7) } returns menuGroup(MenuGroupCode.RAMYEON)
            every {
                orderProductRepository.findBenchmarkMenuSales(LocalDate.of(2026, 1, 1).atTime(9, 0), now)
            } returns listOf(
                BenchmarkMenuSale(1, date, "라면", 4_000, null, 10), BenchmarkMenuSale(1, date, "별밤", 9_000, null, 5)
            )

            sut.getMenuNames(needsReview = true, null, null, 0, 20, now).content.map { it.name } shouldBe listOf("별밤")
            sut.getMenuNames(needsReview = false, 7, null, 0, 20, now).content.map { it.name } shouldBe listOf("라면")
        }
    }

    describe("묶음") {
        it("목록을 주고, 만들거나 이름을 바꾼 묶음을 돌려준다") {
            val group = menuGroup(MenuGroupCode.RAMYEON)
            every { menuNameService.getGroups() } returns seededMenuGroups
            every { menuNameService.addGroup("오믈렛") } returns group
            every { menuNameService.renameGroup(7, "라면·라볶이") } returns group

            sut.getGroups().size shouldBe seededMenuGroups.size
            sut.addGroup("admin", "오믈렛") shouldBe MenuGroupDto.of(group)
            sut.renameGroup("admin", 7, "라면·라볶이") shouldBe MenuGroupDto.of(group)
        }
    }

    describe("moveNames") {
        it("이름들을 묶음으로 옮긴다") {
            every { menuNameService.moveNames(listOf("별밤"), 7) } just Runs

            sut.moveNames("admin", listOf("별밤"), 7)

            verify { menuNameService.moveNames(listOf("별밤"), 7) }
        }
    }
})
