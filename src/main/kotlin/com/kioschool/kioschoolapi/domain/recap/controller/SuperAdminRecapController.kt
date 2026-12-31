package com.kioschool.kioschoolapi.domain.recap.controller

import com.kioschool.kioschoolapi.domain.recap.dto.SuperAdminRecapDto
import com.kioschool.kioschoolapi.domain.recap.facade.SuperAdminRecapFacade
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.format.annotation.DateTimeFormat
import org.springframework.web.bind.annotation.*
import java.time.LocalDate

@Tag(name = "Super Admin Recap Controller")
@RestController
@RequestMapping("/super-admin/recaps")
class SuperAdminRecapController(
    private val superAdminRecapFacade: SuperAdminRecapFacade
) {
    @Operation(summary = "RECAP 목록 조회", description = "그 시즌의 RECAP이 어디까지 만들어졌는지 최근 축제부터 조회합니다.")
    @GetMapping
    fun getRecaps(@RequestParam season: String): List<SuperAdminRecapDto> = superAdminRecapFacade.getRecaps(season)

    @Operation(summary = "RECAP 만들기", description = "패스가 없는 주점도 만듭니다. 이미 있으면 있는 것을 반환합니다.")
    @PostMapping
    fun create(
        @RequestParam workspaceId: Long,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) startDate: LocalDate
    ): SuperAdminRecapDto = superAdminRecapFacade.create(workspaceId, startDate)

    @Operation(
        summary = "안 된 단계부터 다시 만들기",
        description = "실패했거나, 뺀 포스터가 있거나, 열렸는데 별명 카드가 없는 RECAP에 씁니다. 만드는 중이거나 안 된 것이 없으면 409 RECAP_NOT_RETRYABLE입니다."
    )
    @PostMapping("/{recapId}/retry")
    fun retry(@PathVariable recapId: Long): SuperAdminRecapDto = superAdminRecapFacade.retry(recapId)
}
