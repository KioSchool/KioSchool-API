package com.kioschool.kioschoolapi.domain.menuname.service

import com.kioschool.kioschoolapi.domain.menuname.enums.MenuGroupCode
import com.kioschool.kioschoolapi.domain.menuname.enums.MenuGroupCode.*
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe

class MenuNameRuleTest : DescribeSpec({
    fun check(vararg expected: Pair<String, MenuGroupCode?>) = expected.forEach { (name, group) ->
        withClue(name) { MenuNameRule.find(MenuNameNormalizer.normalize(name)) shouldBe group }
    }

    it("꾸민 이름에서 음식을 알아본다") {
        check(
            "교수님이 좋아한 두부김치" to TOFU_KIMCHI,
            "한겨울 포차 오뎅탕" to FISH_CAKE_SOUP,
            "[어묵탕]" to FISH_CAKE_SOUP,
            "너와 함께 라면" to RAMYEON,
            "짜-계-치" to JJAPAGETTI,
            "안녕! 나쵸야~" to NACHO,
            "매콤 쏘시지 볶음" to SAUSAGE,
            "설탕 토마토" to SUGAR_TOMATO,
            "수박 샤~베트" to SHERBET,
            "매운 마라상-거" to MALA_XIANGGUO
        )
    }

    it("이름에 든 낱말이 같아도 다른 음식이면 나눈다") {
        check(
            "우삼겹 숙주볶음" to BEAN_SPROUT_STIR_FRY,
            "삼겹살(200g)" to PORK_BELLY,
            "삼겹김치볶음밥" to FRIED_RICE,
            "김치어묵우동" to UDON,
            "황도화채" to PUNCH,
            "세가지맛라면(사리곰탕)" to RAMYEON,
            "원조집 불닭발" to CHICKEN_FEET,
            "프렌치토스트" to TOAST,
            "콘치즈불닭" to null,
            "토마토계란볶음" to null,
            "나쵸아이스크림" to null,
            "바나나 초코 크레페" to null,
            "대파전골" to null,
            "새우동그랑땡" to null,
            "카스테라" to null,
            "토마토 얼큰 파스타" to null
        )
    }

    it("여러 음식을 묶어 파는 것은 세트다") {
        check(
            "컵라면+주먹밥" to SET_MENU,
            "A세트" to SET_MENU,
            "SET A (자두)" to SET_MENU,
            "족발+냉면 셋-트" to SET_MENU,
            "Sunset 펀치" to null
        )
    }

    it("자리 값, 음료, 음식이 아닌 것, 추가를 가른다") {
        check(
            "입장료 (인원수대로)" to ENTRY_FEE,
            "1인당 테이블비" to ENTRY_FEE,
            "자릿세" to ENTRY_FEE,
            "물" to DRINK,
            "카스" to DRINK,
            "테라" to DRINK,
            "물 (500ml)" to DRINK,
            "물냉면" to COLD_NOODLES,
            "물만두" to DUMPLING,
            "생수 추가" to DRINK,
            "[세트전용]자몽에이드" to DRINK,
            "몬스터 주먹밥" to RICE_BALL,
            "소주잔 추가" to NOT_FOOD,
            "직원호출" to NOT_FOOD,
            "치즈 추가" to EXTRA,
            "공기밥" to EXTRA
        )
    }

    it("이름만으로 알 수 없으면 모른다고 한다") {
        check("교수님의 눈물" to null, "별밤" to null, "" to null)
    }
})
