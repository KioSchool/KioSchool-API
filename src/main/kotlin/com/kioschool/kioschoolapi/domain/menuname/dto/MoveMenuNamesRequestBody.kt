package com.kioschool.kioschoolapi.domain.menuname.dto

import jakarta.validation.constraints.Size

data class MoveMenuNamesRequestBody(
    @field:Size(min = 1, max = 100)
    val names: List<String>,
    val menuGroupId: Long
)
