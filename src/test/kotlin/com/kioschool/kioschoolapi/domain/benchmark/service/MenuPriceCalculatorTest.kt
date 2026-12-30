package com.kioschool.kioschoolapi.domain.benchmark.service

import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkMenuSale
import com.kioschool.kioschoolapi.domain.menuname.enums.MenuGroupCode
import com.kioschool.kioschoolapi.factory.menuNameDictionary
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import java.time.LocalDate

class MenuPriceCalculatorTest : DescribeSpec({
    val date = LocalDate.of(2027, 5, 20)
    fun sale(workspaceId: Long, name: String, price: Int, quantity: Long = 10, isSet: Boolean = false, on: LocalDate = date) =
        BenchmarkMenuSale(workspaceId, on, name, price, if (isSet) 1_000 else null, quantity)

    fun calculate(vararg sales: BenchmarkMenuSale) =
        MenuPriceCalculator.calculate(sales.toList(), menuNameDictionary())
            .associateBy { MenuGroupCode.valueOf(it.menuGroupCode) }

    it("주점마다 값 하나로 세어 가운데 값을 구하고, 아래쪽 값은 500원 단위로 내리고 위쪽 값은 올린다") {
        val tofu = calculate(
            sale(1, "두부김치", 14_000), sale(2, "두부 김치", 15_000), sale(3, "손맛 두부김치", 16_300),
            sale(4, "두부김치", 18_000)
        ).getValue(MenuGroupCode.TOFU_KIMCHI)

        tofu.workspaceCount shouldBe 4
        // 14,750과 16,725
        tofu.priceP25 shouldBe 14_500
        tofu.priceMedian shouldBe 15_700
        tofu.priceP75 shouldBe 17_000
    }

    it("한 주점이 같은 메뉴를 여러 이름으로 팔았으면 그 가운데 값 하나만 센다") {
        val nacho = calculate(
            sale(1, "나쵸", 6_000), sale(1, "치즈 나쵸", 8_000), sale(2, "나초", 7_000)
        ).getValue(MenuGroupCode.NACHO)

        nacho.workspaceCount shouldBe 2
        nacho.priceMedian shouldBe 7_000
    }

    it("이틀 동안 판 개수를 더해서 3개가 안 되는 메뉴, 공짜로 준 메뉴, 세트 상품은 가격에 넣지 않는다") {
        val prices = calculate(
            sale(1, "황도", 5_000, quantity = 2),
            sale(2, "황도", 6_000, quantity = 2), sale(2, "황도", 6_000, quantity = 1, on = date.plusDays(1)),
            sale(3, "황도", 0),
            sale(4, "황도 한 판", 20_000, isSet = true)
        )

        prices.getValue(MenuGroupCode.CANNED_PEACH).workspaceCount shouldBe 1
        prices.getValue(MenuGroupCode.CANNED_PEACH).priceMedian shouldBe 6_000
    }

    it("가격을 견줄 수 없는 묶음과 모르는 이름은 만들지 않는다") {
        calculate(sale(1, "콜라", 2_000), sale(1, "입장료", 5_000), sale(1, "A세트", 30_000), sale(1, "별밤", 9_000))
            .keys shouldBe emptySet()
    }

    it("팔린 음식 가운데 그 메뉴의 비율을 준다. 음료와 자리 값은 빼고, 모르는 이름은 음식으로 본다") {
        val ramyeon = calculate(
            sale(1, "라면", 4_000, quantity = 30), sale(1, "별밤", 9_000, quantity = 70),
            sale(1, "콜라", 2_000, quantity = 500), sale(1, "입장료", 5_000, quantity = 500),
            sale(2, "라면", 4_000, quantity = 50), sale(2, "두부김치", 9_000, quantity = 50)
        ).getValue(MenuGroupCode.RAMYEON)

        ramyeon.quantityShare shouldBe 0.4
        ramyeon.workspaceShare shouldBe 1.0
    }

    it("그 메뉴를 판 주점의 비율은 메뉴를 판 모든 주점에서 센다") {
        calculate(sale(1, "라면", 4_000), sale(2, "두부김치", 9_000), sale(3, "별밤", 9_000))
            .getValue(MenuGroupCode.RAMYEON).workspaceShare shouldBe 0.33
    }
})
