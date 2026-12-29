package com.kioschool.kioschoolapi.domain.festivalpass.entity

import com.kioschool.kioschoolapi.global.common.entity.BaseEntity
import jakarta.persistence.*
import java.time.LocalDate

@Entity
@Table(name = "festival_pass_season")
class FestivalPassSeason(
    val code: String,
    val startsOn: LocalDate,
    val endsOn: LocalDate,
    val onSaleFrom: LocalDate,
    val price: Int,
    val regularPrice: Int,
    val refundPolicyVersion: String
) : BaseEntity()
