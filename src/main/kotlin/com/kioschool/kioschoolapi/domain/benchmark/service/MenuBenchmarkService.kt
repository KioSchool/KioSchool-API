package com.kioschool.kioschoolapi.domain.benchmark.service

import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkMenuSale
import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkTarget
import com.kioschool.kioschoolapi.domain.benchmark.dto.MenuCountDto
import com.kioschool.kioschoolapi.domain.benchmark.dto.MenuPriceDto
import com.kioschool.kioschoolapi.domain.benchmark.dto.MenuPricesDto
import com.kioschool.kioschoolapi.domain.benchmark.dto.PopularMenuDto
import com.kioschool.kioschoolapi.domain.benchmark.dto.PopularMenusDto
import com.kioschool.kioschoolapi.domain.benchmark.repository.MenuPriceBenchmarkRepository
import com.kioschool.kioschoolapi.domain.festival.service.FestivalSeason
import com.kioschool.kioschoolapi.domain.menuname.dto.MenuNameCandidate
import com.kioschool.kioschoolapi.domain.menuname.entity.MenuGroup
import com.kioschool.kioschoolapi.domain.menuname.service.MenuNameDictionary
import com.kioschool.kioschoolapi.domain.order.repository.OrderProductRepository
import com.kioschool.kioschoolapi.domain.product.entity.Product
import com.kioschool.kioschoolapi.domain.product.repository.ProductRepository
import com.kioschool.kioschoolapi.domain.statistics.repository.DailyOrderStatisticRepository
import com.kioschool.kioschoolapi.domain.workspace.entity.Workspace
import com.kioschool.kioschoolapi.global.common.enums.ProductStatus
import com.kioschool.kioschoolapi.global.common.enums.ProductType
import com.kioschool.kioschoolapi.global.common.enums.UnavailableReason
import com.kioschool.kioschoolapi.global.common.util.BusinessDay
import com.kioschool.kioschoolapi.global.common.util.median
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate
import kotlin.math.roundToInt

@Service
class MenuBenchmarkService(
    private val productRepository: ProductRepository,
    private val menuPriceBenchmarkRepository: MenuPriceBenchmarkRepository,
    private val dailyOrderStatisticRepository: DailyOrderStatisticRepository,
    private val orderProductRepository: OrderProductRepository
) {
    /** 손님에게 보이는, 값을 받고 파는 메뉴. */
    fun getMenus(workspaceId: Long): List<Product> =
        productRepository.findAllByWorkspaceIdOrderById(workspaceId)
            .filter { it.status != ProductStatus.HIDDEN && it.price > 0 }

    fun getMenuPrices(
        workspace: Workspace,
        menus: List<Product>,
        dictionary: MenuNameDictionary,
        today: LocalDate
    ): MenuPricesDto {
        val prices = menuPriceBenchmarkRepository.findAll().associateBy { it.menuGroupCode }

        return MenuPricesDto(
            menus = menus.map { menu ->
                val group = groupOf(menu, dictionary)
                val price = prices[group?.code]
                val shown = price?.takeIf { it.hasEnoughWorkspaces }
                MenuPriceDto(
                    productId = menu.id,
                    name = menu.name,
                    kind = group?.kind,
                    price = menu.price,
                    workspaceCount = price?.workspaceCount ?: 0,
                    priceP25 = shown?.priceP25,
                    priceMedian = shown?.priceMedian,
                    priceP75 = shown?.priceP75,
                    unavailableReason = when {
                        price == null -> UnavailableReason.NO_SAME_MENU
                        shown == null -> UnavailableReason.NOT_ENOUGH_PEERS
                        else -> null
                    }
                )
            },
            menuCount = countMenus(workspace, menus.size, today)
        )
    }

    private fun countMenus(workspace: Workspace, ourMenuCount: Int, today: LocalDate): MenuCountDto {
        val target = BenchmarkTarget(workspace.id, workspace.owner.id, workspace.tableCount)
        val menuCounts = BenchmarkGrouping.recentSeasons(findBenchmarkDays(), target, today)
            .daysByOtherWorkspace(workspace.id)
            .mapNotNull { days -> days.mapNotNull { it.soldMenuCount }.maxOrNull()?.toDouble() }
        val hasEnough = menuCounts.size >= BenchmarkGroup.MIN_WORKSPACES

        return MenuCountDto(
            value = ourMenuCount,
            median = if (hasEnough) menuCounts.median().roundToInt() else null,
            workspaceCount = menuCounts.size,
            unavailableReason = if (hasEnough) null else UnavailableReason.NOT_ENOUGH_PEERS
        )
    }

    fun getPopularMenus(menus: List<Product>, dictionary: MenuNameDictionary): PopularMenusDto {
        val ourGroups = menus
            .flatMap { menu -> menu.components.map { dictionary.find(it.name) } + groupOf(menu, dictionary) }
            .mapNotNull { it?.code }
            .toSet()

        return PopularMenusDto(
            menuPriceBenchmarkRepository.findAll()
                .filter { it.hasEnoughWorkspaces && it.menuGroupCode !in ourGroups }
                .sortedByDescending { it.workspaceCount }
                .mapNotNull { price ->
                    dictionary.groupOf(price.menuGroupCode)?.let { group ->
                        PopularMenuDto(
                            group.label, price.workspaceCount, price.workspaceShare, price.quantityShare, price.priceMedian
                        )
                    }
                }
        )
    }

    /** 이번 시즌에 만들거나 고친 상품의 이름. */
    fun findMenuNamesOfSeason(today: LocalDate): List<MenuNameCandidate> =
        productRepository.findMenuNamesUpdatedSince(FestivalSeason.startOf(today).atStartOfDay())

    /** 직전 두 시즌에, 비교에 넣는 날에 팔린 메뉴. */
    fun findRecentMenuSales(today: LocalDate): List<BenchmarkMenuSale> {
        val period = BenchmarkGrouping.recentSeasons(today)
        val days = BenchmarkGrouping.withEnoughTables(findBenchmarkDays().filter { it.date in period })
            .map { it.workspaceId to it.date }
            .toSet()

        return orderProductRepository.findBenchmarkMenuSales(
            BusinessDay.startOf(period.start), BusinessDay.endOf(period.endInclusive)
        ).filter { (it.workspaceId to it.date) in days }
    }

    @Transactional
    fun replaceMenuPrices(sales: List<BenchmarkMenuSale>, dictionary: MenuNameDictionary) {
        val prices = MenuPriceCalculator.calculate(sales, dictionary)
        menuPriceBenchmarkRepository.deleteAllInBatch()
        menuPriceBenchmarkRepository.saveAll(prices)
    }

    private fun groupOf(menu: Product, dictionary: MenuNameDictionary): MenuGroup? =
        if (menu.type == ProductType.SET) dictionary.setMenu else dictionary.find(menu.name)

    private fun findBenchmarkDays() = dailyOrderStatisticRepository.findBenchmarkDays(BenchmarkService.MIN_ORDERS_PER_DAY)
}
