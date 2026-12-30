package com.kioschool.kioschoolapi.domain.recap.entity

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import com.kioschool.kioschoolapi.domain.recap.dto.RecapFacts
import jakarta.persistence.AttributeConverter
import jakarta.persistence.Converter

@Converter
class RecapFactsConverter : AttributeConverter<RecapFacts?, String?> {
    private val mapper = jacksonObjectMapper()

    override fun convertToDatabaseColumn(facts: RecapFacts?): String? = facts?.let { mapper.writeValueAsString(it) }

    override fun convertToEntityAttribute(json: String?): RecapFacts? = json?.let { mapper.readValue<RecapFacts>(it) }
}
