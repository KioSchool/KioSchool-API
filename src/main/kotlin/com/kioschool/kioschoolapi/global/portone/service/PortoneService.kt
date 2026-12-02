package com.kioschool.kioschoolapi.global.portone.service

import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import com.kioschool.kioschoolapi.global.portone.api.PortoneApi
import com.kioschool.kioschoolapi.global.portone.dto.GetTokenRequest
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import retrofit2.Call
import retrofit2.Response
import java.io.IOException

@Service
class PortoneService(
    @Value("\${portone.api-key}")
    private val apiKey: String,
    @Value("\${portone.api-secret}")
    private val apiSecret: String,
    private val portoneApi: PortoneApi
) {
    private val log = LoggerFactory.getLogger(javaClass)

    fun isEnabled(): Boolean = apiKey.isNotBlank() && apiSecret.isNotBlank()

    fun getAccountHolder(bank: String, accountNumber: String): String {
        if (!isEnabled()) {
            log.error("Account holder lookup failed: portone api key is not set")
            throw CustomException(ErrorCode.ACCOUNT_HOLDER_LOOKUP_UNAVAILABLE)
        }

        val accessToken = getAccessToken()
        val response = executeOrUnavailable(portoneApi.getAccountHolder(accessToken, bank, accountNumber))

        if (!response.isSuccessful) throw failureOf(response)

        val body = response.body()
        val accountHolder = body?.response?.bank_holder?.trim()

        if (body == null || body.code != 0 || accountHolder.isNullOrBlank()) {
            throw CustomException(ErrorCode.ACCOUNT_HOLDER_NOT_FOUND)
        }

        return accountHolder
    }

    private fun getAccessToken(): String {
        val response = executeOrUnavailable(portoneApi.getToken(GetTokenRequest(apiKey, apiSecret)))
        val token = response.body()?.response?.access_token

        if (!response.isSuccessful || token.isNullOrBlank()) {
            log.error("Account holder lookup failed: portone token request failed (status={})", response.code())
            throw CustomException(ErrorCode.ACCOUNT_HOLDER_LOOKUP_UNAVAILABLE)
        }

        return "Bearer $token"
    }

    private fun failureOf(response: Response<*>): CustomException {
        val status = response.code()
        // 계좌번호·은행 선택이 틀린 경우라 운영진이 다시 입력하면 된다
        if (status == 400 || status == 404) {
            log.info("Account holder not found (status={})", status)
            return CustomException(ErrorCode.ACCOUNT_HOLDER_NOT_FOUND)
        }

        log.error("Account holder lookup failed (status={})", status)
        return CustomException(ErrorCode.ACCOUNT_HOLDER_LOOKUP_UNAVAILABLE)
    }

    private fun <T> executeOrUnavailable(call: Call<T>): Response<T> = try {
        call.execute()
    } catch (e: IOException) {
        log.warn("Account holder lookup unavailable (no response): {}", e.message)
        throw CustomException(ErrorCode.ACCOUNT_HOLDER_LOOKUP_UNAVAILABLE)
    }
}
