package com.kioschool.kioschoolapi.domain.statistics.repository

import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkDay
import com.kioschool.kioschoolapi.domain.statistics.entity.DailyOrderStatistic
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Optional

@Repository
interface DailyOrderStatisticRepository : JpaRepository<DailyOrderStatistic, Long> {
    fun findByWorkspaceIdAndReferenceDate(workspaceId: Long, referenceDate: LocalDate): Optional<DailyOrderStatistic>

    fun findAllByReferenceDate(referenceDate: LocalDate): List<DailyOrderStatistic>

    fun findAllByTotalOrders(totalOrders: Int): List<DailyOrderStatistic>

    fun findAllByWorkspaceIdAndTotalOrdersGreaterThan(workspaceId: Long, totalOrders: Int): List<DailyOrderStatistic>

    fun deleteByWorkspaceId(workspaceId: Long)

    @Query("SELECT COALESCE(SUM(d.totalRevenue), 0) FROM DailyOrderStatistic d WHERE d.excludedFromCalendar = false")
    fun sumTotalRevenue(): Long

    @Query("SELECT COALESCE(SUM(d.totalOrders), 0) FROM DailyOrderStatistic d WHERE d.excludedFromCalendar = false")
    fun sumTotalOrders(): Long

    @Query("SELECT COALESCE(SUM(d.totalRevenue), 0) FROM DailyOrderStatistic d WHERE d.referenceDate >= :since AND d.excludedFromCalendar = false")
    fun sumTotalRevenueSince(@Param("since") since: LocalDate): Long

    @Query("SELECT COALESCE(SUM(d.totalOrders), 0) FROM DailyOrderStatistic d WHERE d.referenceDate >= :since AND d.excludedFromCalendar = false")
    fun sumTotalOrdersSince(@Param("since") since: LocalDate): Long

    @Query("SELECT d FROM DailyOrderStatistic d WHERE d.referenceDate >= :since AND d.excludedFromCalendar = false ORDER BY d.referenceDate ASC")
    fun findAllSince(@Param("since") since: LocalDate): List<DailyOrderStatistic>

    @Query("""
        SELECT d.workspace.id, SUM(d.totalRevenue), SUM(d.totalOrders)
        FROM DailyOrderStatistic d
        WHERE d.referenceDate >= :since AND d.excludedFromCalendar = false
        GROUP BY d.workspace.id
        ORDER BY SUM(d.totalRevenue) DESC
    """)
    fun findTopWorkspacesByRevenueSince(@Param("since") since: LocalDate): List<Array<Any>>

    @Query("SELECT COUNT(DISTINCT d.workspace.id) FROM DailyOrderStatistic d WHERE d.referenceDate >= :since AND d.totalOrders > 0 AND d.excludedFromCalendar = false")
    fun countActiveWorkspacesSince(@Param("since") since: LocalDate): Long

    /** 그 기간에 주문이 있고 달력에서 숨기지 않은 날이 하루라도 있는 주점 수. */
    @Query("SELECT COUNT(DISTINCT d.workspace.id) FROM DailyOrderStatistic d WHERE d.referenceDate BETWEEN :startsOn AND :endsOn AND d.totalOrders > 0 AND d.excludedFromCalendar = false")
    fun countOpenedWorkspaces(@Param("startsOn") startsOn: LocalDate, @Param("endsOn") endsOn: LocalDate): Int

    @Query("SELECT COALESCE(SUM(d.totalOrders), 0) FROM DailyOrderStatistic d WHERE d.referenceDate >= :since AND d.workspace.id = :workspaceId")
    fun sumTotalOrdersSinceByWorkspace(@Param("since") since: LocalDate, @Param("workspaceId") workspaceId: Long): Long

    @Query("""
        SELECT d FROM DailyOrderStatistic d
        JOIN FETCH d.workspace w
        JOIN FETCH w.owner o
        WHERE YEAR(d.referenceDate) = :year
        AND MONTH(d.referenceDate) = :month
        AND d.totalOrders > 0
        ORDER BY d.referenceDate ASC
    """)
    fun findByYearAndMonth(
        @Param("year") year: Int,
        @Param("month") month: Int
    ): List<DailyOrderStatistic>

    @Modifying
    @Query("UPDATE DailyOrderStatistic d SET d.excludedFromCalendar = true WHERE d.totalOrders > 0 AND d.totalOrders < :minOrders")
    fun excludeAllByTotalOrdersLessThan(@Param("minOrders") minOrders: Int): Int

    @Query(
        """
        SELECT d.referenceDate FROM DailyOrderStatistic d
        WHERE d.workspace.id = :workspaceId
          AND d.referenceDate >= :since
          AND d.excludedFromCalendar = true
    """
    )
    fun findExcludedDatesByWorkspaceIdSince(
        @Param("workspaceId") workspaceId: Long,
        @Param("since") since: LocalDate
    ): List<LocalDate>

    @Query(
        """
        SELECT d.referenceDate FROM DailyOrderStatistic d
        WHERE d.workspace.id = :workspaceId
          AND d.excludedFromCalendar = true
          AND d.totalOrders >= :minOrders
    """
    )
    fun findManuallyExcludedDates(
        @Param("workspaceId") workspaceId: Long,
        @Param("minOrders") minOrders: Int
    ): List<LocalDate>

    /** 다른 주점과 비교할 때 넣는 날. 엔티티로 읽으면 JSON 칸까지 풀게 되어 필요한 칸만 읽는다. */
    @Query(
        """
        SELECT new com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkDay(
            w.id, o.id, d.referenceDate, d.usedTableCount, d.totalOrders, d.totalRevenue,
            d.firstOrderAt, d.lastOrderAt, d.stayMinutesMedian, d.servingMinutesMedian, d.soldMenuCount
        )
        FROM DailyOrderStatistic d
        JOIN d.workspace w
        JOIN w.owner o
        WHERE d.totalOrders >= :minOrders
          AND d.totalRevenue > 0
          AND d.usedTableCount IS NOT NULL
          AND d.firstOrderAt IS NOT NULL
          AND d.lastOrderAt IS NOT NULL
          AND d.excludedFromCalendar = false
          AND w.excludedFromBenchmark = false
          AND o.role <> com.kioschool.kioschoolapi.global.common.enums.UserRole.SUPER_ADMIN
    """
    )
    fun findBenchmarkDays(@Param("minOrders") minOrders: Int): List<BenchmarkDay>

    @Query("SELECT d.id FROM DailyOrderStatistic d WHERE d.totalOrders > 0 AND d.firstOrderAt IS NULL ORDER BY d.id")
    fun findIdsWithoutActivity(): List<Long>

    // 엔티티를 고치면 감사(@LastModifiedDate)가 또 바꾸므로 JPQL로 직접 되돌린다
    @Modifying
    @Query("UPDATE DailyOrderStatistic d SET d.updatedAt = :updatedAt WHERE d.id = :id")
    fun restoreUpdatedAt(@Param("id") id: Long, @Param("updatedAt") updatedAt: LocalDateTime): Int
}
