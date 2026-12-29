package com.kioschool.kioschoolapi.domain.festivalpass.controller

import com.kioschool.kioschoolapi.domain.festivalpass.dto.FestivalPassReasonRequestBody
import com.kioschool.kioschoolapi.domain.festivalpass.dto.IssueFestivalPassRequestBody
import com.kioschool.kioschoolapi.domain.festivalpass.dto.IssueFreeFestivalPassRequestBody
import com.kioschool.kioschoolapi.domain.festivalpass.facade.SuperAdminFestivalPassFacade
import com.kioschool.kioschoolapi.global.security.annotation.AdminUsername
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*

@Tag(name = "Super Admin Festival Pass Controller")
@RestController
@RequestMapping("/super-admin/festival-pass")
class SuperAdminFestivalPassController(
    private val superAdminFestivalPassFacade: SuperAdminFestivalPassFacade
) {
    @Operation(summary = "입금 확인 후 발급", description = "통장에 찍힌 이름을 적고 패스를 발급합니다.")
    @PostMapping("/requests/{requestId}/issue")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun issue(
        @AdminUsername username: String,
        @PathVariable requestId: Long,
        @RequestBody @Valid body: IssueFestivalPassRequestBody
    ) {
        superAdminFestivalPassFacade.issue(username, requestId, body)
    }

    @Operation(summary = "입금 없음")
    @PostMapping("/requests/{requestId}/deposit-not-found")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun markDepositNotFound(@AdminUsername username: String, @PathVariable requestId: Long) {
        superAdminFestivalPassFacade.markDepositNotFound(username, requestId)
    }

    @Operation(summary = "다시 확인", description = "입금 없음으로 둔 요청을 확인 중으로 되돌립니다.")
    @PostMapping("/requests/{requestId}/reopen")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun reopen(@AdminUsername username: String, @PathVariable requestId: Long) {
        superAdminFestivalPassFacade.reopen(username, requestId)
    }

    @Operation(summary = "환불 처리")
    @PostMapping("/requests/{requestId}/refund")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun refund(
        @AdminUsername username: String,
        @PathVariable requestId: Long,
        @RequestBody @Valid body: FestivalPassReasonRequestBody
    ) {
        superAdminFestivalPassFacade.refund(username, requestId, body)
    }

    @Operation(summary = "무료 발급", description = "주점을 만든 계정에게 파는 시즌의 패스를 발급합니다.")
    @PostMapping("/passes")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun issueFree(
        @AdminUsername username: String,
        @RequestBody @Valid body: IssueFreeFestivalPassRequestBody
    ) {
        superAdminFestivalPassFacade.issueFree(username, body)
    }

    @Operation(summary = "발급 취소")
    @PostMapping("/passes/{passId}/revoke")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun revoke(
        @AdminUsername username: String,
        @PathVariable passId: Long,
        @RequestBody @Valid body: FestivalPassReasonRequestBody
    ) {
        superAdminFestivalPassFacade.revoke(username, passId, body)
    }
}
