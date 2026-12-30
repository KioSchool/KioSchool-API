package com.kioschool.kioschoolapi.domain.festivalpass.event

/** renamed는 입금한 이름을 다시 적은 것인지. */
data class FestivalPassRequestSubmittedEvent(val requestId: Long, val renamed: Boolean)
