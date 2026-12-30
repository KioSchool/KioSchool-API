package com.kioschool.kioschoolapi.domain.benchmark.controller

import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkAvailabilityDto
import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkMetricsDto
import com.kioschool.kioschoolapi.domain.benchmark.dto.DailySalesDto
import com.kioschool.kioschoolapi.domain.benchmark.dto.MenuPricesDto
import com.kioschool.kioschoolapi.domain.benchmark.dto.PopularMenusDto
import com.kioschool.kioschoolapi.domain.benchmark.enums.BenchmarkMetric
import com.kioschool.kioschoolapi.domain.benchmark.facade.BenchmarkFacade
import com.kioschool.kioschoolapi.global.common.util.BusinessPeriod
import com.kioschool.kioschoolapi.global.security.annotation.AdminUsername
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.format.annotation.DateTimeFormat
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.time.LocalDate

@Tag(name = "Admin Benchmark Controller", description = "다른 주점과 비교")
@RestController
@RequestMapping("/admin/benchmarks")
class AdminBenchmarkController(
    private val benchmarkFacade: BenchmarkFacade
) {
    @Operation(
        summary = "비교할 수 있는 주점 수 조회",
        description = "같은 날 영업한 주점, 테이블 수가 비슷한 주점, 지금까지 모든 주점이 몇 곳인지 반환합니다. 날짜를 비우면 같은 날은 뺍니다. " +
            "테이블 수가 비슷한 주점이 모자라면 그 자리에 SIMILAR_TABLES 대신 RECENT_SEASONS(직전 두 시즌의 모든 주점)를 보냅니다. " +
            "아직 끝나지 않은 날이면 SAME_DAY의 workspaceCount가 null이고 unavailableReason이 DAY_NOT_CLOSED입니다."
    )
    @GetMapping("/availability")
    fun getAvailability(
        @AdminUsername username: String,
        @RequestParam workspaceId: Long,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) date: LocalDate?
    ): BenchmarkAvailabilityDto = benchmarkFacade.getAvailability(username, workspaceId, date)

    @Operation(
        summary = "다른 주점과 비교",
        description = "축제 패스가 필요합니다. 기간의 우리 값을 지표마다 역대 주점과 비교하고, 하루를 물으면 같은 날 영업한 주점과도 비교합니다. " +
            "등수는 REVENUE_PER_USED_TABLE과 AVERAGE_ORDER_AMOUNT만 줍니다. ORDER_CHANGE_FROM_FIRST_DAY는 하루만 물을 수 있습니다. " +
            "10곳이 안 되면 주점 수와 등수만 주고 NOT_ENOUGH_PEERS입니다. " +
            "하루 15건이 안 되는 날은 세지 않고, 셀 날이 없으면 NOT_ENOUGH_RECORDS, 아직 끝나지 않은 날이면 DAY_NOT_CLOSED입니다."
    )
    @GetMapping
    fun compare(
        @AdminUsername username: String,
        @RequestParam workspaceId: Long,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) startDate: LocalDate,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) endDate: LocalDate,
        @RequestParam metrics: List<BenchmarkMetric>
    ): BenchmarkMetricsDto =
        benchmarkFacade.compare(username, workspaceId, BusinessPeriod(startDate, endDate), metrics)

    @Operation(
        summary = "메뉴 가격을 다른 주점과 비교",
        description = "지금 시즌의 축제 패스가 필요합니다. 우리 메뉴마다 직전 두 시즌에 같은 메뉴를 판 주점들의 가격 범위를 반환합니다. " +
            "이름이 달라도 같은 메뉴면 묶습니다. 숨긴 상품과 0원 상품은 뺍니다. " +
            "같은 메뉴를 찾지 못했거나 세트, 음료처럼 견주기 어려운 메뉴면 NO_SAME_MENU, 판 주점이 15곳이 안 되면 NOT_ENOUGH_PEERS입니다. " +
            "menuCount는 우리 메뉴 수와, 다른 주점이 하루에 판 메뉴 수의 가운데 값입니다."
    )
    @GetMapping("/menu-prices")
    fun getMenuPrices(@AdminUsername username: String, @RequestParam workspaceId: Long): MenuPricesDto =
        benchmarkFacade.getMenuPrices(username, workspaceId)

    @Operation(
        summary = "우리에게 없는 인기 메뉴 조회",
        description = "지금 시즌의 축제 패스가 필요합니다. 직전 두 시즌에 15곳 이상이 판 음식 가운데 우리 메뉴판에 없는 것을 많은 주점이 판 순으로 반환합니다. " +
            "workspaceShare는 그 메뉴를 판 주점의 비율, quantityShare는 그 주점들에서 팔린 음식 가운데 그 메뉴의 비율입니다."
    )
    @GetMapping("/popular-menus")
    fun getPopularMenus(@AdminUsername username: String, @RequestParam workspaceId: Long): PopularMenusDto =
        benchmarkFacade.getPopularMenus(username, workspaceId)

    @Operation(
        summary = "테이블 수별 하루 매출 조회",
        description = "지금 시즌의 축제 패스가 필요합니다. 보낸 테이블 수마다 직전 두 시즌에 테이블 수가 비슷했던 주점의 하루 매출과 주문 수를 범위로 반환합니다. " +
            "비우면 우리 테이블 수로 봅니다. 비슷한 주점이 10곳이 안 되면 NOT_ENOUGH_PEERS입니다."
    )
    @GetMapping("/daily-sales")
    fun getDailySales(
        @AdminUsername username: String,
        @RequestParam workspaceId: Long,
        @RequestParam(required = false) tableCounts: List<Int>?
    ): DailySalesDto = benchmarkFacade.getDailySales(username, workspaceId, tableCounts.orEmpty())
}
