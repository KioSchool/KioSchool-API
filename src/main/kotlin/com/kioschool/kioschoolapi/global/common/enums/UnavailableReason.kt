package com.kioschool.kioschoolapi.global.common.enums

/** 값을 줄 수 없거나 그대로 보여 주기 어려운 까닭. */
enum class UnavailableReason {
    /** 그날 주문이 없다. */
    NO_ORDERS,

    /** 우리 기록이 모자라 계산하지 못했다. */
    NOT_ENOUGH_RECORDS,

    /** 비교할 주점이 모자란다. 10곳, 메뉴 가격은 15곳부터 비교한다. */
    NOT_ENOUGH_PEERS,

    /** 비교할 같은 메뉴를 찾지 못했다. */
    NO_SAME_MENU,

    /** 사용 종료를 잘 안 눌러서 시간을 알 수 없다. */
    SESSION_END_NOT_RECORDED,

    /** 아직 끝나지 않았거나 통계를 만들기 전인 날이다. */
    DAY_NOT_CLOSED
}
