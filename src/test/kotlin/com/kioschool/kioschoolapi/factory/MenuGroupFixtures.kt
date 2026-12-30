package com.kioschool.kioschoolapi.factory

import com.kioschool.kioschoolapi.domain.menuname.entity.MenuGroup
import com.kioschool.kioschoolapi.domain.menuname.entity.MenuName
import com.kioschool.kioschoolapi.domain.menuname.enums.MenuGroupCode
import com.kioschool.kioschoolapi.domain.menuname.enums.MenuKind
import com.kioschool.kioschoolapi.domain.menuname.service.MenuNameDictionary

private val SEED_ROW = Regex("""\('([A-Z_]+)', '([^']+)', '([A-Z_]+)', (true|false)""")

/** 배포할 때 테이블에 넣는 묶음. 시험이 따로 적어 둔 목록과 어긋나지 않게 changelog에서 읽는다. */
val seededMenuGroups: List<MenuGroup> =
    MenuGroup::class.java.getResource("/db/changelog/2026/12/30-07-changelog.xml")!!.readText()
        .let(SEED_ROW::findAll)
        .map { it.destructured }
        .map { (code, label, kind, comparable) -> MenuGroup(code, label, MenuKind.valueOf(kind), comparable.toBoolean()) }
        .toList()

fun menuGroup(code: MenuGroupCode): MenuGroup = seededMenuGroups.single { it.code == code.name }

fun menuNameDictionary(vararg menuNames: MenuName, addedGroups: List<MenuGroup> = emptyList()) =
    MenuNameDictionary(menuNames.toList(), seededMenuGroups + addedGroups)
