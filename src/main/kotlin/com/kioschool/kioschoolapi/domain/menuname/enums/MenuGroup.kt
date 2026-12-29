package com.kioschool.kioschoolapi.domain.menuname.enums

/**
 * 이름이 달라도 같은 메뉴로 보는 묶음.
 *
 * @param label 화면과 AI에 보내는 이름
 * @param comparable 다른 주점과 가격을 비교할지. 안에 든 것이 저마다 달라 가격을 견줄 수 없으면 false이고, 종류만 알려 준다
 */
enum class MenuGroup(val label: String, val kind: MenuKind, val comparable: Boolean = true) {
    ENTRY_FEE("자리 값", MenuKind.ENTRY_FEE, comparable = false),
    NOT_FOOD("음식 아님", MenuKind.OTHER, comparable = false),
    SET_MENU("세트", MenuKind.FOOD, comparable = false),
    DRINK("음료·술", MenuKind.DRINK, comparable = false),
    EXTRA("추가", MenuKind.FOOD, comparable = false),

    JJAPAGETTI("짜파게티", MenuKind.FOOD),
    TOFU_KIMCHI("두부김치", MenuKind.FOOD),
    TTEOKBOKKI("떡볶이", MenuKind.FOOD),
    SOTTEOK("소떡소떡", MenuKind.FOOD),
    BULDAK_NOODLES("불닭볶음면", MenuKind.FOOD),
    JJAMPPONG("짬뽕", MenuKind.FOOD),
    RAMYEON("라면", MenuKind.FOOD),
    UDON("우동", MenuKind.FOOD),
    FISH_CAKE_SOUP("어묵탕", MenuKind.FOOD),
    CHICKEN_SKEWER("닭꼬치", MenuKind.FOOD),
    CHICKEN_FEET("닭발", MenuKind.FOOD),
    CHICKEN("치킨·닭강정", MenuKind.FOOD),
    MALA_XIANGGUO("마라샹궈", MenuKind.FOOD),
    SPICY_PORK("제육볶음", MenuKind.FOOD),
    FRIES("감자튀김", MenuKind.FOOD),
    SAUSAGE("소시지", MenuKind.FOOD),
    CORN_CHEESE("콘치즈", MenuKind.FOOD),
    NACHO("나초", MenuKind.FOOD),
    PUNCH("화채", MenuKind.FOOD),
    RICE_BALL("주먹밥", MenuKind.FOOD),
    GOLBAENGI("골뱅이무침", MenuKind.FOOD),
    CANNED_PEACH("황도", MenuKind.FOOD),
    BEAN_SPROUT_STIR_FRY("숙주볶음", MenuKind.FOOD),
    FRIED_RICE("볶음밥", MenuKind.FOOD),
    PORK_BELLY("삼겹살", MenuKind.FOOD),
    DRIED_SNACK("먹태·쥐포", MenuKind.FOOD),
    EGG_ROLL("계란말이", MenuKind.FOOD),
    STEAMED_EGG("계란찜", MenuKind.FOOD),
    KIMCHI_PANCAKE("김치전", MenuKind.FOOD),
    SCALLION_PANCAKE("파전·부추전", MenuKind.FOOD),
    POTATO_PANCAKE("감자전", MenuKind.FOOD),
    RAW_BEEF("육회", MenuKind.FOOD),
    DUMPLING("만두", MenuKind.FOOD),
    KIMCHI_STEW("김치찌개", MenuKind.FOOD),
    SOFT_TOFU_STEW("순두부찌개", MenuKind.FOOD),
    SAUSAGE_STEW("부대찌개", MenuKind.FOOD),
    COLD_MUK_SOUP("묵사발", MenuKind.FOOD),
    COLD_NOODLES("냉면", MenuKind.FOOD),
    KIMCHI_NOODLES("김치말이국수", MenuKind.FOOD),
    SUNDAE("순대·곱창", MenuKind.FOOD),
    PIZZA("피자", MenuKind.FOOD),
    OKONOMIYAKI("오코노미야끼", MenuKind.FOOD),
    TAKOYAKI("타코야끼", MenuKind.FOOD),
    TOAST("토스트", MenuKind.FOOD),
    CANAPE("카나페", MenuKind.FOOD),
    SHAVED_ICE("빙수", MenuKind.FOOD),
    SHERBET("샤베트", MenuKind.FOOD),
    SUGAR_TOMATO("설탕토마토", MenuKind.FOOD),

    OTHER_FOOD("그 밖의 음식", MenuKind.FOOD, comparable = false)
}
