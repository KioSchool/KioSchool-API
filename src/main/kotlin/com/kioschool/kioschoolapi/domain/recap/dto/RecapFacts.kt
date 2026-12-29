package com.kioschool.kioschoolapi.domain.recap.dto

import com.fasterxml.jackson.annotation.JsonIgnoreProperties

/** 영상과 포스터에 쓴 숫자. 만드는 프로그램이 세어 보낸다. 로그인 없이도 보이므로 매출은 넣지 않는다. */
@JsonIgnoreProperties(ignoreUnknown = true)
data class RecapFacts(
    /** 팀 기록이 없는 주점은 null이라 orderCount를 쓴다. */
    val teamCount: Int?,
    val orderCount: Int,
    /** 밤 10시 뒤에 들어온 주문의 비율. */
    val lateOrderShare: Double?,
    val topMenuName: String?,
    val menuPair: List<String> = emptyList(),
    /** 별명의 코드. 이름과 설명은 화면이 정한다. */
    val nicknames: List<String> = emptyList(),
    /** 별명이 역대 축제에서 상위 몇 %인지. */
    val topPercent: Int?
)

data class RecapVideo(val url: String, val durationSeconds: Int)
