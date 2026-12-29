package com.kioschool.kioschoolapi.global.common.enums

/** 값을 줄 수 없거나 그대로 보여 주기 어려운 까닭. */
enum class UnavailableReason {
    /** 비교할 주점이 10곳이 안 된다. */
    NOT_ENOUGH_PEERS,

    /** 아직 끝나지 않았거나 통계를 만들기 전인 날이다. */
    DAY_NOT_CLOSED
}
