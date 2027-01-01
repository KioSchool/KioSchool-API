package com.kioschool.kioschoolapi.domain.festival.service

import java.time.LocalDate

/** 날짜를 하루씩 이어진 것끼리 묶는다. 겹친 날은 하나로 보고 오름차순이다. */
fun Iterable<LocalDate>.toConsecutiveRuns(): List<List<LocalDate>> {
    val runs = mutableListOf<MutableList<LocalDate>>()
    distinct().sorted().forEach { date ->
        if (runs.lastOrNull()?.last() == date.minusDays(1)) runs.last().add(date)
        else runs.add(mutableListOf(date))
    }
    return runs
}
