package com.kioschool.kioschoolapi.domain.festivalpass.dto

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Positive
import jakarta.validation.constraints.Size
import java.time.LocalDate

/** regularPrice는 정가. 할인하지 않으면 price와 같다. */
data class SaveFestivalPassSeasonRequestBody(
    @field:NotBlank
    @field:Size(max = 20)
    val code: String,
    val startsOn: LocalDate,
    val endsOn: LocalDate,
    val onSaleFrom: LocalDate,
    @field:Positive
    val price: Int,
    @field:Positive
    val regularPrice: Int,
    @field:NotBlank
    @field:Size(max = 30)
    val refundPolicyVersion: String
)
