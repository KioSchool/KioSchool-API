package com.kioschool.kioschoolapi.domain.menuname.service

import com.kioschool.kioschoolapi.domain.menuname.entity.MenuName
import com.kioschool.kioschoolapi.domain.menuname.enums.MenuGroup
import com.kioschool.kioschoolapi.domain.menuname.enums.MenuNameDecidedBy

/** 메뉴 이름이 어느 묶음인지 찾는다. 사람이 고친 것, 규칙, AI 순으로 믿는다. */
class MenuNameDictionary(menuNames: List<MenuName>) {
    private val decided = menuNames.associateBy { it.normalizedName }

    /** @return 모르는 이름이면 null */
    fun find(name: String): MenuGroup? {
        val normalizedName = MenuNameNormalizer.normalize(name)
        val saved = decided[normalizedName]
        if (saved?.decidedBy == MenuNameDecidedBy.MANUAL) return saved.menuGroup

        return MenuNameRule.find(normalizedName) ?: saved?.menuGroup
    }

    /** 규칙으로도 모르고 아직 AI에 물어보지도 않은 이름인지. */
    fun isUndecided(name: String): Boolean {
        val normalizedName = MenuNameNormalizer.normalize(name)
        return normalizedName.isNotEmpty() && normalizedName !in decided && MenuNameRule.find(normalizedName) == null
    }
}
