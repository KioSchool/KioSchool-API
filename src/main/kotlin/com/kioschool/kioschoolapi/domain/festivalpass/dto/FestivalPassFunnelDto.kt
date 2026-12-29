package com.kioschool.kioschoolapi.domain.festivalpass.dto

data class FestivalPassFunnelDto(
    val viewedWorkspaceCount: Int,
    val checkoutOpenedWorkspaceCount: Int,
    /** 패스 화면에 들어온 곳마다. 한 주점이 여러 곳으로 들어왔으면 곳마다 센다. */
    val bySource: Map<String, FunnelCountDto>
)

data class FunnelCountDto(
    val viewedWorkspaceCount: Int,
    val checkoutOpenedWorkspaceCount: Int
)
