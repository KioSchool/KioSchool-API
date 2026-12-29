package com.kioschool.kioschoolapi.domain.recap.controller

import com.kioschool.kioschoolapi.domain.recap.dto.*
import com.kioschool.kioschoolapi.domain.recap.facade.RecapWorkerFacade
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.beans.factory.annotation.Value
import org.springframework.web.bind.annotation.*
import java.security.MessageDigest

@Tag(name = "Recap Worker Controller", description = "RECAP을 만드는 프로그램이 부르는 주소. X-Recap-Worker-Token이 필요합니다")
@RestController
@RequestMapping("/recap-worker")
class RecapWorkerController(
    private val recapWorkerFacade: RecapWorkerFacade,
    @Value("\${recap.worker-token}")
    private val workerToken: String
) {
    /** 이 컨트롤러의 모든 주소보다 먼저 돈다. 열쇠를 정하지 않은 서버에서는 아무도 들어올 수 없다. */
    @ModelAttribute
    fun authenticate(@RequestHeader("X-Recap-Worker-Token", required = false) token: String?) {
        val matches = workerToken.isNotBlank() && token != null &&
            MessageDigest.isEqual(token.toByteArray(), workerToken.toByteArray())
        if (!matches) throw CustomException(ErrorCode.NO_PERMISSION)
    }

    @Operation(
        summary = "일감 받기",
        description = "할 일이 남은 RECAP을 줍니다. 10분 동안 소식이 없으면 다시 내주므로, 만들고 있는 것의 번호를 workingIds에 담아 30초마다 부릅니다."
    )
    @PostMapping("/claim")
    fun claim(@RequestBody body: ClaimRecapsRequestBody): List<RecapJobDto> = recapWorkerFacade.claim(body.workingIds)

    @Operation(summary = "그 축제의 주문", description = "취소한 주문은 빼고 시각 순으로 줍니다. 손님과 입금자 이름은 없습니다.")
    @GetMapping("/recaps/{recapId}/orders")
    fun getOrders(@PathVariable recapId: Long): List<RecapOrderDto> = recapWorkerFacade.getOrders(recapId)

    @Operation(
        summary = "진행 적기",
        description = "단계가 끝날 때마다 지금 상태를 전부 보냅니다. status가 READY면 RECAP이 열립니다. " +
            "이미 받은 포스터 주소는 다시 보내도 바뀌지 않습니다."
    )
    @PutMapping("/recaps/{recapId}/progress")
    fun report(@PathVariable recapId: Long, @Valid @RequestBody body: RecapReportRequestBody) =
        recapWorkerFacade.report(recapId, body)

    @Operation(summary = "파일 올릴 주소 받기", description = "uploadUrl에 받은 contentType으로 PUT 합니다. 30분 동안 쓸 수 있습니다.")
    @PostMapping("/files")
    fun createFile(@RequestBody body: CreateRecapFileRequestBody): RecapFileDto = recapWorkerFacade.createFile(body.type)

    @Operation(summary = "메뉴에 대한 AI의 답 찾기", description = "이름과 설명이 모두 같은 메뉴의 답만 줍니다.")
    @PostMapping("/menu-labels/search")
    fun findMenuLabels(@Valid @RequestBody body: FindMenuLabelsRequestBody): List<MenuLabelDto> =
        recapWorkerFacade.findMenuLabels(body.menus)

    @Operation(summary = "메뉴에 대한 AI의 답 저장", description = "label은 객체이고, 이미 있으면 새 속성을 더합니다.")
    @PutMapping("/menu-labels")
    fun saveMenuLabels(@Valid @RequestBody body: SaveMenuLabelsRequestBody) = recapWorkerFacade.saveMenuLabels(body.labels)

    @Operation(summary = "그릴 장수 적기", description = "그리기 전에 부릅니다. 하루 300장을 넘으면 429 RECAP_DRAWING_LIMIT_EXCEEDED입니다.")
    @PostMapping("/drawings")
    fun addDrawings(@Valid @RequestBody body: AddDrawingsRequestBody): DrawingCountDto =
        recapWorkerFacade.addDrawings(body.count)

    @Operation(summary = "디스코드로 알리기")
    @PostMapping("/alerts")
    fun alert(@Valid @RequestBody body: RecapAlertRequestBody) = recapWorkerFacade.alert(body.message)
}
