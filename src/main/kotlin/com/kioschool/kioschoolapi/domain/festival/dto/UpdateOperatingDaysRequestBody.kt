package com.kioschool.kioschoolapi.domain.festival.dto

import java.time.LocalDate

data class UpdateOperatingDaysRequestBody(val dates: List<LocalDate>)
