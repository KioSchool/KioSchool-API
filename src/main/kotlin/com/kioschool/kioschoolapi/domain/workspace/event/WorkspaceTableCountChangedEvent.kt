package com.kioschool.kioschoolapi.domain.workspace.event

data class WorkspaceTableCountChangedEvent(
    val workspaceId: Long,
    val before: Int,
    val after: Int
)
