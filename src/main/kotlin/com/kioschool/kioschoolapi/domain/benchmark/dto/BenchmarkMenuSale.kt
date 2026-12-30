package com.kioschool.kioschoolapi.domain.benchmark.dto

import java.time.LocalDate

/** 한 주점이 한 영업일에 같은 이름과 가격으로 판 개수. discountPrice는 세트 상품만 있다. */
data class BenchmarkMenuSale(
    val workspaceId: Long,
    val date: LocalDate,
    val name: String,
    val price: Int,
    val discountPrice: Int?,
    val quantity: Long
) {
    val isSet: Boolean get() = discountPrice != null
}
