package com.kioschool.kioschoolapi.domain.festivalpass.service

import com.kioschool.kioschoolapi.domain.festivalpass.dto.FestivalPassFunnelDto
import com.kioschool.kioschoolapi.domain.festivalpass.dto.FestivalPassVisit
import com.kioschool.kioschoolapi.domain.festivalpass.dto.FunnelCountDto
import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPassRequest

/** 패스 화면을 본 주점과 사기를 누른 주점을 센다. */
object FestivalPassFunnel {
    /** GA는 1% 남짓 놓치므로, 입금을 요청한 주점은 화면을 보고 사기를 누른 것으로 채운다. */
    fun calculate(visits: List<FestivalPassVisit>, requests: List<FestivalPassRequest>): FestivalPassFunnelDto {
        val all = visits + requests.map { FestivalPassVisit(it.workspaceId, it.source, checkoutOpened = true) }
        val total = count(all)

        return FestivalPassFunnelDto(
            viewedWorkspaceCount = total.viewedWorkspaceCount,
            checkoutOpenedWorkspaceCount = total.checkoutOpenedWorkspaceCount,
            bySource = all.filter { it.source != null }.groupBy { it.source!! }.mapValues { (_, visits) -> count(visits) }
        )
    }

    private fun count(visits: List<FestivalPassVisit>) = FunnelCountDto(
        viewedWorkspaceCount = visits.distinctBy { it.workspaceId }.size,
        checkoutOpenedWorkspaceCount = visits.filter { it.checkoutOpened }.distinctBy { it.workspaceId }.size
    )
}
