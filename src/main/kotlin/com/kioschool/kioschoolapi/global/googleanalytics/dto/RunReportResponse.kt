package com.kioschool.kioschoolapi.global.googleanalytics.dto

import com.fasterxml.jackson.annotation.JsonIgnoreProperties

/** 해당하는 이벤트가 없으면 rows가 아예 오지 않는다. */
@JsonIgnoreProperties(ignoreUnknown = true)
data class RunReportResponse(
    val rows: List<Row> = emptyList(),
    val rowCount: Int = 0
) {
    @JsonIgnoreProperties(ignoreUnknown = true)
    data class Row(val dimensionValues: List<Value>)

    @JsonIgnoreProperties(ignoreUnknown = true)
    data class Value(val value: String)
}
