package com.kioschool.kioschoolapi.global.googleanalytics.dto

data class RunReportRequest(
    val dateRanges: List<DateRange>,
    val dimensions: List<Name>,
    val metrics: List<Name>,
    val dimensionFilter: FilterExpression,
    val limit: Int
) {
    data class DateRange(val startDate: String, val endDate: String)

    data class Name(val name: String)

    data class FilterExpression(val filter: Filter)

    data class Filter(val fieldName: String, val inListFilter: InListFilter)

    data class InListFilter(val values: List<String>)
}
