package com.kioschool.kioschoolapi.domain.salesrecord.controller

import com.kioschool.kioschoolapi.domain.salesrecord.dto.HalfHourlyMenuSalesDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.MenuSalesDto
import com.kioschool.kioschoolapi.domain.salesrecord.facade.SalesRecordFacade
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
            "이름은 그 기간에 마지막으로 팔린 이름이라 지운 메뉴도 나옵니다."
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
}
