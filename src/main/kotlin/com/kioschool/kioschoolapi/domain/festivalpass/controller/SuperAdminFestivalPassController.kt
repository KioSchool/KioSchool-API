package com.kioschool.kioschoolapi.domain.festivalpass.controller

import com.kioschool.kioschoolapi.domain.festivalpass.dto.FestivalPassFunnelDto
import com.kioschool.kioschoolapi.domain.festivalpass.dto.FestivalPassHistoryDto
import com.kioschool.kioschoolapi.domain.festivalpass.dto.FestivalPassReasonRequestBody
import com.kioschool.kioschoolapi.domain.festivalpass.dto.FestivalPassSalesDto
import com.kioschool.kioschoolapi.domain.festivalpass.dto.FestivalPassSummaryDto
import com.kioschool.kioschoolapi.domain.festivalpass.dto.IssueFestivalPassRequestBody
import com.kioschool.kioschoolapi.domain.festivalpass.dto.IssueFreeFestivalPassRequestBody
import com.kioschool.kioschoolapi.domain.festivalpass.dto.PendingDepositDto
import com.kioschool.kioschoolapi.domain.festivalpass.enums.FestivalPassHistoryStatus
import com.kioschool.kioschoolapi.domain.festivalpass.enums.FestivalPassRequestStatus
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
    @Operation(summary = "요약 조회", description = "확인할 입금과 오늘 발급, 파는 시즌의 판매 수, 조사 값을 다시 고칠 때인지를 조회합니다.")
    @GetMapping("/summary")
    fun getSummary(): FestivalPassSummaryDto {
        return superAdminFestivalPassFacade.getSummary()
    }

    @Operation(summary = "입금 요청 조회", description = "처음 요청한 순서로 조회합니다.")
    @GetMapping("/requests")
    fun getRequests(
        @RequestParam(defaultValue = "REQUESTED") status: FestivalPassRequestStatus
    ): List<PendingDepositDto> {
        return superAdminFestivalPassFacade.getRequests(status)
    }

    @Operation(summary = "지난 기록 조회", description = "처리한 요청과 무료 발급을 최근에 처리한 순서로 조회합니다.")
    @GetMapping("/history")
    fun getHistory(
        @RequestParam(required = false) status: FestivalPassHistoryStatus?,
        @RequestParam(required = false) keyword: String?,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int
    ): FestivalPassHistoryDto {
        return superAdminFestivalPassFacade.getHistory(status, keyword, page, size)
    }

    @Operation(summary = "판매 현황 조회")
    @GetMapping("/sales")
    fun getSales(@RequestParam season: String): FestivalPassSalesDto {
        return superAdminFestivalPassFacade.getSales(season)
    }

    @Operation(
        summary = "패스 화면을 본 주점 조회",
        description = "그 시즌에 패스 화면을 본 주점과 사기를 누른 주점을 GA에서 읽어 셉니다. 한 시간 동안 저장해 두고, 오늘 것은 몇 시간 늦게 들어옵니다. " +
            "GA에 없어도 입금을 요청한 주점은 둘 다 한 것으로 셉니다. GA를 읽지 못하면 502 ANALYTICS_UNAVAILABLE입니다."
    )
    @GetMapping("/funnel")
    fun getFunnel(@RequestParam season: String): FestivalPassFunnelDto {
        return superAdminFestivalPassFacade.getFunnel(season)
    }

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

    @Operation(
        summary = "요청 닫기",
        description = "입금 없음으로 둔 뒤에도 돈이 들어오지 않은 요청을 닫습니다. 메일은 보내지 않고, 그 계정은 다시 살 수 있습니다."
    )
    @PostMapping("/requests/{requestId}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun cancel(@AdminUsername username: String, @PathVariable requestId: Long) {
        superAdminFestivalPassFacade.cancel(username, requestId)
    }

    @Operation(
        summary = "발급 전 환불",
        description = "아직 발급하지 않은 요청을 환불로 닫습니다. 이미 발급했으면 /passes/{passId}/refund를 씁니다."
    )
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

    @Operation(
        summary = "발급 후 환불",
        description = "돈을 돌려준 뒤에 부릅니다. 패스를 끄고 돌려준 금액, 날짜, 이유를 남긴 다음 메일을 보냅니다. " +
            "무료로 발급한 패스는 400 FESTIVAL_PASS_NOT_PAID입니다."
    )
    @PostMapping("/passes/{passId}/refund")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun refundPass(
        @AdminUsername username: String,
        @PathVariable passId: Long,
        @RequestBody @Valid body: FestivalPassReasonRequestBody
    ) {
        superAdminFestivalPassFacade.refundPass(username, passId, body)
    }
}
