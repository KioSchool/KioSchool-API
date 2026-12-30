package com.kioschool.kioschoolapi.domain.menuname.dto

/** 어느 묶음인지 물어볼 메뉴. 이름만으로 모를 때 가격이 도움이 된다. */
data class MenuNameCandidate(
    val name: String,
    val price: Int
)
