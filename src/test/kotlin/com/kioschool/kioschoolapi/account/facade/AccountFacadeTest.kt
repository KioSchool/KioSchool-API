package com.kioschool.kioschoolapi.account.facade

import com.kioschool.kioschoolapi.domain.account.entity.Account
import com.kioschool.kioschoolapi.domain.account.entity.Bank
import com.kioschool.kioschoolapi.domain.account.event.AccountChangedEvent
import com.kioschool.kioschoolapi.domain.account.event.AccountSnapshot
import com.kioschool.kioschoolapi.domain.account.facade.AccountFacade
import com.kioschool.kioschoolapi.domain.account.service.AccountService
import com.kioschool.kioschoolapi.domain.account.service.BankService
import com.kioschool.kioschoolapi.domain.user.entity.User
import com.kioschool.kioschoolapi.domain.user.repository.UserRepository
import com.kioschool.kioschoolapi.domain.user.service.UserService
import com.kioschool.kioschoolapi.domain.workspace.service.WorkspaceService
import com.kioschool.kioschoolapi.factory.SampleEntity
import com.kioschool.kioschoolapi.global.bolta.service.BoltaService
import com.kioschool.kioschoolapi.global.common.enums.UserRole
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import com.kioschool.kioschoolapi.global.kakaopay.service.KakaoPayService
import com.kioschool.kioschoolapi.global.portone.service.PortoneService
import com.kioschool.kioschoolapi.global.toss.service.TossService
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.mockk.*
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.assertThrows
import org.springframework.context.ApplicationEventPublisher
import org.springframework.data.domain.PageImpl

class AccountFacadeTest : DescribeSpec({
    val bankService = mockk<BankService>()
    val accountService = mockk<AccountService>()
    val userService = mockk<UserService>()
    val userRepository = mockk<UserRepository>()
    val portoneService = mockk<PortoneService>()
    val boltaService = mockk<BoltaService>()
    val tossService = mockk<TossService>()
    val kakaoPayService = KakaoPayService()
    val workspaceService = mockk<WorkspaceService>()
    val eventPublisher = mockk<ApplicationEventPublisher>(relaxed = true)

    val sut = AccountFacade(
        bankService,
        accountService,
        userService,
        userRepository,
        portoneService,
        boltaService,
        tossService,
        kakaoPayService,
        workspaceService,
        eventPublisher
    )

    beforeTest {
        mockkObject(bankService)
        mockkObject(accountService)
        mockkObject(userService)
        mockkObject(userRepository)
        mockkObject(portoneService)
        mockkObject(boltaService)
        // 볼타 키가 없는 지금 운영 상태(PortOne 조회)를 기본으로 둔다. 볼타 전환은 따로 본다.
        every { boltaService.isEnabled() } returns false
        every { portoneService.isEnabled() } returns true
        mockkObject(tossService)
        every { workspaceService.getOwnedWorkspaceIds(any()) } returns emptyList()
        // 링크 문자열은 진짜 TossService로 만든다. 특정 값을 보는 테스트는 따로 덮어쓴다.
        every { tossService.generateTossAccountUrl(any(), any()) } answers {
            TossService().generateTossAccountUrl(firstArg(), secondArg())
        }
    }

    afterTest {
        clearAllMocks()
    }

    describe("getBanks") {
        it("should call bankService.getBanks") {
            val name = "name"
            val page = 1
            val size = 10

            every {
                bankService.getBanks(
                    name,
                    page,
                    size
                )
            } returns PageImpl(emptyList())

            sut.getBanks(name, page, size)

            verify { bankService.getBanks(name, page, size) }
        }
    }

    describe("getAllBanks") {
        it("should call bankService.getAllBanks") {
            every {
                bankService.getAllBanks()
            } returns emptyList()

            sut.getAllBanks()

            verify { bankService.getAllBanks() }
        }
    }

    describe("addBank") {
        it("should call bankService.addBank") {
            val name = "name"
            val code = "code"

            every {
                bankService.addBank(
                    name,
                    code
                )
            } returns SampleEntity.bank

            val result = sut.addBank(name, code)

            assert(result.name == SampleEntity.bank.name)
            assert(result.code == SampleEntity.bank.code)

            verify { bankService.addBank(name, code) }
        }
    }

    describe("deleteBank") {
        it("should call bankService.deleteBank") {
            val id = 1L

            every { bankService.deleteBank(id) } returns SampleEntity.bank

            val result = sut.deleteBank(id)

            assert(result.name == SampleEntity.bank.name)
            assert(result.code == SampleEntity.bank.code)

            verify { bankService.deleteBank(id) }
        }
    }

    describe("registerAccount") {
        it("PortOne 조회값을 예금주명으로 저장한다") {
            val username = "username"
            val bankId = 1L
            val accountNumber = "1234567890"
            val realAccountHolder = "박지인(모임통장)"

            every { bankService.getBank(bankId) } returns SampleEntity.bank
            every {
                portoneService.getAccountHolder(SampleEntity.bank.code, accountNumber)
            } returns realAccountHolder
            every { userService.getUser(username) } returns SampleEntity.user
            every {
                accountService.createAccount(
                    SampleEntity.bank,
                    accountNumber,
                    realAccountHolder
                )
            } returns SampleEntity.account
            every { userService.saveUser(any()) } returns SampleEntity.user.apply {
                this.account = SampleEntity.account
            }

            val result = sut.registerAccount(username, bankId, accountNumber)

            assert(result.name == SampleEntity.user.name)
            assert(result.account?.accountNumber == SampleEntity.account.accountNumber)

            verify { bankService.getBank(bankId) }
            verify { portoneService.getAccountHolder(SampleEntity.bank.code, accountNumber) }
            verify { userService.getUser(username) }
            verify {
                accountService.createAccount(
                    SampleEntity.bank,
                    accountNumber,
                    realAccountHolder
                )
            }
            verify { userService.saveUser(any()) }
        }

        it("PortOne 조회에 실패하면 계좌를 저장하지 않는다") {
            val username = "username"
            val bankId = 1L
            val accountNumber = "1234567890"

            every { bankService.getBank(bankId) } returns SampleEntity.bank
            every {
                portoneService.getAccountHolder(SampleEntity.bank.code, accountNumber)
            } throws CustomException(ErrorCode.ACCOUNT_HOLDER_NOT_FOUND)

            val ex = assertThrows<CustomException> {
                sut.registerAccount(username, bankId, accountNumber)
            }
            assertEquals(ErrorCode.ACCOUNT_HOLDER_NOT_FOUND, ex.errorCode)

            verify { bankService.getBank(bankId) }
            verify { portoneService.getAccountHolder(SampleEntity.bank.code, accountNumber) }
            verify(exactly = 0) { userService.getUser(username) }
            verify(exactly = 0) { accountService.createAccount(any(), any(), any(), any()) }
            verify(exactly = 0) { userService.saveUser(any()) }
        }

        it("볼타 키가 있으면 볼타 조회값을 저장하고 PortOne은 부르지 않는다") {
            val username = "username"
            val bankId = 1L
            val accountNumber = "1234567890"

            every { boltaService.isEnabled() } returns true
            every { bankService.getBank(bankId) } returns SampleEntity.bank
            every { boltaService.getAccountHolder(SampleEntity.bank.code, accountNumber) } returns "홍길동"
            every { userService.getUser(username) } returns SampleEntity.user
            every {
                accountService.createAccount(SampleEntity.bank, accountNumber, "홍길동")
            } returns SampleEntity.account
            every { userService.saveUser(any()) } returns SampleEntity.user

            sut.registerAccount(username, bankId, accountNumber)

            verify { accountService.createAccount(SampleEntity.bank, accountNumber, "홍길동") }
            verify(exactly = 0) { portoneService.getAccountHolder(any(), any()) }
        }

        it("볼타 조회에 실패하면 PortOne으로 넘어가지 않고 계좌를 저장하지 않는다") {
            val username = "username"
            val bankId = 1L
            val accountNumber = "1234567890"

            every { boltaService.isEnabled() } returns true
            every { bankService.getBank(bankId) } returns SampleEntity.bank
            every {
                boltaService.getAccountHolder(SampleEntity.bank.code, accountNumber)
            } throws CustomException(ErrorCode.ACCOUNT_HOLDER_NOT_FOUND)

            val ex = assertThrows<CustomException> {
                sut.registerAccount(username, bankId, accountNumber)
            }
            assertEquals(ErrorCode.ACCOUNT_HOLDER_NOT_FOUND, ex.errorCode)

            verify(exactly = 0) { portoneService.getAccountHolder(any(), any()) }
            verify(exactly = 0) { accountService.createAccount(any(), any(), any(), any()) }
        }
    }

    describe("registerAccount · 조회가 막혔을 때") {
        val username = "username"
        val bankId = 1L
        val accountNumber = "1234567890"
        val bank = SampleEntity.bank

        beforeTest {
            every { bankService.getBank(bankId) } returns bank
            every { userService.getUser(username) } returns SampleEntity.user
            every { userService.saveUser(any()) } returns SampleEntity.user
            every { accountService.createAccount(any(), any(), any(), any()) } returns SampleEntity.account
        }

        fun stubPortoneFailure(errorCode: ErrorCode) {
            every { portoneService.getAccountHolder(bank.code, accountNumber) } throws CustomException(errorCode)
        }

        fun assertRejected(errorCode: ErrorCode, input: String?) {
            val ex = assertThrows<CustomException> { sut.registerAccount(username, bankId, accountNumber, input) }
            ex.errorCode shouldBe errorCode
            verify(exactly = 0) { accountService.createAccount(any(), any(), any(), any()) }
            verify(exactly = 0) { userService.saveUser(any()) }
        }

        it("조회 불가인데 입력이 없으면 ACCOUNT_HOLDER_LOOKUP_UNAVAILABLE을 던지고 저장하지 않는다") {
            stubPortoneFailure(ErrorCode.ACCOUNT_HOLDER_LOOKUP_UNAVAILABLE)

            assertRejected(ErrorCode.ACCOUNT_HOLDER_LOOKUP_UNAVAILABLE, null)
        }

        it("조회 불가면 입력한 이름을 앞뒤 공백 없이 확인 안 됨으로 저장한다") {
            stubPortoneFailure(ErrorCode.ACCOUNT_HOLDER_LOOKUP_UNAVAILABLE)

            sut.registerAccount(username, bankId, accountNumber, "  김운영  ")

            verify { accountService.createAccount(bank, accountNumber, "김운영", false) }
        }

        it("입력이 와도 조회가 되면 조회한 이름을 확인됨으로 저장한다") {
            every { portoneService.getAccountHolder(bank.code, accountNumber) } returns "박지인"

            sut.registerAccount(username, bankId, accountNumber, "다른이름")

            verify { accountService.createAccount(bank, accountNumber, "박지인", true) }
        }

        it("계좌 없음이면 입력이 있어도 ACCOUNT_HOLDER_NOT_FOUND를 던진다") {
            stubPortoneFailure(ErrorCode.ACCOUNT_HOLDER_NOT_FOUND)

            assertRejected(ErrorCode.ACCOUNT_HOLDER_NOT_FOUND, "김운영")
        }

        it("볼타·PortOne이 모두 꺼져 있으면 조회 없이 입력한 이름으로 저장한다") {
            every { portoneService.isEnabled() } returns false

            sut.registerAccount(username, bankId, accountNumber, "김운영")

            verify { accountService.createAccount(bank, accountNumber, "김운영", false) }
            verify(exactly = 0) { portoneService.getAccountHolder(any(), any()) }
            verify(exactly = 0) { boltaService.getAccountHolder(any(), any()) }
        }

        it("모두 꺼져 있는데 입력이 없으면 ACCOUNT_HOLDER_LOOKUP_UNAVAILABLE을 던진다") {
            every { portoneService.isEnabled() } returns false

            assertRejected(ErrorCode.ACCOUNT_HOLDER_LOOKUP_UNAVAILABLE, null)
        }

        it("볼타가 조회 불가면 PortOne으로 넘어가지 않고 입력한 이름으로 저장한다") {
            every { boltaService.isEnabled() } returns true
            every {
                boltaService.getAccountHolder(bank.code, accountNumber)
            } throws CustomException(ErrorCode.ACCOUNT_HOLDER_LOOKUP_UNAVAILABLE)

            sut.registerAccount(username, bankId, accountNumber, "김운영")

            verify { accountService.createAccount(bank, accountNumber, "김운영", false) }
            verify(exactly = 0) { portoneService.getAccountHolder(any(), any()) }
        }

        it("조회 불가인데 공백만 입력하면 ACCOUNT_HOLDER_LOOKUP_UNAVAILABLE을 던진다") {
            stubPortoneFailure(ErrorCode.ACCOUNT_HOLDER_LOOKUP_UNAVAILABLE)

            assertRejected(ErrorCode.ACCOUNT_HOLDER_LOOKUP_UNAVAILABLE, "   ")
        }

        it("조회 불가인데 30자를 넘기면 INVALID_INPUT을 던진다") {
            stubPortoneFailure(ErrorCode.ACCOUNT_HOLDER_LOOKUP_UNAVAILABLE)

            assertRejected(ErrorCode.INVALID_INPUT, "가".repeat(31))
        }

        it("30자까지는 입력한 이름으로 저장한다") {
            stubPortoneFailure(ErrorCode.ACCOUNT_HOLDER_LOOKUP_UNAVAILABLE)

            sut.registerAccount(username, bankId, accountNumber, "가".repeat(30))

            verify { accountService.createAccount(bank, accountNumber, "가".repeat(30), false) }
        }
    }

    describe("registerTossAccount") {
        it("should call userService.getUser, tossService.validateAccountUrl, userService.saveUser") {
            val username = "username"
            val accountUrl = "accountUrl"

            every { userService.getUser(username) } returns SampleEntity.user
            every { tossService.validateAccountUrl(SampleEntity.user, accountUrl) } returns Unit
            every { tossService.removeAmountQueryFromAccountUrl(accountUrl) } returns "removedUrl"
            every { tossService.extractBankNameFromUrl(accountUrl) } returns null
            every { userService.saveUser(any()) } returns SampleEntity.user.apply {
                this.account = SampleEntity.account
            }

            val result = sut.registerTossAccount(username, accountUrl)

            assert(result.name == SampleEntity.user.name)

            verify { userService.getUser(username) }
            verify { tossService.validateAccountUrl(SampleEntity.user, accountUrl) }
            verify { userService.saveUser(any()) }
        }

        it("should auto-fill bank tossName when bank has no tossName") {
            val username = "username"
            val accountUrl = "supertoss://send?bank=%EC%B9%B4%EC%B9%B4%EC%98%A4%EB%B1%85%ED%81%AC&accountNo=3333280467267&origin=qr"
            val userWithAccount = SampleEntity.user.apply {
                this.account = SampleEntity.account.apply { bank.tossName = null }
            }

            every { userService.getUser(username) } returns userWithAccount
            every { tossService.validateAccountUrl(userWithAccount, accountUrl) } returns Unit
            every { tossService.removeAmountQueryFromAccountUrl(accountUrl) } returns accountUrl
            every { tossService.extractBankNameFromUrl(accountUrl) } returns "카카오뱅크"
            every { bankService.fillTossNameIfAbsent(SampleEntity.bank, "카카오뱅크") } just Runs
            every { userService.saveUser(any()) } returns userWithAccount

            sut.registerTossAccount(username, accountUrl)

            verify { tossService.extractBankNameFromUrl(accountUrl) }
            verify { bankService.fillTossNameIfAbsent(SampleEntity.bank, "카카오뱅크") }
        }

        it("should call fillTossNameIfAbsent even when bank already has tossName") {
            val username = "username"
            val accountUrl = "supertoss://send?bank=%EC%B9%B4%EC%B9%B4%EC%98%A4%EB%B1%85%ED%81%AC&accountNo=3333280467267&origin=qr"
            val userWithAccount = SampleEntity.user.apply {
                this.account = SampleEntity.account.apply { bank.tossName = "카카오뱅크" }
            }

            every { userService.getUser(username) } returns userWithAccount
            every { tossService.validateAccountUrl(userWithAccount, accountUrl) } returns Unit
            every { tossService.removeAmountQueryFromAccountUrl(accountUrl) } returns accountUrl
            every { tossService.extractBankNameFromUrl(accountUrl) } returns "카카오뱅크"
            every { bankService.fillTossNameIfAbsent(SampleEntity.bank, "카카오뱅크") } just Runs
            every { userService.saveUser(any()) } returns userWithAccount

            sut.registerTossAccount(username, accountUrl)

            // fillTossNameIfAbsent는 항상 호출되며, 내부에서 tossName 유무를 판단함
            verify { bankService.fillTossNameIfAbsent(SampleEntity.bank, "카카오뱅크") }
        }

        it("should throw CustomException when account number does not match") {
            val username = "username"
            val accountUrl = "accountUrl"

            every { userService.getUser(username) } returns SampleEntity.user
            every {
                tossService.validateAccountUrl(SampleEntity.user, accountUrl)
            } throws CustomException(ErrorCode.DIFFERENT_ACCOUNT_NUMBER)

            val ex = assertThrows<CustomException> {
                sut.registerTossAccount(username, accountUrl)
            }
            assertEquals(ErrorCode.DIFFERENT_ACCOUNT_NUMBER, ex.errorCode)

            verify { userService.getUser(username) }
            verify { tossService.validateAccountUrl(SampleEntity.user, accountUrl) }
            verify(exactly = 0) { userService.saveUser(SampleEntity.user) }
        }
    }

    describe("registerTossAccountAuto") {
        it("uses the bank code even when the bank has no tossName") {
            val username = "username"
            val account = Account(bank = Bank(name = "카카오뱅크", code = "090"), accountNumber = "3333011234567", accountHolder = "홍길동")
            val userWithAccount = SampleEntity.user.apply { this.account = account }
            val generatedUrl = "supertoss://send?bankCode=090&accountNo=3333011234567&origin=qr"

            every { userService.getUser(username) } returns userWithAccount
            every { tossService.generateTossAccountUrl("090", "3333011234567") } returns generatedUrl
            every { userService.saveUser(any()) } returns userWithAccount

            sut.registerTossAccountAuto(username)

            account.tossAccountUrl shouldBe generatedUrl
            verify { tossService.generateTossAccountUrl("090", "3333011234567") }
        }

        it("throws ACCOUNT_NOT_REGISTERED when the user has no account") {
            val username = "username"
            val userWithoutAccount = SampleEntity.user.apply { this.account = null }

            every { userService.getUser(username) } returns userWithoutAccount

            val ex = assertThrows<CustomException> {
                sut.registerTossAccountAuto(username)
            }
            ex.errorCode shouldBe ErrorCode.ACCOUNT_NOT_REGISTERED

            verify(exactly = 0) { tossService.generateTossAccountUrl(any(), any()) }
            verify(exactly = 0) { userService.saveUser(any()) }
        }
    }

    describe("updateBankTossName") {
        it("should call bankService.updateTossName") {
            val id = 1L
            val tossName = "NH농협은행"

            every { bankService.updateTossName(id, tossName) } returns SampleEntity.bank

            sut.updateBankTossName(id, tossName)

            verify { bankService.updateTossName(id, tossName) }
        }
    }

    describe("deleteBankTossName") {
        it("should call bankService.deleteTossName") {
            val id = 1L

            every { bankService.deleteTossName(id) } returns SampleEntity.bank

            sut.deleteBankTossName(id)

            verify { bankService.deleteTossName(id) }
        }
    }

    describe("deleteAccount") {
        it("should call userService.getUser, accountService.deleteAccount, and userService.saveUser and account should be null") {
            val username = "username"
            val user = SampleEntity.user.apply {
                this.account = SampleEntity.account
            }

            every { userService.getUser(username) } returns user
            every { accountService.deleteAccount(user) } returns Unit
            every { userService.saveUser(any()) } returns user.apply {
                this.account = null
            }

            val result = sut.deleteAccount(username)

            assert(result.account == null)

            verify { userService.getUser(username) }
            verify { accountService.deleteAccount(user) }
            verify { userService.saveUser(any()) }
        }
    }

    describe("deleteTossAccount") {
        it("should call userService.getUser, and userService.saveUser and tossAccountUrl should be null") {
            val username = "username"
            val user = SampleEntity.user.apply {
                this.account = SampleEntity.account.apply {
                    this.tossAccountUrl = "some-url"
                }
            }

            every { userService.getUser(username) } returns user
            every { userService.saveUser(any()) } returns user

            val result = sut.deleteTossAccount(username)

            assert(result.account?.tossAccountUrl == null)

            verify { userService.getUser(username) }
            verify { userService.saveUser(any()) }
        }
    }

    describe("registerAccount · 계좌번호와 송금 링크") {
        val kookmin = Bank(name = "KB국민은행", code = "004")
        val shinhan = Bank(name = "신한은행", code = "088")

        it("첫 계좌는 숫자만 저장하고 토스·카카오페이를 둘 다 켠다") {
            val newAccount = Account(bank = shinhan, accountNumber = "11012345678", accountHolder = "김운영")
            val user = SampleEntity.user.apply { account = null }

            every { bankService.getBank(2L) } returns shinhan
            every { portoneService.getAccountHolder("088", "11012345678") } returns "김운영"
            every { userService.getUser("username") } returns user
            every { accountService.createAccount(shinhan, "11012345678", "김운영") } returns newAccount
            every { userService.saveUser(any()) } answers { firstArg() }

            val result = sut.registerAccount("username", 2L, "110-123 45678")

            verify { portoneService.getAccountHolder("088", "11012345678") }
            verify { accountService.createAccount(shinhan, "11012345678", "김운영") }
            result.account?.tossAccountUrl shouldBe "supertoss://send?bankCode=088&accountNo=11012345678&origin=qr"
            result.account?.kakaoPayAccountUrl shouldBe
                "https://link.kakaopay.com/t/money/to/bank?bank_code=088&bank_account_number=11012345678"
        }

        it("둘 다 켜 둔 운영진이 계좌를 바꾸면 둘 다 새 계좌로 다시 연결한다") {
            val user = SampleEntity.user.apply {
                account = Account(
                    bank = kookmin,
                    accountNumber = "12345678901234",
                    accountHolder = "김운영",
                    tossAccountUrl = "supertoss://send?bank=%EA%B5%AD%EB%AF%BC%EC%9D%80%ED%96%89&accountNo=12345678901234&origin=qr",
                    kakaoPayAccountUrl = "https://link.kakaopay.com/t/money/to/bank?bank_code=004&bank_account_number=12345678901234"
                )
            }
            val newAccount = Account(bank = shinhan, accountNumber = "11012345678", accountHolder = "김운영")

            every { bankService.getBank(2L) } returns shinhan
            every { portoneService.getAccountHolder("088", "11012345678") } returns "김운영"
            every { userService.getUser("username") } returns user
            every { accountService.createAccount(shinhan, "11012345678", "김운영") } returns newAccount
            every { userService.saveUser(any()) } answers { firstArg() }

            val result = sut.registerAccount("username", 2L, "11012345678")

            result.account?.tossAccountUrl shouldBe "supertoss://send?bankCode=088&accountNo=11012345678&origin=qr"
            result.account?.kakaoPayAccountUrl shouldBe
                "https://link.kakaopay.com/t/money/to/bank?bank_code=088&bank_account_number=11012345678"
        }

        it("토스를 꺼 둔 운영진이 계좌를 바꾸면 토스는 꺼진 채로, 카카오페이만 새 계좌로 다시 만든다") {
            val user = SampleEntity.user.apply {
                account = Account(
                    bank = kookmin,
                    accountNumber = "12345678901234",
                    accountHolder = "김운영",
                    kakaoPayAccountUrl = "https://link.kakaopay.com/t/money/to/bank?bank_code=004&bank_account_number=12345678901234"
                )
            }
            val newAccount = Account(bank = shinhan, accountNumber = "11012345678", accountHolder = "김운영")

            every { bankService.getBank(2L) } returns shinhan
            every { portoneService.getAccountHolder("088", "11012345678") } returns "김운영"
            every { userService.getUser("username") } returns user
            every { accountService.createAccount(shinhan, "11012345678", "김운영") } returns newAccount
            every { userService.saveUser(any()) } answers { firstArg() }

            val result = sut.registerAccount("username", 2L, "11012345678")

            result.account?.kakaoPayAccountUrl shouldBe
                "https://link.kakaopay.com/t/money/to/bank?bank_code=088&bank_account_number=11012345678"
            result.account?.tossAccountUrl shouldBe null
        }

        it("둘 다 꺼 둔 운영진은 계좌를 바꿔도 둘 다 꺼진 채로 둔다") {
            val user = SampleEntity.user.apply {
                account = Account(bank = kookmin, accountNumber = "12345678901234", accountHolder = "김운영")
            }
            val newAccount = Account(bank = shinhan, accountNumber = "11012345678", accountHolder = "김운영")

            every { bankService.getBank(2L) } returns shinhan
            every { portoneService.getAccountHolder("088", "11012345678") } returns "김운영"
            every { userService.getUser("username") } returns user
            every { accountService.createAccount(shinhan, "11012345678", "김운영") } returns newAccount
            every { userService.saveUser(any()) } answers { firstArg() }

            val result = sut.registerAccount("username", 2L, "11012345678")

            result.account?.kakaoPayAccountUrl shouldBe null
            result.account?.tossAccountUrl shouldBe null
        }
    }

    describe("registerKakaoPayAccount") {
        it("등록된 계좌의 은행 코드와 계좌번호로 카카오페이 링크를 저장한다") {
            val user = SampleEntity.user.apply {
                account = Account(
                    bank = Bank(name = "KB국민은행", code = "004"),
                    accountNumber = "12345678901234",
                    accountHolder = "김운영"
                )
            }

            every { userService.getUser("username") } returns user
            every { userService.saveUser(any()) } answers { firstArg() }

            val result = sut.registerKakaoPayAccount("username")

            result.account?.kakaoPayAccountUrl shouldBe
                "https://link.kakaopay.com/t/money/to/bank?bank_code=004&bank_account_number=12345678901234"
            verify { userService.saveUser(user) }
        }

        it("계좌가 없으면 켤 수 없다") {
            val user = SampleEntity.user.apply { account = null }

            every { userService.getUser("username") } returns user

            val ex = assertThrows<CustomException> {
                sut.registerKakaoPayAccount("username")
            }
            assertEquals(ErrorCode.ACCOUNT_NOT_REGISTERED, ex.errorCode)
            verify(exactly = 0) { userService.saveUser(any()) }
        }
    }

    describe("deleteKakaoPayAccount") {
        it("카카오페이 링크를 지워 손님 화면에서 뺀다") {
            val user = SampleEntity.user.apply {
                account = Account(
                    bank = Bank(name = "KB국민은행", code = "004"),
                    accountNumber = "12345678901234",
                    accountHolder = "김운영",
                    kakaoPayAccountUrl = "https://link.kakaopay.com/t/money/to/bank?bank_code=004&bank_account_number=12345678901234"
                )
            }

            every { userService.getUser("username") } returns user
            every { userService.saveUser(any()) } answers { firstArg() }

            val result = sut.deleteKakaoPayAccount("username")

            result.account?.kakaoPayAccountUrl shouldBe null
            verify { userService.saveUser(user) }
        }
    }

    describe("계좌 변경 이력") {
        val kookmin = Bank(name = "KB국민은행", code = "004")
        val shinhan = Bank(name = "신한은행", code = "088")

        fun ownerWith(account: Account?) = User(
            loginId = "kimop",
            loginPassword = "hash",
            name = "김운영",
            email = "kim@korea.ac.kr",
            role = UserRole.ADMIN,
            members = mutableListOf()
        ).apply { this.account = account }

        it("계좌를 바꾸면 주인인 주점들에 이전·새 계좌를 가려서 알린다") {
            val user = ownerWith(
                Account(
                    bank = kookmin,
                    accountNumber = "12345678901234",
                    accountHolder = "김운영",
                    tossAccountUrl = "toss",
                    kakaoPayAccountUrl = "kakao"
                )
            )
            val newAccount = Account(bank = shinhan, accountNumber = "11012345678", accountHolder = "김운영")
            every { bankService.getBank(2L) } returns shinhan
            every { portoneService.getAccountHolder("088", "11012345678") } returns "김운영"
            every { userService.getUser("kimop") } returns user
            every { accountService.createAccount(shinhan, "11012345678", "김운영") } returns newAccount
            every { userService.saveUser(any()) } answers { firstArg() }
            every { workspaceService.getOwnedWorkspaceIds(user) } returns listOf(7L, 9L)

            sut.registerAccount("kimop", 2L, "11012345678")

            verify(exactly = 1) {
                eventPublisher.publishEvent(
                    AccountChangedEvent(
                        listOf(7L, 9L),
                        AccountSnapshot("KB국민은행", "1234", tossOn = true, kakaoPayOn = true),
                        AccountSnapshot("신한은행", "5678", tossOn = true, kakaoPayOn = true)
                    )
                )
            }
        }

        it("토스를 끄면 같은 계좌에서 토스만 꺼진 것을 알린다") {
            val user = ownerWith(
                Account(bank = kookmin, accountNumber = "12345678901234", accountHolder = "김운영", tossAccountUrl = "toss")
            )
            every { userService.getUser("kimop") } returns user
            every { userService.saveUser(any()) } answers { firstArg() }
            every { workspaceService.getOwnedWorkspaceIds(user) } returns listOf(7L)

            sut.deleteTossAccount("kimop")

            verify(exactly = 1) {
                eventPublisher.publishEvent(
                    AccountChangedEvent(
                        listOf(7L),
                        AccountSnapshot("KB국민은행", "1234", tossOn = true, kakaoPayOn = false),
                        AccountSnapshot("KB국민은행", "1234", tossOn = false, kakaoPayOn = false)
                    )
                )
            }
        }

        it("이미 꺼진 토스를 다시 꺼도 알리지 않는다") {
            val user = ownerWith(Account(bank = kookmin, accountNumber = "12345678901234", accountHolder = "김운영"))
            every { userService.getUser("kimop") } returns user
            every { userService.saveUser(any()) } answers { firstArg() }

            sut.deleteTossAccount("kimop")

            verify(exactly = 0) { eventPublisher.publishEvent(any<Any>()) }
            verify(exactly = 0) { workspaceService.getOwnedWorkspaceIds(any()) }
        }

        it("계좌를 지우면 새 계좌 없이 알린다") {
            val user = ownerWith(
                Account(bank = kookmin, accountNumber = "12345678901234", accountHolder = "김운영", kakaoPayAccountUrl = "kakao")
            )
            every { userService.getUser("kimop") } returns user
            every { accountService.deleteAccount(user) } answers { user.account = null }
            every { userService.saveUser(any()) } answers { firstArg() }
            every { workspaceService.getOwnedWorkspaceIds(user) } returns listOf(7L)

            sut.deleteAccount("kimop")

            verify(exactly = 1) {
                eventPublisher.publishEvent(
                    AccountChangedEvent(
                        listOf(7L),
                        AccountSnapshot("KB국민은행", "1234", tossOn = false, kakaoPayOn = true),
                        null
                    )
                )
            }
        }
    }
})
