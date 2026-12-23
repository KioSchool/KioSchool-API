package com.kioschool.kioschoolapi.domain.workspace.dto.request

import com.kioschool.kioschoolapi.global.common.interfaces.WorkspaceAware

class UpdatePostpaidSettingRequestBody(
    override val workspaceId: Long,
    val usePostpaid: Boolean,
) : WorkspaceAware
