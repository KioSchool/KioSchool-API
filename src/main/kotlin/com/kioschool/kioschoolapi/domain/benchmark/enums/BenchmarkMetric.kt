package com.kioschool.kioschoolapi.domain.benchmark.enums

/** 다른 주점과 비교하는 값. ranked가 false면 비슷비슷한 값이라 등수 없이 차이만 준다. */
enum class BenchmarkMetric(val ranked: Boolean) {
    /** 매출 ÷ 쓴 테이블 합계 */
    REVENUE_PER_USED_TABLE(true),

    /** 매출 ÷ 주문 수 */
    AVERAGE_ORDER_AMOUNT(true),

    /** 손님이 머문 시간의 가운데 값(분) */
    STAY_MINUTES(false),

    /** 음식이 나간 시간의 가운데 값(분) */
    SERVING_MINUTES(false),

    /** 주문 수 ÷ 첫날 주문 수 − 1. 같은 몇째 날끼리 비교한다 */
    ORDER_CHANGE_FROM_FIRST_DAY(false)
}
