package com.kioschool.kioschoolapi.domain.menuname.service

import com.kioschool.kioschoolapi.domain.menuname.entity.MenuGroup
import com.kioschool.kioschoolapi.domain.menuname.entity.MenuName
import com.kioschool.kioschoolapi.domain.menuname.enums.MenuGroupCode
import com.kioschool.kioschoolapi.domain.menuname.enums.MenuNameDecidedBy

/** 메뉴 이름이 어느 묶음인지 찾는다. 슈퍼어드민이 옮긴 것, 규칙, AI 순으로 믿는다. */
class MenuNameDictionary(menuNames: List<MenuName>, groups: List<MenuGroup>) {
    private val decided = menuNames.associateBy { it.normalizedName }
    private val groupByCode = groups.associateBy { it.code }

    val setMenu: MenuGroup? get() = groupOf(MenuGroupCode.SET_MENU.name)

    /** @return 모르는 이름이면 null */
    fun find(name: String): MenuGroup? {
        val normalizedName = MenuNameNormalizer.normalize(name)
        val saved = decided[normalizedName]
        val byRule = if (isMovedByAdmin(name)) null else MenuNameRule.find(normalizedName)

        return (byRule?.name ?: saved?.menuGroupCode)?.let(::groupOf)
    }

    fun groupOf(code: String): MenuGroup? = groupByCode[code]

    fun isMovedByAdmin(name: String): Boolean =
        decided[MenuNameNormalizer.normalize(name)]?.decidedBy == MenuNameDecidedBy.MANUAL

    /** 규칙으로도 모르고 아직 AI에 물어보지도 않은 이름인지. */
    fun isUndecided(name: String): Boolean {
        val normalizedName = MenuNameNormalizer.normalize(name)
        return normalizedName.isNotEmpty() && normalizedName !in decided && MenuNameRule.find(normalizedName) == null
    }

    /** 어느 묶음인지 모르거나 맞는 묶음이 없어 사람이 봐야 하는 이름인지. */
    fun needsReview(name: String): Boolean {
        if (MenuNameNormalizer.normalize(name).isEmpty() || isMovedByAdmin(name)) return false

        val group = find(name)
        return group == null || group.code == MenuGroupCode.OTHER_FOOD.name
    }
}
