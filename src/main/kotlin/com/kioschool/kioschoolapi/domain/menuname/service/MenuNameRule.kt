package com.kioschool.kioschoolapi.domain.menuname.service

import com.kioschool.kioschoolapi.domain.menuname.enums.MenuGroupCode
import com.kioschool.kioschoolapi.domain.menuname.enums.MenuGroupCode.*

/**
 * 이름에 든 낱말로 묶음을 고른다. 위에서부터 보고 처음 맞는 것을 쓰므로 차례가 뜻을 가진다.
 * "황도화채"는 화채가 황도보다 위라서 화채이고, "소주잔 추가"는 음식 아님이 음료·술보다 위라서 음식 아님이다.
 */
object MenuNameRule {
    private val PATTERNS: List<Pair<MenuGroupCode, Regex>> = listOf(
        ENTRY_FEE to "입장[료권비]|상차림|차림비|자[리릿]세|자리(이용)?[료비]|테이블(당)?(이용|기본)?([료비]|요금|차지)|좌석비|타임비|인원수|기본료|이용료",
        NOT_FOOD to "앞접시|종이컵|소주[잔컵]|맥주[잔컵]|젓가락|숟가락|수저|물티슈|냅킨|호출|뽑기|이벤트|신청곡|게임|사진|굿즈|스티커|키링|쿠폰|합석",
        SET_MENU to "세트|셋트|쎄트|(?<![a-z])set(?![a-z]{2})|콤보|[+&]",
        DRINK to "^(얼음|시원한|맑은|맛있는)?물(\\d+(ml|l)?)?$|생수|콜라|사이다|에이드|아이스티|음료|식혜|쿨피스|" +
            "참이슬|처음처럼|진로|소주|맥주|카스(?!테라|텔라)|(?<!카스)테라|켈리|막걸리|하이볼|제로$|환타|스프라이트|펩시|웰치스|[주쥬]스$|커피|아메리카노|" +
            "라떼|모히또|토닉|밀키스|탄산수|닥터페퍼|복분자|얼음컵|^얼음$|슬러시|스무디|토레타|포카리|파워에이드",
        EXTRA to "추가|공[기깃]밥|토핑|사리$|햇반|^(치즈|계란|밥|소스)$",
        JJAPAGETTI to "짜파게티|짜파구리|짜계치",
        TOFU_KIMCHI to "두부.*김치|김치.*두부",
        TTEOKBOKKI to "떡[볶뽁]|떡뽀끼",
        SOTTEOK to "[소쏘]떡",
        BULDAK_NOODLES to "불닭볶음면|불닭면|불닭게티",
        JJAMPPONG to "짬뽕",
        RAMYEON to "라면|너구리|육개장|라볶이",
        UDON to "우동(?!그랑)",
        FISH_CAKE_SOUP to "어묵|오뎅|오댕",
        CHICKEN_SKEWER to "닭꼬치",
        CHICKEN_FEET to "닭발",
        CHICKEN to "치킨(?!마요)|닭강정|가라아게|닭튀김|통닭|후라이드",
        MALA_XIANGGUO to "샹[궈거]|상[궈거]$",
        SPICY_PORK to "제육|두루치기",
        FRIES to "감자튀김|감튀|웨지감자|회오리감자",
        SAUSAGE to "[소쏘][시세]지|쏘야|비엔나",
        CORN_CHEESE to "^(?!.*불닭).*(콘치즈|콘버터)",
        NACHO to "^(?!.*(타코|아이스크림|바나나[초쵸])).*나[초쵸]",
        PUNCH to "화채",
        RICE_BALL to "주먹밥",
        GOLBAENGI to "골뱅이",
        CANNED_PEACH to "황도",
        BEAN_SPROUT_STIR_FRY to "숙주",
        FRIED_RICE to "볶음밥",
        PORK_BELLY to "(?<!우)삼겹살",
        DRIED_SNACK to "먹태|황태|노가리|쥐포",
        EGG_ROLL to "[계달][란걀]말이",
        STEAMED_EGG to "[계달][란걀]찜",
        KIMCHI_PANCAKE to "김치전",
        SCALLION_PANCAKE to "파전(?!골)|부추전|해물전",
        POTATO_PANCAKE to "감자전",
        RAW_BEEF to "육회(?!비빔)",
        DUMPLING to "만두|교자",
        KIMCHI_STEW to "김치찌개",
        SOFT_TOFU_STEW to "순두부",
        SAUSAGE_STEW to "부대찌개",
        COLD_MUK_SOUP to "묵사발",
        COLD_NOODLES to "냉면",
        KIMCHI_NOODLES to "김치말이",
        SUNDAE to "순대|곱창|막창",
        PIZZA to "피자",
        OKONOMIYAKI to "오코노미",
        TAKOYAKI to "타코야[끼키]",
        TOAST to "토스트",
        CANAPE to "[카까]나페",
        SHAVED_ICE to "빙수",
        SHERBET to "샤베트|셔벗",
        SUGAR_TOMATO to "토마토(?!.*(계란|달걀|스파|파스타|주스))"
    ).map { (group, pattern) -> group to Regex(pattern) }

    /** @param normalizedName MenuNameNormalizer로 다듬은 이름 */
    fun find(normalizedName: String): MenuGroupCode? =
        PATTERNS.firstOrNull { (_, pattern) -> pattern.containsMatchIn(normalizedName) }?.first
}
