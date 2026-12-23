package com.kioschool.kioschoolapi.domain.workspace.event

data class WorkspacePostpaidSettingChangedEvent(
    val workspaceId: Long,
    val before: Boolean,
    val after: Boolean
)
