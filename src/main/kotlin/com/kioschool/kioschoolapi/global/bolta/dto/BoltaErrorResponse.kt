package com.kioschool.kioschoolapi.global.bolta.dto

/**
 * 실패하면 4xx·5xx와 함께 이 본문이 온다. 인증 실패(401)는 본문이 없다.
 */
class BoltaErrorResponse(
    val code: String?,
    val message: String?
)
