package com.kioschool.kioschoolapi.domain.festival.controller

import com.kioschool.kioschoolapi.domain.festival.dto.FestivalsDto
import com.kioschool.kioschoolapi.domain.festival.dto.OperatingDaysDto
import com.kioschool.kioschoolapi.domain.festival.dto.UpdateOperatingDaysRequestBody
import com.kioschool.kioschoolapi.domain.festival.facade.FestivalFacade
import com.kioschool.kioschoolapi.global.security.annotation.AdminUsername
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@Tag(name = "Admin Festival Controller", description = "축제 날짜와 목록")
@RestController
@RequestMapping("/admin")
class AdminFestivalController(
    private val festivalFacade: FestivalFacade
) {
    @Operation(summary = "축제 목록 조회", description = "적은 날짜와 주문 기록으로 계산한 축제를 시작일순으로 반환합니다.")
    @GetMapping("/festivals")
    fun getFestivals(
        @AdminUsername username: String,
        @RequestParam workspaceId: Long
    ): FestivalsDto = festivalFacade.getFestivals(username, workspaceId)

    @Operation(summary = "축제 날짜 조회", description = "운영자가 적은 날짜와 주문이 있던 날을 날짜순으로 반환합니다.")
    @GetMapping("/workspace/{workspaceId}/operating-days")
    fun getOperatingDays(
        @AdminUsername username: String,
        @PathVariable workspaceId: Long
    ): OperatingDaysDto = festivalFacade.getOperatingDays(username, workspaceId)

    @Operation(summary = "축제 날짜 저장", description = "시작하지 않은 날짜를 보낸 목록으로 바꿉니다.")
    @PutMapping("/workspace/{workspaceId}/operating-days")
    fun updateOperatingDays(
        @AdminUsername username: String,
        @PathVariable workspaceId: Long,
        @RequestBody body: UpdateOperatingDaysRequestBody
    ): OperatingDaysDto = festivalFacade.updateOperatingDays(username, workspaceId, body.dates)
}
