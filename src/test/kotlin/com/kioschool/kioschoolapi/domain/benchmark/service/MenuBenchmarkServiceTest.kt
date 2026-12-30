package com.kioschool.kioschoolapi.domain.benchmark.service

import com.kioschool.kioschoolapi.domain.benchmark.benchmarkDay
import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkMenuSale
import com.kioschool.kioschoolapi.domain.benchmark.dto.MenuCountDto
import com.kioschool.kioschoolapi.domain.benchmark.dto.MenuPriceDto
import com.kioschool.kioschoolapi.domain.benchmark.dto.PopularMenuDto
import com.kioschool.kioschoolapi.domain.benchmark.entity.MenuPriceBenchmark
import com.kioschool.kioschoolapi.domain.benchmark.repository.MenuPriceBenchmarkRepository
import com.kioschool.kioschoolapi.domain.menuname.dto.MenuNameCandidate
import com.kioschool.kioschoolapi.domain.menuname.enums.MenuGroupCode
import com.kioschool.kioschoolapi.domain.menuname.enums.MenuKind
import com.kioschool.kioschoolapi.domain.order.repository.OrderProductRepository
import com.kioschool.kioschoolapi.domain.product.entity.SetComponent
import com.kioschool.kioschoolapi.domain.product.repository.ProductRepository
import com.kioschool.kioschoolapi.domain.statistics.repository.DailyOrderStatisticRepository
import com.kioschool.kioschoolapi.factory.SampleEntity
import com.kioschool.kioschoolapi.factory.menuNameDictionary
import com.kioschool.kioschoolapi.global.common.enums.ProductStatus
import com.kioschool.kioschoolapi.global.common.enums.UnavailableReason
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.mockk.*
import java.time.LocalDate

class MenuBenchmarkServiceTest : DescribeSpec({
    val productRepository = mockk<ProductRepository>()
    val priceRepository = mockk<MenuPriceBenchmarkRepository>()
    val statisticRepository = mockk<DailyOrderStatisticRepository>()
    val orderProductRepository = mockk<OrderProductRepository>()
    val sut = MenuBenchmarkService(productRepository, priceRepository, statisticRepository, orderProductRepository)

    val workspace = SampleEntity.newWorkspace(1)
    val dictionary = menuNameDictionary()
    val date = LocalDate.of(2026, 5, 20)
    val today = LocalDate.of(2026, 9, 20)

    fun price(code: MenuGroupCode, workspaceCount: Int = 38) =
        MenuPriceBenchmark(code.name, workspaceCount, 14_000, 15_000, 18_000, quantityShare = 0.07, workspaceShare = 0.46)

    fun givenPrices(vararg prices: MenuPriceBenchmark) {
        every { priceRepository.findAll() } returns prices.toList()
    }

    beforeEach {
        givenPrices(price(MenuGroupCode.TOFU_KIMCHI))
        every { statisticRepository.findBenchmarkDays(any()) } returns emptyList()
    }
    afterEach { clearAllMocks() }

    describe("getMenus") {
        it("숨긴 상품과 0원 상품은 뺀다") {
            every { productRepository.findAllByWorkspaceIdOrderById(1L) } returns listOf(
                SampleEntity.newProduct(11, "두부김치", price = 16_000),
                SampleEntity.newProduct(12, "황도", ProductStatus.SOLD_OUT, price = 5_000),
                SampleEntity.newProduct(13, "라면", ProductStatus.HIDDEN, price = 4_000),
                SampleEntity.newProduct(14, "직원 호출", price = 0)
            )

            sut.getMenus(1L).map { it.id } shouldBe listOf(11L, 12L)
        }
    }

    describe("getMenuPrices") {
        fun priceOf(name: String) =
            sut.getMenuPrices(workspace, listOf(SampleEntity.newProduct(11, name, price = 16_000)), dictionary, today).menus.single()

        it("같은 메뉴를 판 주점들의 가격 범위를 준다") {
            priceOf("교수님이 좋아한 두부김치") shouldBe MenuPriceDto(
                11, "교수님이 좋아한 두부김치", MenuKind.FOOD, 16_000, 38, 14_000, 15_000, 18_000, null
            )
        }

        it("15곳이 안 되면 주점 수만 주고 가격은 주지 않는다") {
            givenPrices(price(MenuGroupCode.TOFU_KIMCHI, workspaceCount = 14))

            priceOf("두부김치") shouldBe
                MenuPriceDto(11, "두부김치", MenuKind.FOOD, 16_000, 14, null, null, null, UnavailableReason.NOT_ENOUGH_PEERS)
        }

        it("모르는 이름과 가격을 견줄 수 없는 메뉴는 같은 메뉴가 없다고 한다") {
            priceOf("별밤") shouldBe
                MenuPriceDto(11, "별밤", null, 16_000, 0, null, null, null, UnavailableReason.NO_SAME_MENU)
            priceOf("콜라") shouldBe
                MenuPriceDto(11, "콜라", MenuKind.DRINK, 16_000, 0, null, null, null, UnavailableReason.NO_SAME_MENU)
        }

        it("세트 상품은 이름에 든 음식과 가격을 견주지 않는다") {
            val set = SampleEntity.newSetProduct(20, listOf(null))

            val menu = sut.getMenuPrices(workspace, listOf(set), dictionary, today).menus.single()

            menu.kind shouldBe MenuKind.FOOD
            menu.unavailableReason shouldBe UnavailableReason.NO_SAME_MENU
        }

        it("메뉴 수는 직전 두 시즌에 주점마다 가장 많은 메뉴를 판 날과 견준다. 우리는 뺀다") {
            every { statisticRepository.findBenchmarkDays(any()) } returns
                (101L..110L).flatMap { id ->
                    listOf(
                        benchmarkDay(id, date, soldMenuCount = 3),
                        benchmarkDay(id, date.plusDays(1), soldMenuCount = (id - 100).toInt() + 5)
                    )
                } + benchmarkDay(1, date, soldMenuCount = 90) + benchmarkDay(101, date.minusYears(1), soldMenuCount = 50)

            sut.getMenuPrices(workspace, listOf(SampleEntity.newProduct(11, price = 1_000)), dictionary, today).menuCount shouldBe
                MenuCountDto(value = 1, median = 11, workspaceCount = 10, unavailableReason = null)
        }

        it("메뉴 수를 견줄 주점이 10곳이 안 되면 가운데 값을 주지 않는다") {
            every { statisticRepository.findBenchmarkDays(any()) } returns
                (101L..109L).map { benchmarkDay(it, date, soldMenuCount = 12) } + benchmarkDay(110, date)

            sut.getMenuPrices(workspace, emptyList(), dictionary, today).menuCount shouldBe
                MenuCountDto(value = 0, median = null, workspaceCount = 9, unavailableReason = UnavailableReason.NOT_ENOUGH_PEERS)
        }
    }

    describe("getPopularMenus") {
        it("우리 메뉴판에 없고 15곳 이상이 판 메뉴를 많은 주점이 판 순으로 준다") {
            givenPrices(
                price(MenuGroupCode.TOFU_KIMCHI, 61), price(MenuGroupCode.NACHO, 14),
                price(MenuGroupCode.PUNCH, 15), price(MenuGroupCode.FISH_CAKE_SOUP, 60)
            )

            sut.getPopularMenus(listOf(SampleEntity.newProduct(11, "두부 김치")), dictionary).menus shouldBe listOf(
                PopularMenuDto("어묵탕", 60, 0.46, 0.07, 15_000),
                PopularMenuDto("화채", 15, 0.46, 0.07, 15_000)
            )
        }
    }

    describe("getPopularMenus의 세트") {
        it("세트로만 파는 음식도 우리에게 있는 메뉴로 본다") {
            givenPrices(price(MenuGroupCode.TOFU_KIMCHI, 61), price(MenuGroupCode.PUNCH, 15))
            val set = SampleEntity.newSetProduct(20, emptyList())
            set.components.add(SetComponent(set, "두부김치", 1, 0, null))

            sut.getPopularMenus(listOf(set), dictionary).menus.map { it.name } shouldBe listOf("화채")
        }
    }

    describe("findMenuNamesOfSeason") {
        it("이번 시즌에 만들거나 고친 상품의 이름을 준다") {
            val names = listOf(MenuNameCandidate("별밤", 9_000))
            every { productRepository.findMenuNamesUpdatedSince(LocalDate.of(2027, 1, 1).atStartOfDay()) } returns names

            sut.findMenuNamesOfSeason(LocalDate.of(2027, 5, 21)) shouldBe names
        }
    }

    describe("refresh") {
        val today = LocalDate.of(2027, 5, 21)

        it("직전 두 시즌에 비교에 넣는 날의 판매만 써서 통째로 바꾼다") {
            val saved = slot<List<MenuPriceBenchmark>>()
            every { statisticRepository.findBenchmarkDays(15) } returns listOf(
                benchmarkDay(101, date), benchmarkDay(102, date, usedTableCount = 2),
                benchmarkDay(103, LocalDate.of(2027, 5, 20))
            )
            fun sale(workspaceId: Long, on: LocalDate) = BenchmarkMenuSale(workspaceId, on, "라면", 4_000, null, 10)
            every {
                orderProductRepository.findBenchmarkMenuSales(
                    LocalDate.of(2026, 1, 1).atTime(9, 0), LocalDate.of(2027, 1, 1).atTime(9, 0)
                )
            } returns listOf(sale(101, date), sale(101, date.plusDays(3)), sale(102, date), sale(103, date), sale(104, date))
            every { priceRepository.deleteAllInBatch() } just Runs
            every { priceRepository.saveAll(capture(saved)) } answers { saved.captured }

            sut.replaceMenuPrices(sut.findRecentMenuSales(today), dictionary)

            verifyOrder {
                priceRepository.deleteAllInBatch()
                priceRepository.saveAll(any<List<MenuPriceBenchmark>>())
            }
            saved.captured.single().menuGroupCode shouldBe MenuGroupCode.RAMYEON.name
            saved.captured.single().workspaceCount shouldBe 1
        }
    }
})
