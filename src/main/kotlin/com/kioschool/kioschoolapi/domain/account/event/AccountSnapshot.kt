package com.kioschool.kioschoolapi.domain.account.event

import com.kioschool.kioschoolapi.domain.account.entity.Account

// 손님 결제 화면에 뜨던 계좌를 change_log에 남기기 위한 값.
// 예금주명·전체 계좌번호·송금 링크(링크 안에 전체 번호가 있다)는 남기지 않는다.
data class AccountSnapshot(
    val bankName: String,
    val accountLast4: String,
    val tossOn: Boolean,
    val kakaoPayOn: Boolean
) {
    // 은행과 끝 4자리면 이전 계좌와 새 계좌를 가를 수 있다. [AUDIT] 로그의 accountLast4와 같은 기준이다.
    val masked: String
        get() = "$bankName ****$accountLast4"

    companion object {
        fun of(account: Account?): AccountSnapshot? = account?.let {
            AccountSnapshot(
                bankName = it.bank.name,
                accountLast4 = it.accountNumber.takeLast(4),
                tossOn = it.tossAccountUrl != null,
                kakaoPayOn = it.kakaoPayAccountUrl != null
            )
        }
    }
}
