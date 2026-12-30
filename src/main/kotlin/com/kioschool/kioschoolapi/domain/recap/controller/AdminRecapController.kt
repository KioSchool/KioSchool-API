package com.kioschool.kioschoolapi.domain.recap.controller

import com.kioschool.kioschoolapi.domain.recap.dto.RecapDto
import com.kioschool.kioschoolapi.domain.recap.dto.SelectPosterRequestBody
import com.kioschool.kioschoolapi.domain.recap.facade.RecapFacade
import com.kioschool.kioschoolapi.global.security.annotation.AdminUsername
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.format.annotation.DateTimeFormat
import org.springframework.web.bind.annotation.*
import java.time.LocalDate

@Tag(name = "Admin Recap Controller", description = "축제 영상과 포스터")
@RestController
@RequestMapping("/admin/recap")
class AdminRecapController(
    private val recapFacade: RecapFacade
) {
    @Operation(
        summary = "RECAP 조회",
        description = "축제 패스가 필요합니다. startDate는 축제의 첫날입니다. 만든 적이 없으면 NOT_CREATED입니다. " +
            "READY가 아니면 상태와 시작일만 반환합니다. CREATING이거나 다시 그리는 포스터가 있으면 5초마다 다시 조회합니다."
    )
    @GetMapping
    fun getRecap(
        @AdminUsername username: String,
        @RequestParam workspaceId: Long,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) startDate: LocalDate
    ): RecapDto = recapFacade.getRecap(username, workspaceId, startDate)

    @Operation(
        summary = "RECAP 만들기",
        description = "축제 패스가 필요합니다. 축제가 끝난 뒤에 패스를 산 주점이 씁니다. 이미 있으면 있는 것을 반환합니다. " +
            "축제가 끝나지 않았으면 400 FESTIVAL_NOT_ENDED입니다."
    )
    @PostMapping
    fun create(
        @AdminUsername username: String,
        @RequestParam workspaceId: Long,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) startDate: LocalDate
    ): RecapDto = recapFacade.create(username, workspaceId, startDate)

    @Operation(
        summary = "포스터 다시 그리기",
        description = "축제 패스가 필요합니다. 지금 고른 그림은 그대로 두고 새 그림을 redrawnUrl에 담습니다. " +
            "한 RECAP에서 합쳐 두 번까지이고 넘으면 409 RECAP_REDRAW_LIMIT_EXCEEDED, 그리는 중에 또 부르면 409 RECAP_POSTER_REDRAWING입니다. " +
            "끝내 그리지 못하면 횟수를 돌려줍니다."
    )
    @PostMapping("/posters/{posterId}/redraw")
    fun redraw(
        @AdminUsername username: String,
        @RequestParam workspaceId: Long,
        @PathVariable posterId: Long
    ): RecapDto = recapFacade.redraw(username, workspaceId, posterId)

    @Operation(summary = "포스터 고르기", description = "축제 패스가 필요합니다. 전 그림(ORIGINAL)과 새 그림(REDRAWN) 중에서 고릅니다.")
    @PutMapping("/posters/{posterId}/selection")
    fun selectPoster(
        @AdminUsername username: String,
        @RequestParam workspaceId: Long,
        @PathVariable posterId: Long,
        @RequestBody body: SelectPosterRequestBody
    ): RecapDto = recapFacade.selectPoster(username, workspaceId, posterId, body.selected)
}
