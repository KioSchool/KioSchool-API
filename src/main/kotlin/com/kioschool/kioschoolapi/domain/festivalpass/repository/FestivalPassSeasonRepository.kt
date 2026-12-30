package com.kioschool.kioschoolapi.domain.festivalpass.repository

import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPassSeason
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import java.time.LocalDate

@Repository
interface FestivalPassSeasonRepository : JpaRepository<FestivalPassSeason, Long> {
    fun findFirstByStartsOnLessThanEqualAndEndsOnGreaterThanEqual(
        startsOn: LocalDate,
        endsOn: LocalDate
    ): FestivalPassSeason?

    fun findByCode(code: String): FestivalPassSeason?

    fun findAllByOrderByStartsOnDesc(): List<FestivalPassSeason>
}
