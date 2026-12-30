package com.kioschool.kioschoolapi.domain.festival.service

import com.kioschool.kioschoolapi.domain.festival.dto.UpdateSettlementRequestBody
import com.kioschool.kioschoolapi.domain.festival.entity.FestivalSettlement
import com.kioschool.kioschoolapi.domain.festival.entity.FestivalSettlementItem
import com.kioschool.kioschoolapi.domain.festival.repository.FestivalSettlementRepository
import com.kioschool.kioschoolapi.domain.workspace.entity.Workspace
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate

@Service
class FestivalSettlementService(
    private val festivalSettlementRepository: FestivalSettlementRepository
) {
    fun find(workspaceId: Long, startDate: LocalDate): FestivalSettlement? =
        festivalSettlementRepository.findByWorkspaceIdAndFestivalStartDate(workspaceId, startDate)

    /** 보낸 내용으로 통째로 바꾼다. 그사이 다른 곳에서 저장했으면 409. */
    @Transactional
    fun replace(workspace: Workspace, startDate: LocalDate, body: UpdateSettlementRequestBody): FestivalSettlement {
        val settlement = festivalSettlementRepository.findForUpdate(workspace.id, startDate)
            ?: FestivalSettlement(workspace, startDate)
        if (settlement.version != body.version) throw CustomException(ErrorCode.SETTLEMENT_CONFLICT)

        settlement.reserveAmount = body.reserveAmount
        settlement.memberCount = body.memberCount
        settlement.memo = body.memo
        settlement.version++
        settlement.items.clear()
        body.items.forEachIndexed { index, item ->
            settlement.items.add(
                FestivalSettlementItem(settlement, item.kind, item.name, item.unitPrice, item.quantity, index)
            )
        }
        return festivalSettlementRepository.saveAndFlush(settlement)
    }
}
