package com.kioschool.kioschoolapi.domain.festivalpass.dto

import com.kioschool.kioschoolapi.global.common.interfaces.WorkspaceAware
import jakarta.validation.constraints.AssertTrue
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class CreateFestivalPassRequestBody(
    override val workspaceId: Long,
    @field:NotBlank
    @field:Size(max = 30)
    val source: String,
    @field:AssertTrue(message = "환불 규정에 동의해야 합니다.")
    val refundPolicyAgreed: Boolean
) : WorkspaceAware
