package com.kioschool.kioschoolapi.domain.festival.service

import java.time.LocalDate

/** 비교 통계를 나누는 반기. 패스를 팔기 전의 기록에도 쓰며, 패스로 볼 수 있는 기간은 FestivalPassSeason이 정한다. */
object FestivalSeason {
    /** 그 날짜가 든 반기의 첫날. 봄은 1월 1일, 가을은 7월 1일. */
    fun startOf(date: LocalDate): LocalDate = LocalDate.of(date.year, if (date.monthValue <= 6) 1 else 7, 1)
}
