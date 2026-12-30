package com.kioschool.kioschoolapi.domain.festivalpass.dto

import java.time.LocalDate
import java.time.LocalDateTime

/** 오늘 발급 수는 취소한 것을 빼고 센다. freeIssuedTodayCount는 issuedTodayCount에 들어 있다. */
data class FestivalPassSummaryDto(
    val pendingCount: Int,
    val oldestRequestedAt: LocalDateTime?,
    val issuedTodayCount: Int,
    val freeIssuedTodayCount: Int,
    val season: String?,
    val soldCount: Int,
    val revenue: Long,
    val dailySalesSurvey: DailySalesSurveyDto
)

/** 테이블 수별 매출 화면에 적어 둔 조사 값. outdated가 true면 사람이 다시 조사해 고친다. */
data class DailySalesSurveyDto(
    val surveyedUntil: LocalDate,
    val outdated: Boolean
)
