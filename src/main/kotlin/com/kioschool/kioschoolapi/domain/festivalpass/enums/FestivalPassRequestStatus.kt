package com.kioschool.kioschoolapi.domain.festivalpass.enums

enum class FestivalPassRequestStatus {
    REQUESTED, DEPOSIT_NOT_FOUND, ISSUED, REVOKED, REFUNDED,

    /** 입금 없음으로 알린 뒤에도 돈이 들어오지 않아 닫은 요청. 다시 살 수 있다. */
    CANCELLED;

    companion object {
        /** 아직 처리가 끝나지 않은 상태. 사용자와 시즌마다 하나만 있다. */
        val OPEN = listOf(REQUESTED, DEPOSIT_NOT_FOUND)
    }
}
