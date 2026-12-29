package com.kioschool.kioschoolapi.domain.menuname.service

import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe

class MenuNameNormalizerTest : DescribeSpec({
    fun normalize(name: String) = MenuNameNormalizer.normalize(name)

    it("빈칸, 이모지, 괄호로 덧붙인 말을 뗀다") {
        normalize("두부 김치 ❤︎") shouldBe "두부김치"
        normalize("콩나물라면(2개남음)") shouldBe "콩나물라면"
        normalize("[세트전용]콘치즈") shouldBe "콘치즈"
        normalize("짜-계-치") shouldBe "짜계치"
    }

    it("이름이 모두 괄호 안에 있으면 그 안의 글을 쓴다") {
        normalize("[어묵탕]") shouldBe "어묵탕"
    }

    it("앞에 붙은 번호와 포장을 뗀다") {
        normalize("1. 두부김치") shouldBe "두부김치"
        normalize("포장-닭꼬치 3개") shouldBe "닭꼬치3개"
        normalize("포장마차 우동") shouldBe "포장마차우동"
    }

    it("영어는 소문자로, 묶음을 뜻하는 +와 &는 그대로 둔다") {
        normalize("SET A") shouldBe "seta"
        normalize("컵라면 + 주먹밥") shouldBe "컵라면+주먹밥"
        normalize("짜계치 & 만두") shouldBe "짜계치&만두"
    }

    it("글자가 하나도 없으면 빈 글이다") {
        normalize("❤️🔥") shouldBe ""
    }
})
