package com.kioschool.kioschoolapi.domain.festivalpass.repository

import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPassRequest
import com.kioschool.kioschoolapi.domain.festivalpass.enums.FestivalPassRequestStatus
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import java.time.LocalDateTime

@Repository
interface FestivalPassRequestRepository : JpaRepository<FestivalPassRequest, Long> {
    /**
     * 상태를 바꾸기 전에 쓴다. 같은 요청에 대한 동시 처리 중 하나만 진행시키기 위해 행을 잠근다.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from FestivalPassRequest r where r.id = :id")
    fun findByIdForUpdate(@Param("id") id: Long): FestivalPassRequest?

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(
        "select r from FestivalPassRequest r " +
            "where r.user.id = :userId and r.season.id = :seasonId and r.status in :statuses"
    )
    fun findForUpdate(
        @Param("userId") userId: Long,
        @Param("seasonId") seasonId: Long,
        @Param("statuses") statuses: Collection<FestivalPassRequestStatus>
    ): FestivalPassRequest?

    // 바뀐 행은 모든 칸을 다시 쓰므로, 잠그지 않으면 동시에 한 발급이 옛 상태로 되돌아갈 수 있다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from FestivalPassRequest r where r.user.id = :userId")
    fun findAllByUserId(@Param("userId") userId: Long): List<FestivalPassRequest>

    /** 처음 요청한 순서로 준다. */
    @Query(
        "select r from FestivalPassRequest r join fetch r.user join fetch r.season " +
            "where r.status = :status order by r.requestedAt"
    )
    fun findAllByStatusWithUser(@Param("status") status: FestivalPassRequestStatus): List<FestivalPassRequest>

    @Query("select r from FestivalPassRequest r join fetch r.user join fetch r.season")
    fun findAllWithUser(): List<FestivalPassRequest>

    @Query("select r from FestivalPassRequest r join fetch r.user where r.season.id = :seasonId")
    fun findAllBySeasonIdWithUser(@Param("seasonId") seasonId: Long): List<FestivalPassRequest>

    /** 아직 재알림을 보내지 않은 확인 중 요청. 요청 밖에서 쓰므로 user를 같이 읽는다. */
    @Query(
        "select r from FestivalPassRequest r join fetch r.user " +
            "where r.status = com.kioschool.kioschoolapi.domain.festivalpass.enums.FestivalPassRequestStatus.REQUESTED " +
            "and r.remindedAt is null and r.lastSubmittedAt <= :submittedBefore"
    )
    fun findAllNotReminded(@Param("submittedBefore") submittedBefore: LocalDateTime): List<FestivalPassRequest>

    @Modifying
    @Query(
        "update FestivalPassRequest r set r.remindedAt = :now where r.id = :id " +
            "and r.status = com.kioschool.kioschoolapi.domain.festivalpass.enums.FestivalPassRequestStatus.REQUESTED " +
            "and r.remindedAt is null and r.lastSubmittedAt <= :submittedBefore"
    )
    fun markReminded(
        @Param("id") id: Long,
        @Param("now") now: LocalDateTime,
        @Param("submittedBefore") submittedBefore: LocalDateTime
    ): Int

    fun findFirstByUserIdAndSeasonIdAndStatusIn(
        userId: Long,
        seasonId: Long,
        statuses: Collection<FestivalPassRequestStatus>
    ): FestivalPassRequest?

    fun existsBySeasonId(seasonId: Long): Boolean
}
