package com.kioschool.kioschoolapi.global.bolta.api

import com.kioschool.kioschoolapi.global.bolta.dto.BankAccountHolderInquiryRequest
import com.kioschool.kioschoolapi.global.bolta.dto.BankAccountHolderResponse
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

interface BoltaApi {
    @POST("v1/bankAccountHolders:inquire")
    fun inquireBankAccountHolder(
        @Header("Authorization") authorization: String,
        @Body request: BankAccountHolderInquiryRequest
    ): Call<BankAccountHolderResponse>
}
