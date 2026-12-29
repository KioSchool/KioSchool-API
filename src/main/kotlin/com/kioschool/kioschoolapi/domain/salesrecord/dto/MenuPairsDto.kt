package com.kioschool.kioschoolapi.domain.salesrecord.dto

import com.kioschool.kioschoolapi.domain.menuname.enums.MenuKind

data class MenuPairsDto(
    val orderCount: Int,
    val pairs: List<MenuPairDto>
)

data class MenuPairDto(
    val orderCount: Int,
    val products: List<PairedMenuDto>
)

data class PairedMenuDto(
    val productId: Long,
    val name: String,
    val price: Int,
    /** 모르는 이름이면 null. */
    val kind: MenuKind? = null
)
