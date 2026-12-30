package com.kioschool.kioschoolapi.domain.menuname.dto

/** 팔린 메뉴 이름. 다듬어서 같은 이름은 하나로 합치고, 그중 가장 많이 팔린 이름과 가격을 준다. */
data class SoldMenuNameDto(
    val name: String,
    val price: Int,
    val workspaceCount: Int,
    val quantity: Long,
    /** 어느 묶음인지 모르면 null. */
    val menuGroup: MenuGroupDto?,
    /** 슈퍼어드민이 옮긴 이름인지. */
    val decidedByAdmin: Boolean
)
