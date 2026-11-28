package com.kioschool.kioschoolapi.domain.workspace.event

data class WorkspaceOrderSettingChangedEvent(
    val workspaceId: Long,
    val before: OrderSettingSnapshot,
    val after: OrderSettingSnapshot
)
