package com.kioschool.kioschoolapi.domain.product.dto.common

import com.kioschool.kioschoolapi.domain.product.entity.Product
import com.kioschool.kioschoolapi.domain.product.entity.SetComponent
import com.kioschool.kioschoolapi.global.common.enums.ProductStatus
import com.kioschool.kioschoolapi.global.common.enums.ProductType
import java.time.LocalDateTime

// 손님용 상품 응답. status는 연결 상품까지 본 판매 상태다.
data class ProductDto(
    val id: Long,
    val name: String,
    val description: String,
    val price: Int,
    // 세트의 할인 금액(할인 전 금액 = price + discountPrice). 일반 상품은 null.
    // 배포 전에 캐시된 응답에는 이 필드가 없어서 기본값을 둔다.
    val discountPrice: Int? = null,
    val imageUrl: String?,
    val status: ProductStatus?,
    val productCategory: ProductCategoryDto?,
    val index: Int?,
    val createdAt: LocalDateTime?,
    val updatedAt: LocalDateTime?,
    // 세트 구성품(displayOrder 순). 세트는 구성품이 1개 이상이라 일반 상품만 비어 있다.
    // 배포 전에 캐시된 응답에는 이 필드가 없어서 기본값을 둔다.
    val components: List<ProductComponentDto> = emptyList()
) {
    companion object {
        fun of(product: Product): ProductDto {
            return ProductDto(
                id = product.id,
                name = product.name,
                description = product.description,
                price = product.price,
                discountPrice = product.discountPrice,
                imageUrl = product.imageUrl,
                status = product.effectiveStatus(),
                productCategory = product.productCategory?.let { ProductCategoryDto.of(it) },
                index = product.index,
                createdAt = product.createdAt,
                updatedAt = product.updatedAt,
                // 일반 상품은 구성품 컬렉션을 읽지 않아 조회가 늘지 않게 한다.
                components = if (product.type == ProductType.SET) {
                    product.components.map { ProductComponentDto.of(it) }
                } else {
                    emptyList()
                }
            )
        }
    }
}

// 손님에게 보여 주는 세트 구성품. 연결 상품(품절 조건)은 관리자 응답에만 싣는다.
data class ProductComponentDto(
    val name: String,
    // 세트 1개당 수량
    val quantity: Int,
    val displayOrder: Int
) {
    companion object {
        fun of(component: SetComponent) = ProductComponentDto(
            name = component.name,
            quantity = component.quantity,
            displayOrder = component.displayOrder
        )
    }
}
