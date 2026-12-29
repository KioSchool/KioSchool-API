package com.kioschool.kioschoolapi.domain.benchmark.entity

import com.kioschool.kioschoolapi.domain.menuname.enums.MenuGroup
import com.kioschool.kioschoolapi.global.common.entity.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Table

/** 직전 두 시즌에 같은 메뉴를 판 주점들의 가격. 매일 다시 계산해 통째로 바꾸므로 createdAt이 계산한 때다. */
@Entity
@Table(name = "menu_price_benchmark")
class MenuPriceBenchmark(
    @Enumerated(EnumType.STRING)
    @Column(unique = true)
    val menuGroup: MenuGroup,
    val workspaceCount: Int,
    // 이름 끝이 숫자라 이름을 맡기면 pricep25가 된다
    @Column(name = "price_p25")
    val priceP25: Int,
    val priceMedian: Int,
    @Column(name = "price_p75")
    val priceP75: Int,
    /** 그 메뉴를 판 주점에서 팔린 음식 가운데 이 메뉴의 비율. 주점마다 구한 값의 가운데 값이다. */
    val quantityShare: Double,
    /** 메뉴를 판 모든 주점 가운데 이 메뉴를 판 주점의 비율. */
    val workspaceShare: Double
) : BaseEntity() {
    val hasEnoughWorkspaces: Boolean get() = workspaceCount >= MIN_WORKSPACES

    companion object {
        /** 가격은 10곳만 모으면 싼지 비싼지의 판정이 자주 바뀌어 다른 비교보다 많이 모은다. */
        const val MIN_WORKSPACES = 15
    }
}
