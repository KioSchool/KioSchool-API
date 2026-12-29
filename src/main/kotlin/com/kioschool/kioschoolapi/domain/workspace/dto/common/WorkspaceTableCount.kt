package com.kioschool.kioschoolapi.domain.workspace.dto.common

/** 주점이 지금까지 만든 테이블 수. 테이블을 줄여도 만들어 둔 테이블은 남으므로 workspace.tableCount보다 클 수 있다. */
data class WorkspaceTableCount(
    val workspaceId: Long,
    val tableCount: Long
)
