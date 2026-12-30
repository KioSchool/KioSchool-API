package com.kioschool.kioschoolapi.domain.menuname.entity

import com.kioschool.kioschoolapi.domain.menuname.enums.MenuGroupCode
import com.kioschool.kioschoolapi.factory.seededMenuGroups
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.collections.shouldBeUnique
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe

class MenuGroupTest : DescribeSpec({
    it("규칙이 고르는 묶음은 모두 테이블에 들어 있다") {
        seededMenuGroups.map { it.code } shouldContainExactlyInAnyOrder MenuGroupCode.values().map { it.name }
        seededMenuGroups.map { it.label }.shouldBeUnique()
    }

    it("안에 든 것이 저마다 다른 묶음만 가격을 비교하지 않는다") {
        seededMenuGroups.filterNot { it.comparable }.map { it.label } shouldBe
            listOf("자리 값", "음식 아님", "세트", "음료·술", "추가", "그 밖의 음식")
    }
})
