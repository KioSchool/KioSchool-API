package com.kioschool.kioschoolapi.domain.menuname.service

import com.kioschool.kioschoolapi.domain.menuname.entity.MenuName
import com.kioschool.kioschoolapi.domain.menuname.enums.MenuGroup
import com.kioschool.kioschoolapi.domain.menuname.enums.MenuNameDecidedBy
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe

class MenuNameDictionaryTest : DescribeSpec({
    fun dictionary(vararg names: MenuName) = MenuNameDictionary(names.toList())
    fun ai(name: String, group: MenuGroup?) = MenuName(name, group, MenuNameDecidedBy.AI)
    fun manual(name: String, group: MenuGroup?) = MenuName(name, group, MenuNameDecidedBy.MANUAL)

    it("규칙으로 모르는 이름은 AI가 고른 묶음을 쓴다") {
        dictionary(ai("교수님의눈물", MenuGroup.RAMYEON)).find("교수님의 눈물 😭") shouldBe MenuGroup.RAMYEON
    }

    it("규칙으로 알 수 있으면 AI가 다르게 골랐어도 규칙을 따른다") {
        dictionary(ai("두부김치", MenuGroup.KIMCHI_STEW)).find("두부김치") shouldBe MenuGroup.TOFU_KIMCHI
    }

    it("사람이 고친 것이 가장 앞선다. 비교하지 않게 비워 둔 것도 그대로 따른다") {
        dictionary(manual("야근이라면", null)).find("야근이라면") shouldBe null
        dictionary(manual("두부김치", MenuGroup.SET_MENU)).find("두부김치") shouldBe MenuGroup.SET_MENU
    }

    it("적어 둔 것도 규칙도 없으면 모른다") {
        dictionary().find("별밤") shouldBe null
    }

    it("아직 아무도 정하지 않은 이름만 모르는 이름이다. AI도 모른다고 한 이름은 다시 묻지 않는다") {
        val sut = dictionary(ai("별밤", null))

        sut.isUndecided("별밤") shouldBe false
        sut.isUndecided("두부김치") shouldBe false
        sut.isUndecided("교수님의 눈물") shouldBe true
        sut.isUndecided("🔥") shouldBe false
    }
})
