package com.kioschool.kioschoolapi.global.googleanalytics.service

import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import com.kioschool.kioschoolapi.global.googleanalytics.api.GoogleAnalyticsApi
import com.kioschool.kioschoolapi.global.googleanalytics.dto.EventRow
import com.kioschool.kioschoolapi.global.googleanalytics.dto.RunReportRequest
import com.kioschool.kioschoolapi.global.googleanalytics.dto.RunReportResponse
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import java.io.IOException
import java.time.LocalDate

/** GA4 데이터 API로 우리가 보낸 이벤트를 읽는다. 오늘 것은 2~6시간 늦게 들어온다. */
@Component
class GoogleAnalyticsClient(
    @Value("\${google-analytics.property-id}")
    private val propertyId: String,
    private val googleAnalyticsApi: GoogleAnalyticsApi,
    private val accessTokenReader: GoogleAccessTokenReader
) {
    private val log = LoggerFactory.getLogger(javaClass)

    /** 그 기간에 있었던 이벤트를 파라미터 값이 같은 것끼리 한 줄씩 준다. parameters는 GA에 맞춤 측정기준으로 등록한 이름. */
    fun readEvents(from: LocalDate, until: LocalDate, eventNames: List<String>, parameters: List<String>): List<EventRow> {
        if (propertyId.isBlank()) throw unavailable("GA 속성 번호가 없습니다")

        val response = runReport(
            RunReportRequest(
                dateRanges = listOf(RunReportRequest.DateRange(from.toString(), until.toString())),
                dimensions = (listOf(EVENT_NAME) + parameters.map { "customEvent:$it" }).map { RunReportRequest.Name(it) },
                metrics = listOf(RunReportRequest.Name("eventCount")),
                dimensionFilter = RunReportRequest.FilterExpression(
                    RunReportRequest.Filter(EVENT_NAME, RunReportRequest.InListFilter(eventNames))
                ),
                limit = MAX_ROWS
            )
        )
        if (response.rowCount > response.rows.size) {
            log.warn("GA 기록 {}줄 가운데 {}줄만 읽었습니다", response.rowCount, response.rows.size)
        }
        return response.rows.map { row ->
            val values = row.dimensionValues.map { it.value }
            EventRow(values.first(), values.drop(1))
        }
    }

    private fun runReport(request: RunReportRequest): RunReportResponse {
        val response = try {
            googleAnalyticsApi.runReport("Bearer ${accessTokenReader.read()}", propertyId, request).execute()
        } catch (e: IOException) {
            throw unavailable(e.message)
        }
        return response.body() ?: throw unavailable("${response.code()} ${response.errorBody()?.string()}")
    }

    private fun unavailable(cause: String?): CustomException {
        log.warn("GA 기록을 읽지 못했습니다: {}", cause)
        return CustomException(ErrorCode.ANALYTICS_UNAVAILABLE)
    }

    companion object {
        private const val EVENT_NAME = "eventName"
        private const val MAX_ROWS = 100_000
    }
}
