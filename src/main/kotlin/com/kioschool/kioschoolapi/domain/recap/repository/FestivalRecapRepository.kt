package com.kioschool.kioschoolapi.domain.recap.repository

import com.kioschool.kioschoolapi.domain.recap.entity.FestivalRecap
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import java.time.LocalDate
import java.time.LocalDateTime

@Repository
interface FestivalRecapRepository : JpaRepository<FestivalRecap, Long> {
    fun findByWorkspaceIdAndFestivalStartDate(workspaceId: Long, festivalStartDate: LocalDate): FestivalRecap?

    @Query("select r from FestivalRecap r join fetch r.workspace w join fetch w.owner where r.shareToken = :shareToken")
    fun findByShareToken(@Param("shareToken") shareToken: String): FestivalRecap?

    @Query(
        "select r from FestivalRecap r join fetch r.workspace " +
            "where r.festivalStartDate between :from and :until order by r.festivalStartDate desc, r.id desc"
    )
    fun findAllByStartDateBetween(@Param("from") from: LocalDate, @Param("until") until: LocalDate): List<FestivalRecap>

    @Query("select r from FestivalRecap r join fetch r.workspace where r.id in :ids order by r.id")
    fun findAllWithWorkspaceByIdIn(@Param("ids") ids: Collection<Long>): List<FestivalRecap>

    /** 잠그기 전에 엔티티를 읽으면 옛 상태가 남으므로 날짜만 읽는다. */
    @Query("select p.recap.festivalStartDate from FestivalRecapPoster p where p.id = :posterId and p.recap.workspace.id = :workspaceId")
    fun findStartDateByPosterId(@Param("workspaceId") workspaceId: Long, @Param("posterId") posterId: Long): LocalDate?

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from FestivalRecap r where r.id = :id")
    fun findByIdForUpdate(@Param("id") id: Long): FestivalRecap?

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(
        "select r from FestivalRecap r where r.workspace.id = :workspaceId " +
            "and r.id = (select p.recap.id from FestivalRecapPoster p where p.id = :posterId)"
    )
    fun findByPosterIdForUpdate(@Param("workspaceId") workspaceId: Long, @Param("posterId") posterId: Long): FestivalRecap?

    /** 할 일이 남았는데 아무도 잡고 있지 않은 것. 잡은 채로 시간이 지난 것은 하다가 만 것이다. */
    @Query(
        "select r.id from FestivalRecap r " +
            "where (r.status = com.kioschool.kioschoolapi.domain.recap.enums.RecapStatus.CREATING or r.retryRequested = true or r.leasedUntil is not null " +
            "or exists (select p.id from FestivalRecapPoster p where p.recap = r and p.redrawing = true)) " +
            "and (r.leasedUntil is null or r.leasedUntil < :now) order by r.id"
    )
    fun findClaimableIds(@Param("now") now: LocalDateTime): List<Long>

    /** 프로그램이 둘 떠 있어도 먼저 잡은 쪽만 1을 받는다. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(
        "update FestivalRecap r set r.leasedUntil = :until " +
            "where r.id = :id and (r.leasedUntil is null or r.leasedUntil < :now)"
    )
    fun lease(@Param("id") id: Long, @Param("now") now: LocalDateTime, @Param("until") until: LocalDateTime): Int

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update FestivalRecap r set r.leasedUntil = :until where r.id in :ids and r.leasedUntil is not null")
    fun renewLeases(@Param("ids") ids: Collection<Long>, @Param("until") until: LocalDateTime): Int
}
