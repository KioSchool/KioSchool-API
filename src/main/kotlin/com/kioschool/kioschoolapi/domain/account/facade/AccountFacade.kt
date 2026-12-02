package com.kioschool.kioschoolapi.domain.account.facade

import com.kioschool.kioschoolapi.domain.account.dto.common.AccountConnectionStatusDto
import com.kioschool.kioschoolapi.domain.account.dto.common.BankDto
import com.kioschool.kioschoolapi.domain.account.event.AccountChangedEvent
import com.kioschool.kioschoolapi.domain.account.event.AccountSnapshot
import com.kioschool.kioschoolapi.domain.account.service.AccountService
import com.kioschool.kioschoolapi.domain.account.service.BankService
import com.kioschool.kioschoolapi.domain.user.dto.common.UserDto
import com.kioschool.kioschoolapi.domain.user.entity.User
import com.kioschool.kioschoolapi.domain.user.repository.UserRepository
import com.kioschool.kioschoolapi.domain.user.service.UserService
import com.kioschool.kioschoolapi.domain.workspace.service.WorkspaceService
import com.kioschool.kioschoolapi.global.bolta.service.BoltaService
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import com.kioschool.kioschoolapi.global.kakaopay.service.KakaoPayService
import com.kioschool.kioschoolapi.global.portone.service.PortoneService
import com.kioschool.kioschoolapi.global.toss.service.TossService
import org.slf4j.LoggerFactory
import org.springframework.context.ApplicationEventPublisher
import org.springframework.data.domain.Page
import org.springframework.stereotype.Component

@Component
class AccountFacade(
    private val bankService: BankService,
    private val accountService: AccountService,
    private val userService: UserService,
    private val userRepository: UserRepository,
    private val portoneService: PortoneService,
    private val boltaService: BoltaService,
    private val tossService: TossService,
    private val kakaoPayService: KakaoPayService,
    private val workspaceService: WorkspaceService,
    private val eventPublisher: ApplicationEventPublisher
) {
    private val log = LoggerFactory.getLogger(javaClass)

    fun getBanks(name: String?, page: Int, size: Int): Page<BankDto> {
        return bankService.getBanks(name, page, size).map { BankDto.of(it) }
    }

    fun getAllBanks(): List<BankDto> {
        return bankService.getAllBanks().map { BankDto.of(it) }
    }

    fun addBank(name: String, code: String): BankDto {
        val bank = bankService.addBank(name, code)
        log.info("[AUDIT] action=ADD_BANK bankId={} name={} code={}", bank.id, bank.name, bank.code)
        return BankDto.of(bank)
    }

    fun updateBankTossName(id: Long, tossName: String): BankDto {
        val bank = bankService.updateTossName(id, tossName)
        log.info("[AUDIT] action=UPDATE_BANK_TOSS_NAME bankId={} tossName={}", id, tossName)
        return BankDto.of(bank)
    }

    fun deleteBankTossName(id: Long): BankDto {
        val bank = bankService.deleteTossName(id)
        log.info("[AUDIT] action=DELETE_BANK_TOSS_NAME bankId={}", id)
        return BankDto.of(bank)
    }

    fun deleteBank(id: Long): BankDto {
        val bank = bankService.deleteBank(id)
        log.info("[AUDIT] action=DELETE_BANK bankId={} name={} code={}", id, bank.name, bank.code)
        return BankDto.of(bank)
    }

    fun registerAccount(
        username: String,
        bankId: Long,
        accountNumber: String,
        accountHolderInput: String? = null
    ): UserDto {
        // 카카오페이 송금 링크는 하이픈이 있으면 열리지 않으므로 숫자만 저장한다.
        val digits = accountNumber.filter { it.isDigit() }
        val bank = bankService.getBank(bankId)
        // 조회가 막히면(키를 비우면 포함) 운영진이 직접 적은 이름을 확인 안 됨으로 저장한다.
        val lookedUpHolder = lookupAccountHolder(bank.code, digits)
        val holderVerified = lookedUpHolder != null
        val accountHolder = lookedUpHolder ?: manualAccountHolder(accountHolderInput)

        val user = userService.getUser(username)
        val before = AccountSnapshot.of(user.account)
        // 처음 등록하면 토스·카카오페이를 둘 다 켠다. 계좌를 바꾸면 계좌 행이 새로 생기므로,
        // 이전 계좌에서 켜 둔 방법만 새 계좌로 다시 만들고 꺼 둔 방법은 꺼진 채로 둔다.
        val previous = user.account
        val tossOn = previous == null || previous.tossAccountUrl != null
        val kakaoPayOn = previous == null || previous.kakaoPayAccountUrl != null
        val account = accountService.createAccount(bank, digits, accountHolder, holderVerified)
        if (tossOn) {
            account.tossAccountUrl = tossService.generateTossAccountUrl(bank.code, digits)
        }
        if (kakaoPayOn) {
            account.kakaoPayAccountUrl = kakaoPayService.generateKakaoPayAccountUrl(bank.code, digits)
        }
        user.account = account
        val saved = userService.saveUser(user)
        publishAccountChanged(user, before)
        log.info(
            "[AUDIT] action=REGISTER_ACCOUNT loginId={} bankId={} accountLast4={} toss={} kakaoPay={} holderVerified={}",
            username,
            bankId,
            digits.takeLast(4),
            tossOn,
            kakaoPayOn,
            holderVerified
        )
        return UserDto.of(saved)
    }

    fun registerTossAccount(username: String, accountUrl: String): UserDto {
        val user = userService.getUser(username)
        tossService.validateAccountUrl(user, accountUrl)
        val before = AccountSnapshot.of(user.account)
        user.account?.tossAccountUrl = tossService.removeAmountQueryFromAccountUrl(accountUrl)

        val bank = user.account?.bank
        if (bank != null) {
            tossService.extractBankNameFromUrl(accountUrl)
                ?.let { bankService.fillTossNameIfAbsent(bank, it) }
        }

        val saved = userService.saveUser(user)
        publishAccountChanged(user, before)
        // validateAccountUrl이 링크의 계좌번호를 등록 계좌와 맞춰 보므로 등록 계좌 끝자리를 남긴다.
        log.info(
            "[AUDIT] action=REGISTER_TOSS_ACCOUNT loginId={} accountLast4={}",
            username,
            user.account?.accountNumber?.takeLast(4)
        )
        return UserDto.of(saved)
    }

    fun registerTossAccountAuto(username: String): UserDto {
        val user = userService.getUser(username)
        val account = user.account ?: throw CustomException(ErrorCode.ACCOUNT_NOT_REGISTERED)
        val before = AccountSnapshot.of(account)
        account.tossAccountUrl = tossService.generateTossAccountUrl(account.bank.code, account.accountNumber)
        val saved = userService.saveUser(user)
        publishAccountChanged(user, before)
        log.info(
            "[AUDIT] action=REGISTER_TOSS_ACCOUNT_AUTO loginId={} accountLast4={}",
            username,
            account.accountNumber.takeLast(4)
        )
        return UserDto.of(saved)
    }

    fun deleteAccount(username: String): UserDto {
        val user = userService.getUser(username)
        val accountLast4 = user.account?.accountNumber?.takeLast(4)
        val before = AccountSnapshot.of(user.account)
        accountService.deleteAccount(user)
        val saved = userService.saveUser(user)
        publishAccountChanged(user, before)
        log.info("[AUDIT] action=DELETE_ACCOUNT loginId={} accountLast4={}", username, accountLast4)
        return UserDto.of(saved)
    }

    fun deleteTossAccount(username: String): UserDto {
        val user = userService.getUser(username)
        val before = AccountSnapshot.of(user.account)
        user.account?.tossAccountUrl = null
        val saved = userService.saveUser(user)
        publishAccountChanged(user, before)
        log.info("[AUDIT] action=DELETE_TOSS_ACCOUNT loginId={}", username)
        return UserDto.of(saved)
    }

    fun registerKakaoPayAccount(username: String): UserDto {
        val user = userService.getUser(username)
        val account = user.account ?: throw CustomException(ErrorCode.ACCOUNT_NOT_REGISTERED)
        val before = AccountSnapshot.of(account)
        account.kakaoPayAccountUrl =
            kakaoPayService.generateKakaoPayAccountUrl(account.bank.code, account.accountNumber)
        val saved = userService.saveUser(user)
        publishAccountChanged(user, before)
        log.info(
            "[AUDIT] action=REGISTER_KAKAOPAY_ACCOUNT loginId={} accountLast4={}",
            username,
            account.accountNumber.takeLast(4)
        )
        return UserDto.of(saved)
    }

    fun deleteKakaoPayAccount(username: String): UserDto {
        val user = userService.getUser(username)
        val before = AccountSnapshot.of(user.account)
        user.account?.kakaoPayAccountUrl = null
        val saved = userService.saveUser(user)
        publishAccountChanged(user, before)
        log.info("[AUDIT] action=DELETE_KAKAOPAY_ACCOUNT loginId={}", username)
        return UserDto.of(saved)
    }

    fun getAccountConnectionStatus(): AccountConnectionStatusDto {
        val total = userRepository.count()
        val withAccount = userRepository.countUsersWithAccount()
        val withoutAccount = userRepository.countUsersWithoutAccount()
        val withToss = userRepository.countUsersWithTossAccount()
        val rate = if (total > 0) withAccount.toDouble() / total else 0.0
        val tossRateOfTotal = if (total > 0) withToss.toDouble() / total else 0.0
        val tossRateOfAccount = if (withAccount > 0) withToss.toDouble() / withAccount else 0.0

        return AccountConnectionStatusDto(
            totalUsers = total,
            usersWithAccount = withAccount,
            usersWithoutAccount = withoutAccount,
            connectionRate = rate,
            usersWithToss = withToss,
            tossRateOfTotal = tossRateOfTotal,
            tossRateOfAccount = tossRateOfAccount
        )
    }

    // 조회가 막혀 있으면 null. 계좌번호가 틀린 경우는 그대로 던져 직접 입력으로 넘어가지 않게 한다.
    private fun lookupAccountHolder(bankCode: String, accountNumber: String): String? {
        return try {
            when {
                boltaService.isEnabled() -> boltaService.getAccountHolder(bankCode, accountNumber)
                portoneService.isEnabled() -> portoneService.getAccountHolder(bankCode, accountNumber)
                else -> null
            }
        } catch (e: CustomException) {
            if (e.errorCode != ErrorCode.ACCOUNT_HOLDER_LOOKUP_UNAVAILABLE) throw e
            null
        }
    }

    private fun manualAccountHolder(input: String?): String {
        val accountHolder = input?.trim()
        if (accountHolder.isNullOrBlank()) throw CustomException(ErrorCode.ACCOUNT_HOLDER_LOOKUP_UNAVAILABLE)
        if (accountHolder.length > MAX_MANUAL_ACCOUNT_HOLDER_LENGTH) throw CustomException(ErrorCode.INVALID_INPUT)
        return accountHolder
    }

    // 손님 결제 화면에 뜨는 계좌·송금 수단이 바뀌면 그 사용자가 주인인 주점마다 change_log에 남긴다.
    // 값이 그대로면(이미 꺼진 토스를 다시 끄는 등) 주점 조회도 하지 않는다.
    private fun publishAccountChanged(user: User, before: AccountSnapshot?) {
        val after = AccountSnapshot.of(user.account)
        if (before == after) return
        eventPublisher.publishEvent(AccountChangedEvent(workspaceService.getOwnedWorkspaceIds(user), before, after))
    }
}

private const val MAX_MANUAL_ACCOUNT_HOLDER_LENGTH = 30
