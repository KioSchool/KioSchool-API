package com.kioschool.kioschoolapi.domain.menuname.entity

import com.kioschool.kioschoolapi.domain.menuname.enums.MenuKind
import com.kioschool.kioschoolapi.global.common.entity.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Table

/** 이름이 달라도 같은 메뉴로 보는 묶음. */
@Entity
@Table(name = "menu_group")
class MenuGroup(
    /** 적어 둔 메뉴 이름과 가격이 가리키는 값. label이 바뀌어도 그대로다. */
    @Column(unique = true)
    val code: String,
    /** 화면과 AI에 보내는 이름. */
    @Column(unique = true)
    var label: String,
    @Enumerated(EnumType.STRING)
    val kind: MenuKind,
    /** 다른 주점과 가격을 비교할지. 안에 든 것이 저마다 달라 가격을 견줄 수 없으면 false이고, 종류만 알려 준다. */
    val comparable: Boolean
) : BaseEntity()
