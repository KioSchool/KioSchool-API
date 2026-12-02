package com.kioschool.kioschoolapi.domain.account.service

import com.kioschool.kioschoolapi.domain.account.entity.Account
import com.kioschool.kioschoolapi.domain.account.entity.Bank
import com.kioschool.kioschoolapi.domain.account.repository.AccountRepository
import com.kioschool.kioschoolapi.domain.user.entity.User
import org.springframework.stereotype.Service

@Service
class AccountService(
    private val accountRepository: AccountRepository
) {
    fun createAccount(
        bank: Bank,
        accountNumber: String,
        accountHolder: String,
        accountHolderVerified: Boolean = true
    ): Account {
        return accountRepository.save(
            Account(
                bank = bank,
                accountNumber = accountNumber,
                accountHolder = accountHolder,
                accountHolderVerified = accountHolderVerified
            )
        )
    }

    fun deleteAccount(user: User) {
        val account = user.account ?: return
        user.account = null
        accountRepository.delete(account)
    }
}