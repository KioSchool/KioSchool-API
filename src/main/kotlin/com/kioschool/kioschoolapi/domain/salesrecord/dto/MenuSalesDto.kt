package com.kioschool.kioschoolapi.domain.salesrecord.dto

import com.kioschool.kioschoolapi.domain.menuname.enums.MenuKind
import java.time.LocalDate

data class MenuSalesDto(
    val orderCount: Int,
    val menus: List<MenuSaleDto>
)

data class MenuSaleDto(
    val productId: Long,
    val name: String,
    val minPrice: Int,
    val maxPrice: Int,
    val quantity: Int,
    val revenue: Long,
    val days: List<MenuSaleDayDto>,
    /** 모르는 이름이면 null. */
    val kind: MenuKind? = null
)

data class MenuSaleDayDto(
    val date: LocalDate,
    val quantity: Int,
    val revenue: Long
)
