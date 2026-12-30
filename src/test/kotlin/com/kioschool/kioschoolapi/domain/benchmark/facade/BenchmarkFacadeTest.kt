package com.kioschool.kioschoolapi.domain.benchmark.facade

import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkAvailabilityDto
import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkMetricsDto
import com.kioschool.kioschoolapi.domain.benchmark.enums.BenchmarkMetric
import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkMenuSale
import com.kioschool.kioschoolapi.domain.benchmark.dto.DailySalesDto
import com.kioschool.kioschoolapi.domain.benchmark.dto.LastDayGrowthDto
import com.kioschool.kioschoolapi.domain.benchmark.dto.MenuCountDto
import com.kioschool.kioschoolapi.domain.benchmark.dto.MenuPricesDto
import com.kioschool.kioschoolapi.domain.benchmark.dto.PopularMenusDto
import com.kioschool.kioschoolapi.domain.benchmark.service.BenchmarkService
import com.kioschool.kioschoolapi.domain.benchmark.service.MenuBenchmarkService
import com.kioschool.kioschoolapi.domain.festivalpass.facade.FestivalPassGate
import com.kioschool.kioschoolapi.domain.menuname.dto.MenuNameCandidate
import com.kioschool.kioschoolapi.domain.menuname.service.MenuNameDictionary
import com.kioschool.kioschoolapi.domain.menuname.service.MenuNameService
import com.kioschool.kioschoolapi.domain.workspace.service.WorkspaceService
import com.kioschool.kioschoolapi.factory.SampleEntity
import com.kioschool.kioschoolapi.global.common.util.BusinessDay
import com.kioschool.kioschoolapi.global.common.util.BusinessPeriod
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.mockk.*
import java.time.LocalDate

class BenchmarkFacadeTest : DescribeSpec({
    val workspaceService = mockk<WorkspaceService>()
    val festivalPassGate = mockk<FestivalPassGate>()
    val benchmarkService = mockk<BenchmarkService>()
    val menuBenchmarkService = mockk<MenuBenchmarkService>()
    val menuNameService = mockk<MenuNameService>()
    val sut = BenchmarkFacade(
        workspaceService, festivalPassGate, benchmarkService, menuBenchmarkService, menuNameService
    )

    val date = LocalDate.of(2027, 5, 20)

    afterTest { clearAllMocks() }

    describe("getAvailability") {
        it("접근할 수 없는 주점이면 기록을 읽지 않는다") {
            every { workspaceService.checkAccessible("admin", 1L) } throws
                CustomException(ErrorCode.WORKSPACE_INACCESSIBLE)

            shouldThrow<CustomException> { sut.getAvailability("admin", 1L, date) }
                .errorCode shouldBe ErrorCode.WORKSPACE_INACCESSIBLE

            verify(exactly = 0) { benchmarkService.getAvailability(any(), any(), any()) }
        }

        it("접근할 수 있으면 그 주점과 날짜로 읽어 준다") {
            val workspace = SampleEntity.newWorkspace(1)
            val availability = BenchmarkAvailabilityDto(emptyList())
            every { workspaceService.checkAccessible("admin", 1L) } just Runs
            every { workspaceService.getWorkspace(1L) } returns workspace
            every { benchmarkService.getAvailability(workspace, date, any()) } returns availability

            sut.getAvailability("admin", 1L, date) shouldBe availability
        }
    }

    describe("compare") {
        val period = BusinessPeriod(date, date.plusDays(2))
        val metric = BenchmarkMetric.AVERAGE_ORDER_AMOUNT

        it("패스가 없으면 기록을 읽지 않는다") {
            every { festivalPassGate.open("admin", 1L, period) } throws CustomException(ErrorCode.FESTIVAL_PASS_REQUIRED)

            shouldThrow<CustomException> { sut.compare("admin", 1L, period, listOf(metric)) }
                .errorCode shouldBe ErrorCode.FESTIVAL_PASS_REQUIRED

            verify { benchmarkService wasNot Called }
        }

        it("패스가 있으면 비교하고, 같은 지표를 두 번 보내도 한 번만 준다") {
            val workspace = SampleEntity.newWorkspace(1)
            val metrics = BenchmarkMetricsDto(emptyList())
            every { festivalPassGate.open("admin", 1L, period) } returns workspace
            every { benchmarkService.compare(workspace, period, listOf(metric), any()) } returns metrics

            sut.compare("admin", 1L, period, listOf(metric, metric)) shouldBe metrics
        }
    }

    describe("날짜 없이 묻는 비교") {
        // 5월 21일 오전 8시는 아직 20일 영업일이다
        val now = date.plusDays(1).atTime(8, 0)
        val workspace = SampleEntity.newWorkspace(1)
        val dictionary = MenuNameDictionary(emptyList())
        val menus = listOf(SampleEntity.newProduct(11, "두부김치"))

        it("지금 시즌의 패스가 없으면 아무것도 읽지 않는다") {
            every { festivalPassGate.open("admin", 1L, date) } throws CustomException(ErrorCode.FESTIVAL_PASS_REQUIRED)

            listOf(
                { sut.getMenuPrices("admin", 1L, now) },
                { sut.getPopularMenus("admin", 1L, now) },
                { sut.getDailySales("admin", 1L, emptyList(), now) }
            ).forEach { call ->
                shouldThrow<CustomException> { call() }.errorCode shouldBe ErrorCode.FESTIVAL_PASS_REQUIRED
            }

            verify { listOf(benchmarkService, menuBenchmarkService, menuNameService) wasNot Called }
        }

        it("우리 메뉴 이름의 사전을 만들어 가격과 인기 메뉴를 비교한다") {
            val prices = MenuPricesDto(emptyList(), MenuCountDto(1, null, 0, null))
            val popularMenus = PopularMenusDto(emptyList())
            every { festivalPassGate.open("admin", 1L, date) } returns workspace
            every { menuBenchmarkService.getMenus(1L) } returns menus
            every { menuNameService.getDictionary(listOf("두부김치")) } returns dictionary
            every { menuBenchmarkService.getMenuPrices(workspace, menus, dictionary, BusinessDay.of(now)) } returns prices
            every { menuBenchmarkService.getPopularMenus(menus, dictionary) } returns popularMenus

            sut.getMenuPrices("admin", 1L, now) shouldBe prices
            sut.getPopularMenus("admin", 1L, now) shouldBe popularMenus
        }

        it("세트에 든 음식의 이름도 사전에서 찾는다") {
            val set = SampleEntity.newSetProduct(20, listOf(null))
            every { festivalPassGate.open("admin", 1L, date) } returns workspace
            every { menuBenchmarkService.getMenus(1L) } returns listOf(set)
            every { menuNameService.getDictionary(listOf("set20", "component0")) } returns dictionary
            every { menuBenchmarkService.getPopularMenus(listOf(set), dictionary) } returns PopularMenusDto(emptyList())

            sut.getPopularMenus("admin", 1L, now) shouldBe PopularMenusDto(emptyList())
        }

        it("테이블 수별 하루 매출은 오늘을 기준으로 준다") {
            val dailySales = DailySalesDto(emptyList(), 50_000, LastDayGrowthDto(0.41, 0.12, 6, 41))
            every { festivalPassGate.open("admin", 1L, date) } returns workspace
            every { benchmarkService.getDailySales(workspace, listOf(15, 25), date) } returns dailySales

            sut.getDailySales("admin", 1L, listOf(15, 25), now) shouldBe dailySales
        }
    }

    describe("refreshMenuPrices") {
        val sales = listOf(
            BenchmarkMenuSale(1, date, "별밤", 9_000, null, 3),
            BenchmarkMenuSale(2, date, "라면", 4_000, null, 50),
            BenchmarkMenuSale(3, date, "과팅 한 상", 30_000, 2_000, 90)
        )
        val dictionary = MenuNameDictionary(emptyList())

        beforeEach {
            every { menuBenchmarkService.findRecentMenuSales(date) } returns sales
            every { menuBenchmarkService.findMenuNamesOfSeason(date) } returns listOf(MenuNameCandidate("새 메뉴", 5_000))
            every { menuNameService.getFullDictionary() } returns dictionary
        }

        it("처음 보는 이름부터 물어본 뒤에 가격을 다시 계산한다. 이번 시즌 상품과 많이 팔린 이름을 먼저 묻고, 세트는 묻지 않는다") {
            every { menuNameService.decideUnknownNames(any()) } just Runs
            every { menuBenchmarkService.replaceMenuPrices(sales, dictionary) } just Runs

            sut.refreshMenuPrices(date)

            verifyOrder {
                menuNameService.decideUnknownNames(
                    listOf(MenuNameCandidate("새 메뉴", 5_000), MenuNameCandidate("라면", 4_000), MenuNameCandidate("별밤", 9_000))
                )
                menuNameService.getFullDictionary()
                menuBenchmarkService.replaceMenuPrices(sales, dictionary)
            }
        }
    }
})
