package com.kioschool.kioschoolapi.domain.menuname.entity

import com.kioschool.kioschoolapi.domain.menuname.enums.MenuGroup
import com.kioschool.kioschoolapi.domain.menuname.enums.MenuNameDecidedBy
import com.kioschool.kioschoolapi.global.common.entity.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Table

/** 규칙으로 알 수 없어서 AI나 사람이 묶음을 정한 메뉴 이름. menuGroup이 null이면 물어봤지만 모르는 이름이다. */
@Entity
@Table(name = "menu_name")
class MenuName(
    @Column(unique = true)
    val normalizedName: String,
    @Enumerated(EnumType.STRING)
    val menuGroup: MenuGroup?,
    @Enumerated(EnumType.STRING)
    val decidedBy: MenuNameDecidedBy
) : BaseEntity()
