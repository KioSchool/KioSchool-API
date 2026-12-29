package com.kioschool.kioschoolapi.domain.festivalpass.property

import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.context.annotation.Configuration

@Configuration
@ConfigurationProperties(prefix = "kioschool.festival-pass")
class FestivalPassProperties {
    var account: Account = Account()

    /** 패스값을 받는 계좌. 값은 서버 환경 변수에만 둔다. */
    class Account {
        var bankName: String = ""
        var bankCode: String = ""
        var accountNumber: String = ""
        var accountHolder: String = ""

        fun isComplete() = listOf(bankName, bankCode, accountNumber, accountHolder).none { it.isBlank() }
    }
}
