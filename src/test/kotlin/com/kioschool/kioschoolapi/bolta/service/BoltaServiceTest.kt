package com.kioschool.kioschoolapi.bolta.service

import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.kioschool.kioschoolapi.global.bolta.api.BoltaApi
import com.kioschool.kioschoolapi.global.bolta.dto.BankAccountHolderInquiryRequest
import com.kioschool.kioschoolapi.global.bolta.dto.BankAccountHolderResponse
import com.kioschool.kioschoolapi.global.bolta.service.BoltaService
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.jupiter.api.assertThrows
import retrofit2.Call
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.jackson.JacksonConverterFactory
import java.net.SocketTimeoutException

class BoltaServiceTest : DescribeSpec({
    val objectMapper = jacksonObjectMapper().configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
    val boltaApi = mockk<BoltaApi>()
    // 볼타 인증 문서의 예시 키. Base64("test_abc123:") = dGVzdF9hYmMxMjM6
    val sut = BoltaService("test_abc123", boltaApi, objectMapper)

    afterTest {
        clearAllMocks()
    }

    fun stubResponse(response: Response<BankAccountHolderResponse>) {
        val call = mockk<Call<BankAccountHolderResponse>>()
        every { boltaApi.inquireBankAccountHolder(any(), any()) } returns call
        every { call.execute() } returns response
    }

    fun stubSuccess(holderName: String) {
        stubResponse(Response.success(BankAccountHolderResponse(holderName)))
    }

    fun stubError(status: Int, body: String) {
        stubResponse(Response.error(status, body.toResponseBody("application/json".toMediaType())))
    }

    fun assertNotFound() {
        val ex = assertThrows<CustomException> { sut.getAccountHolder("004", "1234567890") }
        ex.errorCode shouldBe ErrorCode.ACCOUNT_HOLDER_NOT_FOUND
    }

    fun assertUnavailable() {
        val ex = assertThrows<CustomException> { sut.getAccountHolder("004", "1234567890") }
        ex.errorCode shouldBe ErrorCode.ACCOUNT_HOLDER_LOOKUP_UNAVAILABLE
    }

    describe("getAccountHolder") {
        it("조회에 성공하면 은행 등록 예금주명을 그대로 반환한다") {
            stubSuccess("박지인(모임통장)")

            sut.getAccountHolder("004", "1234567890") shouldBe "박지인(모임통장)"
        }

        it("앞뒤 공백은 제거한다") {
            stubSuccess("  박지인  ")

            sut.getAccountHolder("004", "1234567890") shouldBe "박지인"
        }

        it("API 키를 사용자명으로 한 Basic 인증과 은행코드·계좌번호를 넘긴다") {
            val authorization = slot<String>()
            val request = slot<BankAccountHolderInquiryRequest>()
            val call = mockk<Call<BankAccountHolderResponse>>()
            every { boltaApi.inquireBankAccountHolder(capture(authorization), capture(request)) } returns call
            every { call.execute() } returns Response.success(BankAccountHolderResponse("박지인"))

            sut.getAccountHolder("004", "1234567890")

            authorization.captured shouldBe "Basic dGVzdF9hYmMxMjM6"
            request.captured.bankCode shouldBe "004"
            request.captured.accountNumber shouldBe "1234567890"
        }

        it("은행이 계좌를 확인해 주지 않으면(400) ACCOUNT_HOLDER_NOT_FOUND를 던진다") {
            stubError(400, """{"code":"ACCOUNT_NOT_VERIFIED","message":"계좌를 확인할 수 없습니다.","traceId":"t"}""")

            assertNotFound()
        }

        it("포인트가 부족하면(402) 조회 불가로 던진다") {
            stubError(402, """{"code":"PAYMENT_REQUIRED","message":"포인트 잔액이 부족합니다.","traceId":"t"}""")

            assertUnavailable()
        }

        it("키가 틀려 본문 없이 401이 와도 조회 불가로 던진다") {
            stubError(401, "")

            assertUnavailable()
        }

        it("은행 점검(503)이면 조회 불가로 던진다") {
            stubError(503, """{"code":"BANK_UNAVAILABLE","message":"은행 점검 중입니다.","traceId":"t"}""")

            assertUnavailable()
        }

        it("응답 없이 끊기면(IOException) 조회 불가로 던진다") {
            val call = mockk<Call<BankAccountHolderResponse>>()
            every { boltaApi.inquireBankAccountHolder(any(), any()) } returns call
            every { call.execute() } throws SocketTimeoutException("timeout")

            assertUnavailable()
        }

        it("예금주명이 blank이면 ACCOUNT_HOLDER_NOT_FOUND를 던진다") {
            stubSuccess("   ")

            assertNotFound()
        }

        it("키가 비어 있으면 꺼진 것으로 보고, 부르면 호출 없이 조회 불가로 던진다") {
            val disabled = BoltaService("", boltaApi, objectMapper)

            disabled.isEnabled() shouldBe false
            val ex = assertThrows<CustomException> { disabled.getAccountHolder("004", "1234567890") }
            ex.errorCode shouldBe ErrorCode.ACCOUNT_HOLDER_LOOKUP_UNAVAILABLE
            verify(exactly = 0) { boltaApi.inquireBankAccountHolder(any(), any()) }
        }
    }

    describe("BoltaApi 요청 형식") {
        it("bankAccountHolders:inquire에 bankCode·accountNumber를 JSON으로 보낸다") {
            val api = Retrofit.Builder()
                .baseUrl("https://xapi.bolta.io/")
                .client(OkHttpClient())
                .addConverterFactory(JacksonConverterFactory.create(objectMapper))
                .build()
                .create(BoltaApi::class.java)

            val request = api.inquireBankAccountHolder(
                "Basic dGVzdF9hYmMxMjM6",
                BankAccountHolderInquiryRequest("004", "1234567890")
            ).request()

            request.method shouldBe "POST"
            request.url.toString() shouldBe "https://xapi.bolta.io/v1/bankAccountHolders:inquire"
            request.header("Authorization") shouldBe "Basic dGVzdF9hYmMxMjM6"
            request.body!!.contentType().toString() shouldContain "application/json"
            val body = Buffer().also { request.body!!.writeTo(it) }.readUtf8()
            objectMapper.readTree(body) shouldBe objectMapper.readTree("""{"bankCode":"004","accountNumber":"1234567890"}""")
        }
    }
})
