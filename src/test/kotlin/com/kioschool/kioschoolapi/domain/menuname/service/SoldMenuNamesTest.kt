package com.kioschool.kioschoolapi.domain.menuname.service

import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkMenuSale
import com.kioschool.kioschoolapi.domain.menuname.dto.MenuGroupDto
import com.kioschool.kioschoolapi.domain.menuname.dto.SoldMenuNameDto
import com.kioschool.kioschoolapi.domain.menuname.entity.MenuName
import com.kioschool.kioschoolapi.domain.menuname.enums.MenuGroupCode
import com.kioschool.kioschoolapi.domain.menuname.enums.MenuNameDecidedBy
import com.kioschool.kioschoolapi.factory.menuGroup
import com.kioschool.kioschoolapi.factory.menuNameDictionary
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import java.time.LocalDate

class SoldMenuNamesTest : DescribeSpec({
    val date = LocalDate.of(2027, 5, 20)
    fun sale(workspaceId: Long, name: String, price: Int = 9_000, quantity: Long = 10, isSet: Boolean = false) =
        BenchmarkMenuSale(workspaceId, date, name, price, if (isSet) 0 else null, quantity)

    val dictionary = menuNameDictionary(
        MenuName("별밤", null, MenuNameDecidedBy.AI),
        MenuName("구름이불", MenuGroupCode.OTHER_FOOD.name, MenuNameDecidedBy.AI),
        MenuName("교수님의눈물", MenuGroupCode.TTEOKBOKKI.name, MenuNameDecidedBy.MANUAL)
    )

    fun find(
        sales: List<BenchmarkMenuSale>,
        needsReview: Boolean = false,
        menuGroupCode: String? = null,
        keyword: String? = null,
        page: Int = 0,
        size: Int = 20
    ) = SoldMenuNames.find(sales, dictionary, needsReview, menuGroupCode, keyword, page, size)

    it("다듬어서 같은 이름은 하나로 합치고, 가장 많이 팔린 이름과 가격으로 보여 준다") {
        find(
            listOf(
                sale(1, "구름 이불 ☁️", 8_000, quantity = 3), sale(2, "구름이불", 9_000, quantity = 5),
                sale(2, "구름이불", 9_000, quantity = 2)
            )
        ).content shouldBe listOf(
            SoldMenuNameDto(
                name = "구름이불", price = 9_000, workspaceCount = 2, quantity = 10,
                menuGroup = MenuGroupDto.of(menuGroup(MenuGroupCode.OTHER_FOOD)), decidedByAdmin = false
            )
        )
    }

    it("판 주점이 많은 순으로, 같으면 많이 팔린 순으로 준다") {
        find(
            listOf(
                sale(1, "별밤", quantity = 100), sale(1, "구름이불", quantity = 1), sale(2, "구름이불", quantity = 1),
                sale(1, "라면", quantity = 200)
            )
        ).content.map { it.name } shouldBe listOf("구름이불", "라면", "별밤")
    }

    it("확인할 이름만 고르면 모르는 이름과 그 밖의 음식만 준다") {
        find(
            listOf(sale(1, "별밤"), sale(1, "구름이불"), sale(1, "라면"), sale(1, "교수님의 눈물")), needsReview = true
        ).content.map { it.name to it.menuGroup?.label } shouldBe listOf("구름이불" to "그 밖의 음식", "별밤" to null)
    }

    it("묶음과 검색어로 고른다. 검색어도 다듬어서 찾는다") {
        val sales = listOf(sale(1, "교수님의 눈물"), sale(1, "국물 떡볶이"), sale(1, "라면"))

        find(sales, menuGroupCode = MenuGroupCode.TTEOKBOKKI.name).content.map { it.name to it.decidedByAdmin } shouldBe
            listOf("교수님의 눈물" to true, "국물 떡볶이" to false)
        find(sales, keyword = " 교수 님의").content.map { it.name } shouldBe listOf("교수님의 눈물")
        find(sales, keyword = "🔥").content shouldBe emptyList()
    }

    it("세트 상품, 공짜로 준 것, 글자가 없는 이름은 뺀다") {
        find(listOf(sale(1, "별밤", isSet = true), sale(1, "별밤", price = 0), sale(1, "🔥"))).content shouldBe emptyList()
    }

    it("나눠서 주고 모두 몇 개인지 알려 준다") {
        val page = find((1..5).map { sale(1, "별밤$it", quantity = 10L - it) }, page = 1, size = 2)

        page.content.map { it.name } shouldBe listOf("별밤3", "별밤4")
        page.totalElements shouldBe 5
        find(listOf(sale(1, "별밤")), page = 9).content shouldBe emptyList()
    }
})
