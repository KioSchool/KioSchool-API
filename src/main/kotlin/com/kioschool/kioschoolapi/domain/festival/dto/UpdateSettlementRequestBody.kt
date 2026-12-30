package com.kioschool.kioschoolapi.domain.festival.dto

import com.kioschool.kioschoolapi.global.logging.annotation.LogMasked
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.PositiveOrZero
import jakarta.validation.constraints.Size

/** version은 고치기 전에 받은 값. 화면이 쓰는 도중에도 저장하므로 빈 이름과 0원을 막지 않는다. */
data class UpdateSettlementRequestBody(
    @field:Valid
    @field:Size(max = 200)
    val items: List<SettlementItemDto>,
    @field:PositiveOrZero
    @field:Max(1_000_000_000)
    val reserveAmount: Int,
    @field:PositiveOrZero
    @field:Max(10_000)
    val memberCount: Int,
    @LogMasked
    @field:Size(max = 1000)
    val memo: String,
    val version: Int
)
