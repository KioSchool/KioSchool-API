package com.kioschool.kioschoolapi.domain.salesrecord.controller

import com.kioschool.kioschoolapi.domain.salesrecord.dto.PrepQuantitiesDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.PrepQuantityRequest
import com.kioschool.kioschoolapi.domain.salesrecord.facade.PrepQuantityFacade
import com.kioschool.kioschoolapi.global.security.annotation.AdminUsername
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.format.annotation.DateTimeFormat
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.time.LocalDate
import java.time.LocalDateTime

@Tag(name = "Admin Prep Quantity Controller", description = "오늘 준비할 메뉴 개수")
@RestController
@RequestMapping("/admin/prep-quantities")
class AdminPrepQuantityController(
    private val prepQuantityFacade: PrepQuantityFacade
) {
    @Operation(
        summary = "준비할 개수 조회",
        description = "축제 패스가 필요합니다. 바로 앞 영업일(일주일 안)에 판 개수와 품절로 못 판 개수를 예상 주문 수에 맞춰 메뉴마다 반환합니다. " +
            "openAt과 closeAt을 비우면 바로 앞 영업일의 시간으로, expectedOrders를 비우면 어림한 주문 수로 계산합니다. " +
            "시각은 시간대 없이 한국 시각으로 보냅니다(2027-05-21T18:30:00). " +
            "바로 앞 영업일이 없으면 base가 null, menus가 빈 목록이고 unavailableReason이 NO_ORDERS입니다. " +
            "base.closed가 false면 아직 안 끝난 영업일이라 지금까지 들어온 주문으로 계산한 값입니다."
    )
    @GetMapping
    fun getPrepQuantities(
        @AdminUsername username: String,
        @RequestParam workspaceId: Long,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) date: LocalDate,
        @RequestParam(required = false) @DateTimeFormat(pattern = DATE_TIME_PATTERN) openAt: LocalDateTime?,
        @RequestParam(required = false) @DateTimeFormat(pattern = DATE_TIME_PATTERN) closeAt: LocalDateTime?,
        @RequestParam(required = false) expectedOrders: Int?
    ): PrepQuantitiesDto = prepQuantityFacade.getPrepQuantities(
        username, workspaceId, PrepQuantityRequest(date, openAt, closeAt, expectedOrders)
    )

    companion object {
        // ISO.DATE_TIME은 Z가 붙은 시각을 시간대만 버리고 읽어 9시간이 어긋난다
        private const val DATE_TIME_PATTERN = "yyyy-MM-dd'T'HH:mm[:ss]"
    }
}
