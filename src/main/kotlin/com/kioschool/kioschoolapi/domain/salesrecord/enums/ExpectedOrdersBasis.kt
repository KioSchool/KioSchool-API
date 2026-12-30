package com.kioschool.kioschoolapi.domain.salesrecord.enums

/** 예상 주문 수를 무엇으로 정했는지. */
enum class ExpectedOrdersBasis {
    /** 바로 앞 영업일의 주문 */
    LAST_BUSINESS_DAY,

    /** 테이블 수가 비슷한 주점의 주문. 비슷한 주점이 모자라 다른 묶음을 썼어도 이 값이다 */
    SIMILAR_TABLES,

    /** 요청으로 받은 값 */
    REQUESTED
}
