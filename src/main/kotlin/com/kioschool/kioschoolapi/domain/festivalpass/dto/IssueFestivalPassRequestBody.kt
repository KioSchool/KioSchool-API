package com.kioschool.kioschoolapi.domain.festivalpass.dto

import com.kioschool.kioschoolapi.global.logging.annotation.LogMasked
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class IssueFestivalPassRequestBody(
    @field:NotBlank
    @field:Size(max = 50)
    @field:LogMasked
    val bankDepositorName: String
)
