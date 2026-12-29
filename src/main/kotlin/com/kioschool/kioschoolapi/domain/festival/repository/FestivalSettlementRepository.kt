package com.kioschool.kioschoolapi.domain.festival.repository

import com.kioschool.kioschoolapi.domain.festival.entity.FestivalSettlement
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import java.time.LocalDate

@Repository
interface FestivalSettlementRepository : JpaRepository<FestivalSettlement, Long> {
    fun findByWorkspaceIdAndFestivalStartDate(workspaceId: Long, festivalStartDate: LocalDate): FestivalSettlement?

    /** 두 기기가 같이 저장하면 한쪽이 끝날 때까지 기다렸다가 새 버전을 읽는다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM FestivalSettlement s WHERE s.workspace.id = :workspaceId AND s.festivalStartDate = :startDate")
    fun findForUpdate(
        @Param("workspaceId") workspaceId: Long,
        @Param("startDate") startDate: LocalDate
    ): FestivalSettlement?
}
