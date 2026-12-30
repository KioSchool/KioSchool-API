package com.kioschool.kioschoolapi.domain.salesrecord.dto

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
    val days: List<MenuSaleDayDto>
)

data class MenuSaleDayDto(
    val date: LocalDate,
    val quantity: Int,
    val revenue: Long
)
