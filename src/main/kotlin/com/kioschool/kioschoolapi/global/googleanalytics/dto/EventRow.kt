package com.kioschool.kioschoolapi.global.googleanalytics.dto

/** 이벤트 이름과, 물어본 차례대로의 파라미터 값. 값이 없던 파라미터는 "(not set)"이다. */
data class EventRow(
    val eventName: String,
    val parameters: List<String>
)
