package com.kioschool.kioschoolapi.domain.menuname.dto

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class MenuGroupRequestBody(
    @field:NotBlank
    @field:Size(max = 20)
    val label: String
)
