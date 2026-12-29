package com.kioschool.kioschoolapi.domain.festivalpass.dto

import com.kioschool.kioschoolapi.global.logging.annotation.LogMasked

data class PaymentInfoDto(
    val amount: Int,
    val depositorName: String,
    val account: PaymentAccountDto
)

data class PaymentAccountDto(
    val bankName: String,
    val bankCode: String,
    @field:LogMasked
    val accountNumber: String,
    val accountHolder: String
)
