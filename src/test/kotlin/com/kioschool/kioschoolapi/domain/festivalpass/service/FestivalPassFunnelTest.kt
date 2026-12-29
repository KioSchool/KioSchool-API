package com.kioschool.kioschoolapi.domain.festivalpass.service

import com.kioschool.kioschoolapi.domain.festivalpass.dto.FestivalPassFunnelDto
import com.kioschool.kioschoolapi.domain.festivalpass.dto.FestivalPassVisit
import com.kioschool.kioschoolapi.domain.festivalpass.dto.FunnelCountDto
import com.kioschool.kioschoolapi.domain.festivalpass.enums.FestivalPassRequestStatus
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe

class FestivalPassFunnelTest : DescribeSpec({
    fun viewed(workspaceId: Long, source: String?) = FestivalPassVisit(workspaceId, source, checkoutOpened = false)
    fun opened(workspaceId: Long, source: String?) = FestivalPassVisit(workspaceId, source, checkoutOpened = true)

    it("본 주점과 사기를 누른 주점을 한 곳씩, 들어온 화면마다도 센다") {
        FestivalPassFunnel.calculate(
            listOf(
                viewed(1, "products_bar"), viewed(1, "statistics_bar"), viewed(2, "products_bar"),
                opened(1, "statistics_bar")
            ),
            emptyList()
        ) shouldBe FestivalPassFunnelDto(
            2, 1, mapOf("products_bar" to FunnelCountDto(2, 0), "statistics_bar" to FunnelCountDto(1, 1))
        )
    }

    it("GA에 없어도 입금 요청이 있으면 화면을 보고 사기를 누른 것으로 센다") {
        val request = fixtureRequest(1, FestivalPassRequestStatus.REFUNDED, workspaceId = 7, source = "mail")

        FestivalPassFunnel.calculate(listOf(viewed(7, "side_nav"), viewed(8, "side_nav")), listOf(request)) shouldBe
            FestivalPassFunnelDto(2, 1, mapOf("side_nav" to FunnelCountDto(2, 0), "mail" to FunnelCountDto(1, 1)))
    }

    it("사기를 눌렀으면 화면도 본 것이다. 어느 화면인지 모르면 전체에만 센다") {
        FestivalPassFunnel.calculate(listOf(opened(3, null)), emptyList()) shouldBe
            FestivalPassFunnelDto(1, 1, emptyMap())
    }
})
