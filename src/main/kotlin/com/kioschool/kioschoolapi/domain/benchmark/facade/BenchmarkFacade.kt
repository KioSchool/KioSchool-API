package com.kioschool.kioschoolapi.domain.benchmark.facade

import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkAvailabilityDto
import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkMetricsDto
import com.kioschool.kioschoolapi.domain.benchmark.dto.DailySalesDto
import com.kioschool.kioschoolapi.domain.benchmark.dto.MenuPricesDto
import com.kioschool.kioschoolapi.domain.benchmark.dto.PopularMenusDto
import com.kioschool.kioschoolapi.domain.benchmark.enums.BenchmarkMetric
import com.kioschool.kioschoolapi.domain.benchmark.service.BenchmarkService
import com.kioschool.kioschoolapi.domain.benchmark.service.MenuBenchmarkService
import com.kioschool.kioschoolapi.domain.festivalpass.facade.FestivalPassGate
import com.kioschool.kioschoolapi.domain.menuname.dto.MenuNameCandidate
import com.kioschool.kioschoolapi.domain.menuname.service.MenuNameDictionary
import com.kioschool.kioschoolapi.domain.menuname.service.MenuNameService
import com.kioschool.kioschoolapi.domain.product.entity.Product
import com.kioschool.kioschoolapi.domain.workspace.service.WorkspaceService
import com.kioschool.kioschoolapi.global.common.util.BusinessDay
import com.kioschool.kioschoolapi.global.common.util.BusinessPeriod
import org.springframework.stereotype.Component
import java.time.LocalDate
import java.time.LocalDateTime

@Component
class BenchmarkFacade(
    private val workspaceService: WorkspaceService,
    private val festivalPassGate: FestivalPassGate,
    private val benchmarkService: BenchmarkService,
    private val menuBenchmarkService: MenuBenchmarkService,
    private val menuNameService: MenuNameService
) {
    fun getAvailability(username: String, workspaceId: Long, date: LocalDate?): BenchmarkAvailabilityDto {
        workspaceService.checkAccessible(username, workspaceId)
        return benchmarkService.getAvailability(workspaceService.getWorkspace(workspaceId), date, LocalDateTime.now())
    }

    fun compare(
        username: String,
        workspaceId: Long,
        period: BusinessPeriod,
        metrics: List<BenchmarkMetric>
    ): BenchmarkMetricsDto {
        val workspace = festivalPassGate.open(username, workspaceId, period)
        return benchmarkService.compare(workspace, period, metrics.distinct(), LocalDateTime.now())
    }

    fun getMenuPrices(username: String, workspaceId: Long, now: LocalDateTime = LocalDateTime.now()): MenuPricesDto {
        val today = BusinessDay.of(now)
        val workspace = festivalPassGate.open(username, workspaceId, today)
        val menus = menuBenchmarkService.getMenus(workspaceId)
        return menuBenchmarkService.getMenuPrices(workspace, menus, dictionaryOf(menus), today)
    }

    fun getPopularMenus(username: String, workspaceId: Long, now: LocalDateTime = LocalDateTime.now()): PopularMenusDto {
        festivalPassGate.open(username, workspaceId, BusinessDay.of(now))
        val menus = menuBenchmarkService.getMenus(workspaceId)
        return menuBenchmarkService.getPopularMenus(menus, dictionaryOf(menus))
    }

    fun getDailySales(
        username: String,
        workspaceId: Long,
        tableCounts: List<Int>,
        now: LocalDateTime = LocalDateTime.now()
    ): DailySalesDto {
        val today = BusinessDay.of(now)
        return benchmarkService.getDailySales(festivalPassGate.open(username, workspaceId, today), tableCounts, today)
    }

    private fun dictionaryOf(menus: List<Product>): MenuNameDictionary =
        menuNameService.getDictionary(menus.flatMap { menu -> listOf(menu.name) + menu.components.map { it.name } })

    /** 처음 보는 메뉴 이름을 물어본 뒤 같은 메뉴를 판 주점들의 가격을 다시 계산한다. */
    fun refreshMenuPrices(today: LocalDate) {
        val sales = menuBenchmarkService.findRecentMenuSales(today)
        val soldNames = sales.filterNot { it.isSet }
            .groupBy { it.name }
            .entries.sortedByDescending { (_, sameName) -> sameName.sumOf { it.quantity } }
            .map { (name, sameName) -> MenuNameCandidate(name, sameName.first().price) }

        menuNameService.decideUnknownNames(menuBenchmarkService.findMenuNamesOfSeason(today) + soldNames)
        menuBenchmarkService.replaceMenuPrices(sales, menuNameService.getFullDictionary())
    }
}
