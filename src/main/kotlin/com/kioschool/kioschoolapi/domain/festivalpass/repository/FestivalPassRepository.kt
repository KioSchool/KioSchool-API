package com.kioschool.kioschoolapi.domain.festivalpass.repository

import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPass
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import java.time.LocalDate
import java.time.LocalDateTime

@Repository
interface FestivalPassRepository : JpaRepository<FestivalPass, Long> {
    /** 취소하지 않은 패스를 시즌 시작일 순으로 준다. */
    @Query(
        "select p from FestivalPass p join fetch p.season s " +
            "where p.user.id = :userId and p.revokedAt is null order by s.startsOn"
    )
    fun findIssued(@Param("userId") userId: Long): List<FestivalPass>

    /** 취소하기 전에 쓴다. 같은 패스를 동시에 두 번 취소하지 않도록 행을 잠근다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from FestivalPass p where p.id = :id")
    fun findByIdForUpdate(@Param("id") id: Long): FestivalPass?

    @Query("select p from FestivalPass p join fetch p.user join fetch p.season")
    fun findAllWithUserAndSeason(): List<FestivalPass>

    @Query("select p from FestivalPass p join fetch p.user join fetch p.season s where s.id = :seasonId")
    fun findAllBySeasonIdWithUserAndSeason(@Param("seasonId") seasonId: Long): List<FestivalPass>

    /** 취소하지 않은 패스 가운데 시즌이 그 기간에 걸친 것. */
    @Query(
        "select p from FestivalPass p join fetch p.user join fetch p.season s " +
            "where p.revokedAt is null and s.startsOn <= :until and s.endsOn >= :since"
    )
    fun findAllIssuedInSeasonsBetween(@Param("since") since: LocalDate, @Param("until") until: LocalDate): List<FestivalPass>

    fun findAllByRevokedAtIsNullAndIssuedAtGreaterThanEqualAndIssuedAtLessThan(
        from: LocalDateTime,
        to: LocalDateTime
    ): List<FestivalPass>

    fun existsByUserIdAndSeasonIdAndRevokedAtIsNull(userId: Long, seasonId: Long): Boolean

    fun existsBySeasonId(seasonId: Long): Boolean
}
