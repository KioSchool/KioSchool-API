package com.kioschool.kioschoolapi.domain.festivalpass.controller

import com.kioschool.kioschoolapi.domain.festivalpass.dto.CreateFestivalPassRequestBody
import com.kioschool.kioschoolapi.domain.festivalpass.dto.FestivalPassDto
import com.kioschool.kioschoolapi.domain.festivalpass.dto.PaymentInfoDto
import com.kioschool.kioschoolapi.domain.festivalpass.dto.ReportDepositorNameRequestBody
import com.kioschool.kioschoolapi.domain.festivalpass.facade.FestivalPassFacade
import com.kioschool.kioschoolapi.global.security.annotation.AdminUsername
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.web.bind.annotation.*

@Tag(name = "Admin Festival Pass Controller")
@RestController
@RequestMapping("/admin/festival-pass")
class AdminFestivalPassController(
    private val festivalPassFacade: FestivalPassFacade
) {
    @Operation(summary = "축제 패스 입금 정보", description = "입금할 금액과 입금할 때 적을 이름을 조회합니다.")
    @GetMapping("/payment-info")
    fun getPaymentInfo(
        @AdminUsername username: String,
        @RequestParam workspaceId: Long
    ): PaymentInfoDto {
        return festivalPassFacade.getPaymentInfo(username, workspaceId)
    }

    @Operation(summary = "축제 패스 입금 요청", description = "입금했다고 알립니다.")
    @PostMapping("/requests")
    fun submitRequest(
        @AdminUsername username: String,
        @Valid @RequestBody body: CreateFestivalPassRequestBody
    ): FestivalPassDto {
        return festivalPassFacade.submitRequest(username, body)
    }

    @Operation(summary = "축제 패스 입금한 이름 다시 적기", description = "입금한 이름을 다시 적고 확인을 요청합니다.")
    @PatchMapping("/requests/{requestId}")
    fun reportDepositorName(
        @AdminUsername username: String,
        @PathVariable requestId: Long,
        @Valid @RequestBody body: ReportDepositorNameRequestBody
    ): FestivalPassDto {
        return festivalPassFacade.reportDepositorName(username, requestId, body)
    }
}
