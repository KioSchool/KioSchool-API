package com.kioschool.kioschoolapi.domain.festivalpass.entity

import com.kioschool.kioschoolapi.global.common.entity.BaseEntity
import jakarta.persistence.*
import java.time.LocalDate

@Entity
@Table(name = "festival_pass_season")
class FestivalPassSeason(
    var code: String,
    var startsOn: LocalDate,
    var endsOn: LocalDate,
    var onSaleFrom: LocalDate,
    var price: Int,
    var regularPrice: Int,
    var refundPolicyVersion: String
) : BaseEntity() {
    /** 이 시즌의 패스로 볼 수 있는 날짜인지. */
    operator fun contains(date: LocalDate): Boolean = date in startsOn..endsOn
}
