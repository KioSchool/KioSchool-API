package com.kioschool.kioschoolapi.domain.menuname.enums

enum class MenuKind {
    FOOD,
    DRINK,

    /** 입장료, 상차림비처럼 자리 값으로 받는 것. */
    ENTRY_FEE,

    /** 앞접시, 직원 호출, 이벤트처럼 먹는 것이 아닌 것. */
    OTHER
}
