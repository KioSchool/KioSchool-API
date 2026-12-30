package com.kioschool.kioschoolapi.domain.festivalpass.controller

import com.kioschool.kioschoolapi.domain.festivalpass.dto.FestivalPassSeasonDto
import com.kioschool.kioschoolapi.domain.festivalpass.dto.SaveFestivalPassSeasonRequestBody
import com.kioschool.kioschoolapi.domain.festivalpass.facade.SuperAdminFestivalPassSeasonFacade
import com.kioschool.kioschoolapi.global.security.annotation.AdminUsername
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.web.bind.annotation.*

@Tag(name = "Super Admin Festival Pass Season Controller")
@RestController
@RequestMapping("/super-admin/festival-pass/seasons")
class SuperAdminFestivalPassSeasonController(
    private val superAdminFestivalPassSeasonFacade: SuperAdminFestivalPassSeasonFacade
) {
    @Operation(summary = "시즌 조회", description = "늦게 시작하는 시즌부터 조회합니다.")
    @GetMapping
    fun getSeasons(): List<FestivalPassSeasonDto> {
        return superAdminFestivalPassSeasonFacade.getSeasons()
    }

    @Operation(
        summary = "시즌 등록",
        description = "판매 시작일부터 축제 패스를 살 수 있고, 테이블 31개 이상은 축제 패스가 있어야 합니다."
    )
    @PostMapping
    fun createSeason(
        @AdminUsername username: String,
        @RequestBody @Valid body: SaveFestivalPassSeasonRequestBody
    ): FestivalPassSeasonDto {
        return superAdminFestivalPassSeasonFacade.create(username, body)
    }

    @Operation(
        summary = "시즌 수정",
        description = "바꾼 가격은 새 요청부터 적용됩니다. 산 주점이 있으면 기간을 줄이거나 판매 시작일을 미룰 수 없습니다."
    )
    @PutMapping("/{seasonId}")
    fun updateSeason(
        @AdminUsername username: String,
        @PathVariable seasonId: Long,
        @RequestBody @Valid body: SaveFestivalPassSeasonRequestBody
    ): FestivalPassSeasonDto {
        return superAdminFestivalPassSeasonFacade.update(username, seasonId, body)
    }
}
