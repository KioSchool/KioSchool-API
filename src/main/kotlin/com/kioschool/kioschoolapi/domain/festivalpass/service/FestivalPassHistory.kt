package com.kioschool.kioschoolapi.domain.festivalpass.service

import com.kioschool.kioschoolapi.domain.festivalpass.dto.FestivalPassHistoryDto
import com.kioschool.kioschoolapi.domain.festivalpass.dto.FestivalPassHistoryRowDto
import com.kioschool.kioschoolapi.domain.festivalpass.dto.FestivalPassWorkspaceDto
import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPass
import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPassRequest
import com.kioschool.kioschoolapi.domain.festivalpass.enums.FestivalPassHistoryStatus
import com.kioschool.kioschoolapi.domain.festivalpass.enums.FestivalPassRequestStatus
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest

/** 처리한 입금 요청과 무료 발급을 처리한 순서로 합친 지난 기록. */
object FestivalPassHistory {
    // K207처럼 ID를 가리키는 검색어는 일부만 맞는 이름(K1207, K2070)까지 나오면 안 된다
    private val ID_LIKE = Regex("[Kk]?\\d+")

    fun build(
        requests: List<FestivalPassRequest>,
        passes: List<FestivalPass>,
        status: FestivalPassHistoryStatus?,
        keyword: String?,
        page: Int,
        size: Int
    ): FestivalPassHistoryDto {
        // 연관의 id만 읽어 요청을 줄마다 다시 읽지 않는다
        val passIds = passes.mapNotNull { pass -> pass.request?.id?.let { it to pass.id } }.toMap()
        val rows = requests
            .filter { it.status != FestivalPassRequestStatus.REQUESTED }
            .map { rowOf(it, passIds[it.id]) } +
            passes.filter { it.request == null }.map { rowOf(it) }

        val matched = filterByKeyword(rows, keyword?.trim().orEmpty())
        val counts = FestivalPassHistoryStatus.values().associateWith { each -> matched.count { it.status == each } }
        val selected = matched
            .filter { status == null || it.status == status }
            .sortedByDescending { it.handledAt }

        val pageable = PageRequest.of(page, size)
        val content = selected.drop(minOf(pageable.offset, selected.size.toLong()).toInt()).take(size)

        return FestivalPassHistoryDto(counts, PageImpl(content, pageable, selected.size.toLong()))
    }

    private fun filterByKeyword(
        rows: List<FestivalPassHistoryRowDto>,
        keyword: String
    ): List<FestivalPassHistoryRowDto> {
        if (keyword.isEmpty()) return rows

        val exactName = ID_LIKE.matches(keyword)
        // 무료 발급에는 입금자 이름이 없어서 K490도 주점 ID로 찾아야 나온다
        val workspaceId = if (exactName) keyword.trimStart('K', 'k').toLongOrNull() else null

        return rows.filter { row ->
            row.workspace.name.contains(keyword, ignoreCase = true) ||
                row.workspace.id == workspaceId ||
                listOfNotNull(row.depositorName, row.reportedDepositorName, row.bankDepositorName).any {
                    if (exactName) it.equals(keyword, ignoreCase = true)
                    else it.contains(keyword, ignoreCase = true)
                }
        }
    }

    private fun rowOf(request: FestivalPassRequest, passId: Long?) = FestivalPassHistoryRowDto(
        requestId = request.id,
        passId = passId,
        season = request.season.code,
        workspace = FestivalPassWorkspaceDto(request.workspaceId, request.workspaceName),
        ownerName = request.user.name,
        amount = request.amount,
        depositorName = request.depositorName,
        reportedDepositorName = request.reportedDepositorName,
        bankDepositorName = request.bankDepositorName,
        requestedAt = request.requestedAt,
        status = when (request.status) {
            FestivalPassRequestStatus.ISSUED -> FestivalPassHistoryStatus.ISSUED
            FestivalPassRequestStatus.DEPOSIT_NOT_FOUND -> FestivalPassHistoryStatus.DEPOSIT_NOT_FOUND
            FestivalPassRequestStatus.REFUNDED -> FestivalPassHistoryStatus.REFUNDED
            FestivalPassRequestStatus.REVOKED -> FestivalPassHistoryStatus.REVOKED
            FestivalPassRequestStatus.CANCELLED -> FestivalPassHistoryStatus.CANCELLED
            FestivalPassRequestStatus.REQUESTED -> error("확인 중인 요청은 지난 기록이 아니다")
        },
        handledAt = request.handledAt!!,
        handledBy = request.handledBy!!,
        reason = request.handledReason
    )

    private fun rowOf(pass: FestivalPass): FestivalPassHistoryRowDto {
        val revokedAt = pass.revokedAt

        return FestivalPassHistoryRowDto(
            requestId = null,
            passId = pass.id,
            season = pass.season.code,
            workspace = FestivalPassWorkspaceDto(pass.workspaceId, pass.workspaceName),
            ownerName = pass.user.name,
            amount = 0,
            depositorName = null,
            reportedDepositorName = null,
            bankDepositorName = null,
            requestedAt = null,
            status = if (revokedAt == null) FestivalPassHistoryStatus.ISSUED_FREE else FestivalPassHistoryStatus.REVOKED,
            handledAt = revokedAt ?: pass.issuedAt,
            handledBy = if (revokedAt == null) pass.issuedBy else pass.revokedBy!!,
            reason = if (revokedAt == null) pass.issuedReason else pass.revokedReason
        )
    }
}
