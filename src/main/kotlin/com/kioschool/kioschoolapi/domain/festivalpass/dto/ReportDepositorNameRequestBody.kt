package com.kioschool.kioschoolapi.domain.festivalpass.dto

import com.kioschool.kioschoolapi.global.common.interfaces.WorkspaceAware
import com.kioschool.kioschoolapi.global.logging.annotation.LogMasked
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class ReportDepositorNameRequestBody(
    override val workspaceId: Long,
    @field:NotBlank
    @field:Size(max = 50)
    @field:LogMasked
    val reportedDepositorName: String
) : WorkspaceAware
