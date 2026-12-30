package com.kioschool.kioschoolapi.domain.benchmark.service

import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkAvailabilityDto
import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkDay
import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkGroupDto
import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkTarget
import com.kioschool.kioschoolapi.domain.benchmark.enums.BenchmarkGroupCode
import com.kioschool.kioschoolapi.domain.statistics.repository.DailyOrderStatisticRepository
import com.kioschool.kioschoolapi.domain.workspace.entity.Workspace
import com.kioschool.kioschoolapi.domain.workspace.repository.WorkspaceTableRepository
import com.kioschool.kioschoolapi.global.common.enums.UnavailableReason
import com.kioschool.kioschoolapi.global.common.util.BusinessDay
import org.springframework.stereotype.Service
import java.time.LocalDate
import java.time.LocalDateTime

@Service
class BenchmarkService(
    private val dailyOrderStatisticRepository: DailyOrderStatisticRepository,
    private val workspaceTableRepository: WorkspaceTableRepository
) {
    /** 비교할 주점이 묶음마다 몇 곳인지. 날짜가 없으면 같은 날 영업한 주점은 뺀다. */
    fun getAvailability(workspace: Workspace, date: LocalDate?, now: LocalDateTime): BenchmarkAvailabilityDto {
        val target = targetOf(workspace)
        val days = findDays()

        return BenchmarkAvailabilityDto(
            listOfNotNull(
                date?.let { sameDay(days, target, it, now) },
                toDto(BenchmarkGrouping.similarTables(days, target, findMadeTableCounts(), BusinessDay.of(now))),
                toDto(BenchmarkGrouping.allTime(days, target))
            )
        )
    }

    /** 그 날짜가 든 시즌의 직전 두 시즌에 영업했고 테이블 수가 비슷한 주점. */
    fun getSimilarTables(workspace: Workspace, date: LocalDate): BenchmarkGroup =
        BenchmarkGrouping.similarTables(findDays(), targetOf(workspace), findMadeTableCounts(), date)

    fun getAllTime(workspace: Workspace): BenchmarkGroup = BenchmarkGrouping.allTime(findDays(), targetOf(workspace))

    private fun targetOf(workspace: Workspace) =
        BenchmarkTarget(workspace.id, workspace.owner.id, workspace.tableCount)

    private fun findDays(): List<BenchmarkDay> = dailyOrderStatisticRepository.findBenchmarkDays(MIN_ORDERS_PER_DAY)

    private fun findMadeTableCounts(): Map<Long, Int> =
        workspaceTableRepository.countByEachWorkspace().associate { it.workspaceId to it.tableCount.toInt() }

    private fun sameDay(
        days: List<BenchmarkDay>,
        target: BenchmarkTarget,
        date: LocalDate,
        now: LocalDateTime
    ): BenchmarkGroupDto {
        if (!isStatisticReady(date, now)) {
            return BenchmarkGroupDto(BenchmarkGroupCode.SAME_DAY, null, null, null, UnavailableReason.DAY_NOT_CLOSED)
        }
        return toDto(BenchmarkGrouping.sameDay(days, target, date))
    }

    // 영업일은 오전 9시에 끝나고 그날 통계는 9시 5분에 만든다(Scheduler). 만드는 동안 0곳으로 보이지 않게 9시 10분부터 센다
    private fun isStatisticReady(date: LocalDate, now: LocalDateTime): Boolean =
        date < BusinessDay.of(now.minusMinutes(STATISTIC_DELAY_MINUTES))

    private fun toDto(group: BenchmarkGroup) = BenchmarkGroupDto(
        group = group.code,
        workspaceCount = group.workspaceCount,
        tableCountFrom = group.tableCountFrom,
        tableCountTo = group.tableCountTo,
        unavailableReason = if (group.hasEnoughWorkspaces) null else UnavailableReason.NOT_ENOUGH_PEERS
    )

    companion object {
        private const val MIN_ORDERS_PER_DAY = 15
        private const val STATISTIC_DELAY_MINUTES = 10L
    }
}
