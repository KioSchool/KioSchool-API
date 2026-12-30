package com.kioschool.kioschoolapi.global.googleanalytics

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import com.kioschool.kioschoolapi.global.googleanalytics.api.GoogleAnalyticsApi
import com.kioschool.kioschoolapi.global.googleanalytics.dto.EventRow
import com.kioschool.kioschoolapi.global.googleanalytics.service.GoogleAccessTokenReader
import com.kioschool.kioschoolapi.global.googleanalytics.service.GoogleAnalyticsClient
import com.sun.net.httpserver.HttpServer
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import retrofit2.Retrofit
import retrofit2.converter.jackson.JacksonConverterFactory
import java.io.IOException
import java.net.InetSocketAddress
import java.time.LocalDate

class GoogleAnalyticsClientTest : DescribeSpec({
    val objectMapper = jacksonObjectMapper()
    var status = 200
    var answer = ""
    var path = ""
    var authorization: String? = null
    lateinit var request: JsonNode

    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/") { exchange ->
            path = exchange.requestURI.path
            authorization = exchange.requestHeaders.getFirst("Authorization")
            request = objectMapper.readTree(exchange.requestBody)
            val body = answer.toByteArray()
            exchange.responseHeaders.add("content-type", "application/json")
            exchange.sendResponseHeaders(status, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        start()
    }
    val api = Retrofit.Builder()
        .baseUrl("http://127.0.0.1:${server.address.port}/")
        .addConverterFactory(JacksonConverterFactory.create(objectMapper))
        .build()
        .create(GoogleAnalyticsApi::class.java)
    val tokenReader = mockk<GoogleAccessTokenReader>()
    val sut = GoogleAnalyticsClient("1234", api, tokenReader)

    val from = LocalDate.of(2027, 1, 1)
    val until = LocalDate.of(2027, 5, 20)

    beforeEach {
        status = 200
        answer = """
            {"rows":[{"dimensionValues":[{"value":"festival_pass_view"},{"value":"207"}],"metricValues":[{"value":"3"}]}],
             "rowCount":1,"kind":"analyticsData#runReport"}
        """
        every { tokenReader.read() } returns "token"
    }
    afterSpec { server.stop(0) }

    fun read(client: GoogleAnalyticsClient = sut) =
        client.readEvents(from, until, listOf("festival_pass_view"), listOf("workspace_id"))

    it("그 기간에 있었던 이벤트를 파라미터 값마다 읽는다") {
        read() shouldBe listOf(EventRow("festival_pass_view", listOf("207")))

        path shouldBe "/v1beta/properties/1234:runReport"
        authorization shouldBe "Bearer token"
        request["dateRanges"][0]["startDate"].asText() shouldBe "2027-01-01"
        request["dateRanges"][0]["endDate"].asText() shouldBe "2027-05-20"
        request["dimensions"].map { it["name"].asText() } shouldBe listOf("eventName", "customEvent:workspace_id")
        request["dimensionFilter"]["filter"]["inListFilter"]["values"].map { it.asText() } shouldBe listOf("festival_pass_view")
    }

    it("한 번도 없었으면 비어 있다") {
        answer = """{"kind":"analyticsData#runReport"}"""

        read() shouldBe emptyList()
    }

    it("GA가 거절하거나 인증하지 못하거나 속성을 정하지 않았으면 불러오지 못했다고 한다") {
        status = 403
        answer = """{"error":{"message":"denied"}}"""
        shouldThrow<CustomException> { read() }.errorCode shouldBe ErrorCode.ANALYTICS_UNAVAILABLE

        every { tokenReader.read() } throws IOException("no credentials")
        shouldThrow<CustomException> { read() }.errorCode shouldBe ErrorCode.ANALYTICS_UNAVAILABLE

        shouldThrow<CustomException> { read(GoogleAnalyticsClient("", api, tokenReader)) }
            .errorCode shouldBe ErrorCode.ANALYTICS_UNAVAILABLE
    }
})
