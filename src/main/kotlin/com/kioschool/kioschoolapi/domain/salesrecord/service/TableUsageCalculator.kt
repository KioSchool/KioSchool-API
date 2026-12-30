package com.kioschool.kioschoolapi.domain.salesrecord.service

import com.kioschool.kioschoolapi.domain.changelog.entity.ChangeLog
import com.kioschool.kioschoolapi.domain.order.entity.Order
import com.kioschool.kioschoolapi.domain.salesrecord.dto.FullTablesDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.StayDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.TableSlotDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.TableUsageDto
import com.kioschool.kioschoolapi.domain.statistics.service.MIN_DURATION_COUNT
import com.kioschool.kioschoolapi.domain.statistics.service.TableUse
import com.kioschool.kioschoolapi.domain.statistics.service.medianMinutes
import com.kioschool.kioschoolapi.global.common.enums.UnavailableReason
import com.kioschool.kioschoolapi.global.common.util.BusinessDay
import com.kioschool.kioschoolapi.global.common.util.HalfHour
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

/** 하루 동안 테이블을 얼마나 썼는지 센다. */
object TableUsageCalculator {
    // 이보다 적게 쓴 때는 몰리는 시간으로 보지 않는다. 가장 많이 쓴 때에 견준 비율이다
    private const val PEAK_RATIO = 0.75

    // 사용 종료를 이만큼 눌러야 모두 찬 시간을 믿을 수 있다
    private const val MIN_ENDED_BY_HAND_RATIO = 0.8

    // 난 자리에 이 안에 다음 팀이 앉으면 다시 찬 것으로 본다. 다음 팀을 먼저 시작하고 앞 팀을 끝내는 일도 있다
    private val REFILL_BEFORE = Duration.ofMinutes(1)
    private val REFILL_AFTER = Duration.ofMinutes(15)

    /** orders는 그날의 취소 아닌 주문. */
    fun calculate(date: LocalDate, orders: List<Order>, tableCounts: TableCountHistory, now: LocalDateTime): TableUsageDto {
        val uses = TableUse.from(orders).filterNot { it.isGhost }
        // 테이블 수를 바꾼 기록이 없던 때에 줄인 주점은 그날 쓴 번호가 더 정확하다
        val maxTableNumber = if (date < ChangeLog.FIRST_FULL_DAY) uses.maxOfOrNull { it.tableNumber } ?: 0 else 0
        fun tableCountAt(dateTime: LocalDateTime) = maxOf(tableCounts.at(dateTime), maxTableNumber)

        val slots = countBySlot(uses, now)
        val maxUsedTables = slots.maxOfOrNull { it.usedTables } ?: 0
        val peakSlots = slots.filter { it.usedTables >= maxUsedTables * PEAK_RATIO }

        return TableUsageDto(
            date = date,
            tableCount = tableCountAt(BusinessDay.endOf(date).minusNanos(1)),
            slots = slots,
            maxUsedTables = maxUsedTables,
            peakFrom = peakSlots.firstOrNull()?.startAt,
            peakUntil = peakSlots.lastOrNull()?.startAt?.plusMinutes(HalfHour.MINUTES),
            stay = stayOf(uses),
            full = fullTablesOf(uses, tableCounts.changedAts, ::tableCountAt, now)
        )
    }

    private fun countBySlot(uses: List<TableUse>, now: LocalDateTime): List<TableSlotDto> {
        if (uses.isEmpty()) return emptyList()

        val lastStartAt = uses.maxOf { it.startAt }
        val lastUsedAt = uses.maxOf { it.usedUntil(now) }
        return generateSequence(HalfHour.startOf(uses.minOf { it.startAt })) { it.plusMinutes(HalfHour.MINUTES) }
            .takeWhile { it <= lastStartAt || it < lastUsedAt }
            .map { slot ->
                val slotEnd = slot.plusMinutes(HalfHour.MINUTES)
                // 앉자마자 마지막 주문을 하고 종료를 안 누른 이용은 길이가 0이라 앉은 칸에만 센다
                val used = uses.filter { it.startAt < slotEnd && (it.usedUntil(now) > slot || it.startAt >= slot) }
                TableSlotDto(slot, used.distinctBy { it.tableNumber }.size)
            }
            .toList()
    }

    private fun stayOf(uses: List<TableUse>): StayDto {
        val stays = uses.mapNotNull { it.stay }
        return when {
            uses.isEmpty() -> StayDto(null, 0, UnavailableReason.NO_ORDERS)
            stays.size < MIN_DURATION_COUNT -> StayDto(null, stays.size, UnavailableReason.SESSION_END_NOT_RECORDED)
            else -> StayDto(stays.medianMinutes(), stays.size, null)
        }
    }

    private fun fullTablesOf(
        uses: List<TableUse>,
        tableCountChangedAts: List<LocalDateTime>,
        tableCountAt: (LocalDateTime) -> Int,
        now: LocalDateTime
    ): FullTablesDto {
        if (uses.isEmpty()) return FullTablesDto(null, null, null, UnavailableReason.NO_ORDERS)
        val finished = uses.filterNot { it.isOngoing(now) }
        if (finished.count { it.endedByHandAt != null } < finished.size * MIN_ENDED_BY_HAND_RATIO) {
            return FullTablesDto(null, null, null, UnavailableReason.SESSION_END_NOT_RECORDED)
        }

        // 쓰는 테이블 수는 앉거나 일어날 때만, 모두 찼는지는 테이블 수를 바꿀 때도 달라진다
        val fullPeriods = (uses.flatMap { listOf(it.startAt, it.usedUntil(now)) } + tableCountChangedAts)
            .distinct().sorted()
            .zipWithNext()
            .filter { (from, _) ->
                val usedTables = uses.filter { it.startAt <= from && it.usedUntil(now) > from }.distinctBy { it.tableNumber }
                usedTables.size >= tableCountAt(from)
            }
        val fullUntils = fullPeriods.map { (_, until) -> until }.toSet()
        val freed = uses.filter { it.endedByHandAt in fullUntils }

        return FullTablesDto(
            minutes = fullPeriods.sumOf { (from, until) -> Duration.between(from, until).seconds }.div(60).toInt(),
            freedCount = freed.size,
            refilledCount = freed.count { use -> uses.any { it.refills(use) } },
            unavailableReason = null
        )
    }

    private fun TableUse.refills(before: TableUse): Boolean {
        val freedAt = before.endedByHandAt!!
        return this !== before && tableNumber == before.tableNumber &&
            startAt >= freedAt.minus(REFILL_BEFORE) && startAt <= freedAt.plus(REFILL_AFTER)
    }
}
