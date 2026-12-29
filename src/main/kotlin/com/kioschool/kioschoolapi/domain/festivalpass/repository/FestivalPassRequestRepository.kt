package com.kioschool.kioschoolapi.domain.festivalpass.repository

import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPassRequest
import com.kioschool.kioschoolapi.domain.festivalpass.enums.FestivalPassRequestStatus
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository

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

    fun findFirstByUserIdAndSeasonIdAndStatusIn(
        userId: Long,
        seasonId: Long,
        statuses: Collection<FestivalPassRequestStatus>
    ): FestivalPassRequest?
}
