package com.kioschool.kioschoolapi.domain.festivalpass.dto

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class IssueFreeFestivalPassRequestBody(
    val workspaceId: Long,
    @field:NotBlank
    @field:Size(max = 200)
    val reason: String
)
