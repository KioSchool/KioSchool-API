package com.kioschool.kioschoolapi.global.bolta.service

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import com.kioschool.kioschoolapi.global.bolta.api.BoltaApi
import com.kioschool.kioschoolapi.global.bolta.dto.BankAccountHolderInquiryRequest
import com.kioschool.kioschoolapi.global.bolta.dto.BoltaErrorResponse
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import retrofit2.Response
import java.io.IOException
import java.util.Base64

/**
 * 볼타(bolta.io)로 계좌 예금주명을 조회한다. 예금주를 돌려준 조회만 과금된다.
 */
@Service
class BoltaService(
    @Value("\${bolta.api-key}")
    private val apiKey: String,
    private val boltaApi: BoltaApi,
    private val objectMapper: ObjectMapper
) {
    private val log = LoggerFactory.getLogger(javaClass)

    fun isEnabled(): Boolean = apiKey.isNotBlank()

    fun getAccountHolder(bank: String, accountNumber: String): String {
        if (!isEnabled()) {
            log.error("Account holder lookup failed: bolta api key is not set")
            throw CustomException(ErrorCode.ACCOUNT_HOLDER_LOOKUP_UNAVAILABLE)
        }

        // API 키를 사용자명, 빈 비밀번호로 쓰는 Basic 인증이다
        val authorization = "Basic " + Base64.getEncoder().encodeToString("$apiKey:".toByteArray())
        val response = try {
            boltaApi.inquireBankAccountHolder(
                authorization,
                BankAccountHolderInquiryRequest(bank, accountNumber)
            ).execute()
        } catch (e: IOException) {
            log.warn("Account holder lookup unavailable (no response): {}", e.message)
            throw CustomException(ErrorCode.ACCOUNT_HOLDER_LOOKUP_UNAVAILABLE)
        }
        val accountHolder = response.body()?.holderName?.trim()

        if (response.isSuccessful && !accountHolder.isNullOrBlank()) {
            return accountHolder
        }

        logFailure(response)
        val notFound = response.isSuccessful || response.code() == 400
        throw CustomException(
            if (notFound) ErrorCode.ACCOUNT_HOLDER_NOT_FOUND else ErrorCode.ACCOUNT_HOLDER_LOOKUP_UNAVAILABLE
        )
    }

    private fun logFailure(response: Response<*>) {
        val error = runCatching {
            objectMapper.readValue<BoltaErrorResponse>(response.errorBody()!!.string())
        }.getOrNull()
        val status = response.code()

        when {
            // 계좌번호·은행 선택이 틀린 경우라 운영진이 다시 입력하면 된다
            status == 400 -> log.info("Account holder not found (status={}, code={})", status, error?.code)
            // 은행 점검 시간에는 잠시 실패하다 풀린다
            status == 503 -> log.warn(
                "Account holder lookup unavailable (status={}, code={}): {}",
                status,
                error?.code,
                error?.message
            )
            // 포인트 부족, 키 오류, 한도 초과는 계좌와 상관없이 모든 등록을 막으므로 바로 알아챌 수 있게 error로 남긴다
            else -> log.error(
                "Account holder lookup failed (status={}, code={}): {}",
                status,
                error?.code,
                error?.message
            )
        }
    }
}
