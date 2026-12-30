package com.kioschool.kioschoolapi.domain.festivalpass.dto

/** 받는 계좌는 화면에 있다. */
data class PaymentInfoDto(
    val amount: Int,
    val depositorName: String
)
