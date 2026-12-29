package com.kioschool.kioschoolapi.domain.festivalpass.repository

import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPass
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository

@Repository
interface FestivalPassRepository : JpaRepository<FestivalPass, Long> {
    /** 취소하지 않은 패스를 시즌 시작일 순으로 준다. */
    @Query(
        "select p from FestivalPass p join fetch p.season s " +
            "where p.user.id = :userId and p.revokedAt is null order by s.startsOn"
    )
    fun findIssued(@Param("userId") userId: Long): List<FestivalPass>

    fun existsByUserIdAndSeasonIdAndRevokedAtIsNull(userId: Long, seasonId: Long): Boolean

    fun existsByUserIdAndSeasonCodeAndRevokedAtIsNull(userId: Long, seasonCode: String): Boolean
}
