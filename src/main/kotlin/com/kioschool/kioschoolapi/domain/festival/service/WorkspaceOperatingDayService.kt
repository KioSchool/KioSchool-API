package com.kioschool.kioschoolapi.domain.festival.service

import com.kioschool.kioschoolapi.domain.festival.entity.WorkspaceOperatingDay
import com.kioschool.kioschoolapi.domain.festival.repository.WorkspaceOperatingDayRepository
import com.kioschool.kioschoolapi.domain.workspace.entity.Workspace
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate

@Service
class WorkspaceOperatingDayService(
    private val workspaceOperatingDayRepository: WorkspaceOperatingDayRepository
) {
    fun getDates(workspaceId: Long): List<LocalDate> =
        workspaceOperatingDayRepository.findAllByWorkspaceIdOrderByOperatingDate(workspaceId)
            .map { it.operatingDate }

    /** 시작한 축제의 날짜는 그대로 두고, 나머지를 보낸 날짜로 바꾼다. */
    @Transactional
    fun replaceNotStarted(workspace: Workspace, dates: List<LocalDate>, today: LocalDate) {
        val saved = workspaceOperatingDayRepository.findAllByWorkspaceIdOrderByOperatingDate(workspace.id)
        val startedRuns = saved.map { it.operatingDate }.toConsecutiveRuns()
            .filter { it.first() <= today }
        val startedDates = startedRuns.flatten().toSet()
        // 이미 저장된 시작한 날은 다시 보내도 바뀌는 것이 없어 검사하지 않는다
        validate(dates.filterNot { it in startedDates }, startedRuns, today)

        val sentDates = dates.toSet()
        val savedDates = saved.map { it.operatingDate }.toSet()

        // 모두 지우고 다시 넣으면 Hibernate가 넣기를 먼저 해서 유일 조건에 걸리므로 바뀐 날만 건드린다
        val removed = saved.filter { it.operatingDate !in startedDates && it.operatingDate !in sentDates }
        val added = (sentDates - savedDates).sorted().map { WorkspaceOperatingDay(workspace, it) }

        if (removed.isNotEmpty()) workspaceOperatingDayRepository.deleteAllInBatch(removed)
        if (added.isNotEmpty()) workspaceOperatingDayRepository.saveAll(added)
    }

    private fun validate(dates: List<LocalDate>, startedRuns: List<List<LocalDate>>, today: LocalDate) {
        // 시작한 축제에 하루 차이로 맞닿는 날도 그 축제를 늘리는 것이라 막는다
        val touchesStarted = startedRuns.any { run ->
            val blocked = run.first().minusDays(1)..run.last().plusDays(1)
            dates.any { it in blocked }
        }
        if (touchesStarted) throw CustomException(ErrorCode.FESTIVAL_ALREADY_STARTED)

        val selectable = today..today.plusDays(MAX_DAYS_AHEAD)
        if (dates.any { it !in selectable } || dates.toConsecutiveRuns().any { it.size > MAX_RUN_DAYS }) {
            throw CustomException(ErrorCode.INVALID_OPERATING_DAYS)
        }
    }

    companion object {
        // 반년인 시즌의 첫날에도 마지막 날까지 고를 수 있어야 한다
        private const val MAX_DAYS_AHEAD = 184L
        private const val MAX_RUN_DAYS = 7
    }
}
