package com.kioschool.kioschoolapi.portone.service

import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import com.kioschool.kioschoolapi.global.portone.api.PortoneApi
import com.kioschool.kioschoolapi.global.portone.dto.BaseResponse
import com.kioschool.kioschoolapi.global.portone.dto.GetAccountHolderResponse
import com.kioschool.kioschoolapi.global.portone.dto.GetTokenResponse
import com.kioschool.kioschoolapi.global.portone.service.PortoneService
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.assertThrows
import retrofit2.Call
import retrofit2.Response
import java.net.SocketTimeoutException

class PortoneServiceTest : DescribeSpec({
    val portoneApi = mockk<PortoneApi>()
    val sut = PortoneService("api-key", "api-secret", portoneApi)

    afterTest {
        clearAllMocks()
    }

    fun stubToken() {
        val tokenCall = mockk<Call<BaseResponse<GetTokenResponse>>>()
        every { portoneApi.getToken(any()) } returns tokenCall
        every { tokenCall.execute() } returns Response.success(
            BaseResponse(0, null, GetTokenResponse("access-token", 0L, 0L))
        )
    }

    fun stubHolder(body: BaseResponse<GetAccountHolderResponse>?) {
        val holderCall = mockk<Call<BaseResponse<GetAccountHolderResponse>>>()
        every { portoneApi.getAccountHolder(any(), any(), any()) } returns holderCall
        every { holderCall.execute() } returns Response.success<BaseResponse<GetAccountHolderResponse>>(body)
    }

    fun stubTokenError(status: Int) {
        val tokenCall = mockk<Call<BaseResponse<GetTokenResponse>>>()
        every { portoneApi.getToken(any()) } returns tokenCall
        every { tokenCall.execute() } returns Response.error(status, "{}".toResponseBody("application/json".toMediaType()))
    }

    fun stubHolderError(status: Int) {
        val holderCall = mockk<Call<BaseResponse<GetAccountHolderResponse>>>()
        every { portoneApi.getAccountHolder(any(), any(), any()) } returns holderCall
        every { holderCall.execute() } returns Response.error(status, "{}".toResponseBody("application/json".toMediaType()))
    }

    fun assertThrowsCode(errorCode: ErrorCode, service: PortoneService = sut) {
        val ex = assertThrows<CustomException> { service.getAccountHolder("004", "1234567890") }
        ex.errorCode shouldBe errorCode
    }

    describe("getAccountHolder") {
        it("조회에 성공하면 은행 등록 예금주명을 그대로 반환한다") {
            stubToken()
            stubHolder(BaseResponse(0, null, GetAccountHolderResponse("박지인(모임통장)")))

            sut.getAccountHolder("004", "1234567890") shouldBe "박지인(모임통장)"
        }

        it("잘려서 내려온 이름도 가공하지 않고 그대로 반환한다") {
            stubToken()
            stubHolder(BaseResponse(0, null, GetAccountHolderResponse("홍길동(건국대건축공")))

            sut.getAccountHolder("004", "1234567890") shouldBe "홍길동(건국대건축공"
        }

        it("앞뒤 공백은 제거한다") {
            stubToken()
            stubHolder(BaseResponse(0, null, GetAccountHolderResponse("  박지인  ")))

            sut.getAccountHolder("004", "1234567890") shouldBe "박지인"
        }

        it("body가 null이면 ACCOUNT_HOLDER_NOT_FOUND를 던진다") {
            stubToken()
            stubHolder(null)

            val ex = assertThrows<CustomException> { sut.getAccountHolder("004", "1234567890") }
            ex.errorCode shouldBe ErrorCode.ACCOUNT_HOLDER_NOT_FOUND
        }

        it("code가 0이 아니면 ACCOUNT_HOLDER_NOT_FOUND를 던진다") {
            stubToken()
            stubHolder(BaseResponse(-1, "존재하지 않는 계좌입니다.", null))

            val ex = assertThrows<CustomException> { sut.getAccountHolder("004", "1234567890") }
            ex.errorCode shouldBe ErrorCode.ACCOUNT_HOLDER_NOT_FOUND
        }

        it("bank_holder가 blank이면 ACCOUNT_HOLDER_NOT_FOUND를 던진다") {
            stubToken()
            stubHolder(BaseResponse(0, null, GetAccountHolderResponse("   ")))

            val ex = assertThrows<CustomException> { sut.getAccountHolder("004", "1234567890") }
            ex.errorCode shouldBe ErrorCode.ACCOUNT_HOLDER_NOT_FOUND
        }
        it("예금주 조회가 404면 계좌 없음으로 던진다") {
            stubToken()
            stubHolderError(404)

            assertThrowsCode(ErrorCode.ACCOUNT_HOLDER_NOT_FOUND)
        }

        it("예금주 조회가 400이면 계좌 없음으로 던진다") {
            stubToken()
            stubHolderError(400)

            assertThrowsCode(ErrorCode.ACCOUNT_HOLDER_NOT_FOUND)
        }

        it("예금주 조회가 401이면 조회 불가로 던진다") {
            stubToken()
            stubHolderError(401)

            assertThrowsCode(ErrorCode.ACCOUNT_HOLDER_LOOKUP_UNAVAILABLE)
        }

        it("예금주 조회가 500이면 조회 불가로 던진다") {
            stubToken()
            stubHolderError(500)

            assertThrowsCode(ErrorCode.ACCOUNT_HOLDER_LOOKUP_UNAVAILABLE)
        }

        it("토큰을 못 받으면 예금주 조회 없이 조회 불가로 던진다") {
            stubTokenError(401)

            assertThrowsCode(ErrorCode.ACCOUNT_HOLDER_LOOKUP_UNAVAILABLE)
            verify(exactly = 0) { portoneApi.getAccountHolder(any(), any(), any()) }
        }

        it("응답 없이 끊기면(IOException) 조회 불가로 던진다") {
            stubToken()
            val holderCall = mockk<Call<BaseResponse<GetAccountHolderResponse>>>()
            every { portoneApi.getAccountHolder(any(), any(), any()) } returns holderCall
            every { holderCall.execute() } throws SocketTimeoutException("timeout")

            assertThrowsCode(ErrorCode.ACCOUNT_HOLDER_LOOKUP_UNAVAILABLE)
        }

        it("키나 시크릿이 비어 있으면 꺼진 것으로 보고 호출 없이 조회 불가로 던진다") {
            val noKey = PortoneService("", "api-secret", portoneApi)
            val noSecret = PortoneService("api-key", "", portoneApi)

            noKey.isEnabled() shouldBe false
            noSecret.isEnabled() shouldBe false
            sut.isEnabled() shouldBe true
            assertThrowsCode(ErrorCode.ACCOUNT_HOLDER_LOOKUP_UNAVAILABLE, noKey)
            verify(exactly = 0) { portoneApi.getToken(any()) }
        }
    }
})
