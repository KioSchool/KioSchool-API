package com.kioschool.kioschoolapi.domain.benchmark.dto

data class PopularMenusDto(
    val menus: List<PopularMenuDto>
)

data class PopularMenuDto(
    val name: String,
    val workspaceCount: Int,
    val workspaceShare: Double,
    val quantityShare: Double,
    val priceMedian: Int
)
