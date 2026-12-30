package com.kioschool.kioschoolapi.domain.menuname.dto

import com.kioschool.kioschoolapi.domain.menuname.entity.MenuGroup
import com.kioschool.kioschoolapi.domain.menuname.enums.MenuKind

data class MenuGroupDto(
    val id: Long,
    val label: String,
    val kind: MenuKind,
    val comparable: Boolean
) {
    companion object {
        fun of(group: MenuGroup) = MenuGroupDto(group.id, group.label, group.kind, group.comparable)
    }
}
