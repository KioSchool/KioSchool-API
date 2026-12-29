package com.kioschool.kioschoolapi.domain.festivalpass.dto

/** 한 시즌에 패스 화면을 본 기록. Redis에 저장한다. */
data class FestivalPassVisits(
    val visits: List<FestivalPassVisit>
)

/** 주점이 패스 화면을 봤거나 사기를 누른 일. source는 들어온 곳이고 모르면 null이다. */
data class FestivalPassVisit(
    val workspaceId: Long,
    val source: String?,
    val checkoutOpened: Boolean
)
