package com.kioschool.kioschoolapi.global.common.enums

// 손님이 주문할 때 고른 송금수단. 실제로 그 방법으로 송금했는지는 알 수 없다.
enum class PaymentMethod {
    TOSS,
    BANK_TRANSFER,
    KAKAOPAY,

    // 후불 주점이라 송금 화면 없이 주문했다. 계산은 나중에 운영진이 받는다.
    POSTPAID,
}
