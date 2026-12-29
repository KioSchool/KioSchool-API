package com.kioschool.kioschoolapi.domain.festival.controller

import com.kioschool.kioschoolapi.domain.festival.dto.FestivalResultDto
import com.kioschool.kioschoolapi.domain.festival.dto.SettlementDto
import com.kioschool.kioschoolapi.domain.festival.dto.UpdateSettlementRequestBody
import com.kioschool.kioschoolapi.domain.festival.facade.FestivalResultFacade
import com.kioschool.kioschoolapi.global.security.annotation.AdminUsername
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.format.annotation.DateTimeFormat
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.time.LocalDate

@Tag(name = "Admin Festival Result Controller", description = "축제 성과와 결산")
@RestController
@RequestMapping("/admin")
class AdminFestivalResultController(
    private val festivalResultFacade: FestivalResultFacade
) {
    @Operation(
        summary = "축제 성과 조회",
        description = "축제 패스가 필요합니다. startDate는 축제의 첫날입니다. " +
            "extraRevenue.amount는 같은 수의 테이블을 쓴 보통 주점보다 더 판 금액이고, 덜 팔았으면 음수입니다. " +
            "비교할 주점이 10곳이 안 되면 null이고 NOT_ENOUGH_PEERS, 주문이 없으면 NO_ORDERS입니다. " +
            "가격을 올린 적이 없으면 priceIncrease가 null입니다. 그날 시작한 축제가 없으면 404, 첫날 전이면 400입니다."
    )
    @GetMapping("/festival-results")
    fun getResults(
        @AdminUsername username: String,
        @RequestParam workspaceId: Long,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) startDate: LocalDate
    ): FestivalResultDto = festivalResultFacade.getResults(username, workspaceId, startDate)

    @Operation(
        summary = "결산 조회",
        description = "축제 패스가 필요합니다. 저장한 적이 없으면 version이 0인 빈 결산을 반환합니다. " +
            "나눌 돈이나 사람이 없으면 totals의 perMember와 leftover가 null입니다."
    )
    @GetMapping("/settlement")
    fun getSettlement(
        @AdminUsername username: String,
        @RequestParam workspaceId: Long,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) startDate: LocalDate
    ): SettlementDto = festivalResultFacade.getSettlement(username, workspaceId, startDate)

    @Operation(
        summary = "결산 저장",
        description = "축제 패스가 필요합니다. 보낸 내용으로 통째로 바꿉니다. version에는 마지막으로 받은 값을 보냅니다. " +
            "그사이 다른 기기에서 저장했으면 409 SETTLEMENT_CONFLICT입니다."
    )
    @PutMapping("/settlement")
    fun updateSettlement(
        @AdminUsername username: String,
        @RequestParam workspaceId: Long,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) startDate: LocalDate,
        @Valid @RequestBody body: UpdateSettlementRequestBody
    ): SettlementDto = festivalResultFacade.updateSettlement(username, workspaceId, startDate, body)
}
