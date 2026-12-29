package com.kioschool.kioschoolapi.domain.festivalpass.enums

enum class FestivalPassRequestStatus {
    REQUESTED, DEPOSIT_NOT_FOUND, ISSUED, REVOKED, REFUNDED;

    companion object {
        /** 아직 처리가 끝나지 않은 상태. 사용자와 시즌마다 하나만 있다. */
        val OPEN = listOf(REQUESTED, DEPOSIT_NOT_FOUND)
    }
}
