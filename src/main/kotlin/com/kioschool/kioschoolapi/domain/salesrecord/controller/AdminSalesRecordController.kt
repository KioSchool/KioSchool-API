package com.kioschool.kioschoolapi.domain.salesrecord.controller

import com.kioschool.kioschoolapi.domain.salesrecord.dto.HalfHourlyMenuSalesDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.MenuPairsDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.MenuSalesDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.ServingTimesDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.SoldOutSummaryDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.SoldOutsDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.TableUsageDto
import com.kioschool.kioschoolapi.domain.salesrecord.facade.SalesRecordFacade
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

@Tag(name = "Admin Sales Record Controller", description = "우리 주점의 판매 기록")
@RestController
@RequestMapping("/admin")
class AdminSalesRecordController(
    private val salesRecordFacade: SalesRecordFacade
) {
    @Operation(
        summary = "메뉴 판매 조회",
        description = "기간 안에 메뉴마다 몇 개 팔렸는지 많이 팔린 순으로 반환합니다. 날짜는 영업일(09:00 ~ 익일 09:00)이고 14일까지 고를 수 있습니다. " +
            "이름은 그 기간에 마지막으로 팔린 이름이라 지운 메뉴도 나옵니다. kind는 음식, 음료, 자리 값, 기타 가운데 하나이고 모르는 이름이면 null입니다."
    )
    @GetMapping("/menu-sales")
    fun getMenuSales(
        @AdminUsername username: String,
        @RequestParam workspaceId: Long,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) startDate: LocalDate,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) endDate: LocalDate
    ): MenuSalesDto = salesRecordFacade.getMenuSales(username, workspaceId, startDate, endDate)

    @Operation(
        summary = "30분마다 팔린 메뉴 조회",
        description = "축제 패스가 필요합니다. 첫 주문이 든 칸부터 마지막 주문이 든 칸까지 메뉴마다 몇 개 팔렸는지 반환합니다."
    )
    @GetMapping("/menu-sales/half-hourly")
    fun getHalfHourlyMenuSales(
        @AdminUsername username: String,
        @RequestParam workspaceId: Long,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) date: LocalDate
    ): HalfHourlyMenuSalesDto = salesRecordFacade.getHalfHourlyMenuSales(username, workspaceId, date)

    @Operation(
        summary = "품절 요약 조회",
        description = "그날 품절된 메뉴 수와, 못 판 금액이 넘은 단계(1·3·5·10·20·30·50만 원)를 반환합니다. 1만 원이 안 되면 null입니다. " +
            "품절을 누른 메뉴만 세고, 품절인 동안 주문이 한 건도 없었으면 세지 않습니다. " +
            "주문이 없던 날은 NO_ORDERS, 품절 전 주문이 모자라 하나도 계산하지 못했거나 품절 기록을 남기기 전(2026-10-10 전)이면 NOT_ENOUGH_RECORDS입니다."
    )
    @GetMapping("/sold-outs/summary")
    fun getSoldOutSummary(
        @AdminUsername username: String,
        @RequestParam workspaceId: Long,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) date: LocalDate
    ): SoldOutSummaryDto = salesRecordFacade.getSoldOutSummary(username, workspaceId, date)

    @Operation(
        summary = "품절 상세 조회",
        description = "축제 패스가 필요합니다. 기간의 모든 날짜를 반환하고, 날마다 품절된 메뉴와 못 판 개수를 못 판 금액이 큰 순으로 줍니다. " +
            "품절을 누른 뒤 숨긴 메뉴는 다시 팔 때까지 품절로 봅니다. " +
            "품절 전 주문이 10건이 안 되는 메뉴는 개수와 금액이 null이고 unavailableReason이 NOT_ENOUGH_RECORDS입니다."
    )
    @GetMapping("/sold-outs")
    fun getSoldOuts(
        @AdminUsername username: String,
        @RequestParam workspaceId: Long,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) startDate: LocalDate,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) endDate: LocalDate
    ): SoldOutsDto = salesRecordFacade.getSoldOuts(username, workspaceId, startDate, endDate)

    @Operation(
        summary = "테이블 사용 조회",
        description = "그 날짜 시즌의 축제 패스가 필요합니다. 30분마다 쓴 테이블 수와 손님이 몰린 시간, 머문 시간, 테이블이 모두 찬 시간을 반환합니다. " +
            "몰린 시간은 쓴 테이블이 가장 많을 때의 75% 이상인 첫 칸부터 마지막 칸까지입니다. " +
            "머문 시간은 사용 종료를 직접 누른 이용이 10팀 미만이면, 모두 찬 시간은 직접 누른 이용이 80%가 안 되면 SESSION_END_NOT_RECORDED입니다."
    )
    @GetMapping("/table-usage")
    fun getTableUsage(
        @AdminUsername username: String,
        @RequestParam workspaceId: Long,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) date: LocalDate
    ): TableUsageDto = salesRecordFacade.getTableUsage(username, workspaceId, date)

    @Operation(
        summary = "음식이 나간 시간 조회",
        description = "그 날짜 시즌의 축제 패스가 필요합니다. 주문하고 음식이 나갈 때까지 걸린 분을 하루와, 주문이 들어온 시간마다 가운데 값으로 반환합니다. " +
            "1~90분 걸린 주문만 세고, 10건이 안 되면 NOT_ENOUGH_RECORDS입니다."
    )
    @GetMapping("/serving-times")
    fun getServingTimes(
        @AdminUsername username: String,
        @RequestParam workspaceId: Long,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) date: LocalDate
    ): ServingTimesDto = salesRecordFacade.getServingTimes(username, workspaceId, date)

    @Operation(
        summary = "함께 주문한 메뉴 조회",
        description = "그 기간 시즌의 축제 패스가 필요합니다. 한 주문에 함께 담긴 메뉴를 둘씩 세어 3건 이상인 것만 많은 순으로 반환합니다."
    )
    @GetMapping("/menu-pairs")
    fun getMenuPairs(
        @AdminUsername username: String,
        @RequestParam workspaceId: Long,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) startDate: LocalDate,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) endDate: LocalDate
    ): MenuPairsDto = salesRecordFacade.getMenuPairs(username, workspaceId, BusinessPeriod(startDate, endDate))
}
