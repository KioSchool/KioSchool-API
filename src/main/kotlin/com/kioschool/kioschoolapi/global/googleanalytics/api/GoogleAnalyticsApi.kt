package com.kioschool.kioschoolapi.global.googleanalytics.api

import com.kioschool.kioschoolapi.global.googleanalytics.dto.RunReportRequest
import com.kioschool.kioschoolapi.global.googleanalytics.dto.RunReportResponse
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path

interface GoogleAnalyticsApi {
    @POST("v1beta/properties/{propertyId}:runReport")
    fun runReport(
        @Header("Authorization") authorization: String,
        @Path("propertyId") propertyId: String,
        @Body body: RunReportRequest
    ): Call<RunReportResponse>
}
