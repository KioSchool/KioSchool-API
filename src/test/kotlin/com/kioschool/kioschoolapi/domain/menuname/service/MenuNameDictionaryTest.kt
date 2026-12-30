package com.kioschool.kioschoolapi.domain.menuname.service

import com.kioschool.kioschoolapi.domain.menuname.entity.MenuGroup
import com.kioschool.kioschoolapi.domain.menuname.entity.MenuName
import com.kioschool.kioschoolapi.domain.menuname.enums.MenuGroupCode
import com.kioschool.kioschoolapi.domain.menuname.enums.MenuKind
import com.kioschool.kioschoolapi.domain.menuname.enums.MenuNameDecidedBy
import com.kioschool.kioschoolapi.factory.menuGroup
import com.kioschool.kioschoolapi.factory.menuNameDictionary
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe

class MenuNameDictionaryTest : DescribeSpec({
    fun ai(name: String, code: MenuGroupCode?) = MenuName(name, code?.name, MenuNameDecidedBy.AI)
    fun manual(name: String, code: MenuGroupCode) = MenuName(name, code.name, MenuNameDecidedBy.MANUAL)

    it("규칙으로 모르는 이름은 AI가 고른 묶음을 쓴다") {
        menuNameDictionary(ai("교수님의눈물", MenuGroupCode.RAMYEON)).find("교수님의 눈물 😭") shouldBe
            menuGroup(MenuGroupCode.RAMYEON)
    }

    it("규칙으로 알 수 있으면 AI가 다르게 골랐어도 규칙을 따른다") {
        menuNameDictionary(ai("두부김치", MenuGroupCode.KIMCHI_STEW)).find("두부김치") shouldBe
            menuGroup(MenuGroupCode.TOFU_KIMCHI)
    }

    it("사람이 옮긴 묶음이 가장 앞선다") {
        menuNameDictionary(manual("두부김치", MenuGroupCode.SET_MENU)).find("두부김치") shouldBe
            menuGroup(MenuGroupCode.SET_MENU)
    }

    it("규칙에 없이 새로 만든 묶음도 찾는다") {
        val omelet = MenuGroup("added-1", "오믈렛", MenuKind.FOOD, comparable = true)

        menuNameDictionary(MenuName("구름이불", "added-1", MenuNameDecidedBy.AI), addedGroups = listOf(omelet))
            .find("구름 이불") shouldBe omelet
    }

    it("적어 둔 것도 규칙도 없으면 모른다") {
        menuNameDictionary().find("별밤") shouldBe null
    }

    it("아직 아무도 정하지 않은 이름만 모르는 이름이다. AI도 모른다고 한 이름은 다시 묻지 않는다") {
        val sut = menuNameDictionary(ai("별밤", null))

        sut.isUndecided("별밤") shouldBe false
        sut.isUndecided("두부김치") shouldBe false
        sut.isUndecided("교수님의 눈물") shouldBe true
        sut.isUndecided("🔥") shouldBe false
    }

    it("모르는 이름과 그 밖의 음식은 사람이 봐야 한다. 사람이 이미 정한 이름은 그 밖의 음식이어도 다시 보지 않는다") {
        val sut = menuNameDictionary(
            ai("별밤", null), ai("구름이불", MenuGroupCode.OTHER_FOOD), ai("교수님의눈물", MenuGroupCode.RAMYEON),
            manual("월급날", MenuGroupCode.OTHER_FOOD)
        )

        listOf("별밤", "구름 이불", "처음 보는 이름").map(sut::needsReview) shouldBe listOf(true, true, true)
        listOf("교수님의 눈물", "두부김치", "월급날", "🔥").map(sut::needsReview) shouldBe List(4) { false }
    }
})
