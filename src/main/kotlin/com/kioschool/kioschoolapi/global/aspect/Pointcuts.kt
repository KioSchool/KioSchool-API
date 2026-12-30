package com.kioschool.kioschoolapi.global.aspect

/**
 * 우리 코드에만 적용하는 AOP 규칙 앞에 붙인다.
 * 없으면 스프링이 뜰 때 라이브러리 빈까지 메서드를 하나씩 규칙과 맞춰 봐서 기동이 느려진다.
 */
const val WITHIN_APP = "within(com.kioschool.kioschoolapi..*)"
