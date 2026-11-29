package com.kioschool.kioschoolapi.domain.workspace.event

data class OrderSettingSnapshot(
    val useTimeLimit: Boolean,
    val timeLimitMinutes: Long
)
