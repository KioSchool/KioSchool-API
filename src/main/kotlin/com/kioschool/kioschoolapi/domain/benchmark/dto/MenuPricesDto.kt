package com.kioschool.kioschoolapi.domain.benchmark.dto

import com.kioschool.kioschoolapi.domain.menuname.enums.MenuKind
import com.kioschool.kioschoolapi.global.common.enums.UnavailableReason

data class MenuPricesDto(
    val menus: List<MenuPriceDto>,
    val menuCount: MenuCountDto
)

data class MenuPriceDto(
    val productId: Long,
    val name: String,
    val kind: MenuKind?,
    val price: Int,
    val workspaceCount: Int,
    val priceP25: Int?,
    val priceMedian: Int?,
    val priceP75: Int?,
    val unavailableReason: UnavailableReason?
)

data class MenuCountDto(
    val value: Int,
    val median: Int?,
    val workspaceCount: Int,
    val unavailableReason: UnavailableReason?
)
