package com.kioschool.kioschoolapi.domain.festivalpass.dto

import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPassSeason
import java.time.LocalDate

/** inUse면 기간을 줄이거나 판매 시작일을 미룰 수 없다. */
data class FestivalPassSeasonDto(
    val id: Long,
    val code: String,
    val startsOn: LocalDate,
    val endsOn: LocalDate,
    val onSaleFrom: LocalDate,
    val price: Int,
    val regularPrice: Int,
    val refundPolicyVersion: String,
    val inUse: Boolean
) {
    companion object {
        fun of(season: FestivalPassSeason, inUse: Boolean) = FestivalPassSeasonDto(
            id = season.id,
            code = season.code,
            startsOn = season.startsOn,
            endsOn = season.endsOn,
            onSaleFrom = season.onSaleFrom,
            price = season.price,
            regularPrice = season.regularPrice,
            refundPolicyVersion = season.refundPolicyVersion,
            inUse = inUse
        )
    }
}
