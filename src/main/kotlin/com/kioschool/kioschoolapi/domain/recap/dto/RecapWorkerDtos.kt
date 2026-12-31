package com.kioschool.kioschoolapi.domain.recap.dto

import com.fasterxml.jackson.databind.JsonNode
import com.kioschool.kioschoolapi.domain.recap.enums.PosterStatus
import com.kioschool.kioschoolapi.domain.recap.enums.RecapFileType
import com.kioschool.kioschoolapi.domain.recap.enums.RecapStatus
import com.kioschool.kioschoolapi.global.logging.annotation.LogMasked
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.time.LocalDateTime

/** RECAP을 만드는 프로그램과 주고받는 값. */
data class ClaimRecapsRequestBody(
    /** 지금 만들고 있는 것의 번호. 적어 보내면 다른 곳에 내주지 않는다. */
    val workingIds: List<Long> = emptyList()
)

data class RecapJobDto(
    val id: Long,
    val name: String,
    /** 축제가 끝난 뒤에 산 주점이라 포스터를 바로 그린다. */
    val immediate: Boolean,
    /** 안 된 단계부터 다시 돌린다. */
    val retry: Boolean,
    /** 전에 적어 보낸 기록. 처음이면 null. */
    @LogMasked
    val progress: JsonNode?,
    val redraws: List<RedrawRequestDto>
)

data class RedrawRequestDto(val kind: String, val number: Int)

data class RecapOrderDto(
    val orderedAt: LocalDateTime,
    val teamId: Long?,
    val stayMinutes: Long?,
    val tableNumber: Int,
    val menus: List<RecapOrderMenuDto>
)

data class RecapOrderMenuDto(
    val name: String,
    val quantity: Int,
    val price: Int,
    /** 지운 상품이면 null. */
    val description: String?
)

/** 어디까지 했는지. 매번 전부 보낸다. */
data class RecapReportRequestBody(
    /** 프로그램만 읽는 기록. 다시 꺼낼 때 그대로 돌려준다. */
    @LogMasked
    val progress: JsonNode,
    /** 더 할 일이 없어 손을 뗀다. */
    val finished: Boolean,
    val status: RecapStatus,
    @field:Size(max = 100)
    val displayName: String? = null,
    val facts: RecapFacts? = null,
    val video: RecapVideo? = null,
    /** 없어도 RECAP은 연다. */
    val nicknameCardUrl: String? = null,
    @field:Valid
    val posters: List<PosterReport> = emptyList(),
    val failureReason: String? = null
)

data class PosterReport(
    @field:NotBlank
    @field:Size(max = 30)
    val kind: String,
    val status: PosterStatus,
    val url: String? = null,
    val redraw: RedrawReport? = null
)

/** number는 일감에서 받은 번호 그대로. */
data class RedrawReport(val number: Int, val status: PosterStatus, val url: String? = null)

data class RecapMenuKey(
    @field:Size(max = 255)
    val name: String,
    @field:Size(max = 255)
    val description: String
)

/** AI가 그 메뉴를 보고 한 답. 모양은 프로그램이 정한다. */
data class MenuLabelDto(
    @field:Size(max = 255)
    val name: String,
    @field:Size(max = 255)
    val description: String,
    val label: JsonNode
)

data class FindMenuLabelsRequestBody(@field:Valid val menus: List<RecapMenuKey>)

data class SaveMenuLabelsRequestBody(@field:Valid val labels: List<MenuLabelDto>)

data class AddDrawingsRequestBody(@field:Min(1) @field:Max(100) val count: Int)

data class DrawingCountDto(val drawnToday: Long)

data class CreateRecapFileRequestBody(val type: RecapFileType)

/** uploadUrl에 contentType을 붙여 PUT으로 올린다. 30분 동안 쓸 수 있다. */
data class RecapFileDto(
    // 이 주소만 있으면 누구나 그 자리에 올릴 수 있다
    @LogMasked
    val uploadUrl: String,
    val contentType: String,
    val url: String
)

data class RecapAlertRequestBody(@field:NotBlank @field:Size(max = 1000) val message: String)
