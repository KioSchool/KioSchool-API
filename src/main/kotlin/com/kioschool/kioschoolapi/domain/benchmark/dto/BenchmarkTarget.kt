package com.kioschool.kioschoolapi.domain.benchmark.dto

/** 비교하는 우리 주점. tableCount는 지금 테이블 수. */
data class BenchmarkTarget(
    val workspaceId: Long,
    val ownerId: Long,
    val tableCount: Int
)
