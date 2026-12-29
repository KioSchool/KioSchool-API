package com.kioschool.kioschoolapi.domain.menuname.enums

/** 규칙(MenuNameRule)으로 아는 이름은 적어 두지 않으므로 여기에 없다. */
enum class MenuNameDecidedBy {
    AI,

    /** 사람이 SQL로 고친 것. 규칙과 AI보다 앞선다. */
    MANUAL
}
