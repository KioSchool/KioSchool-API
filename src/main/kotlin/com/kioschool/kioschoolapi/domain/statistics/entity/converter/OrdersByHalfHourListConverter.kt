package com.kioschool.kioschoolapi.domain.statistics.entity.converter

import com.fasterxml.jackson.core.type.TypeReference
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.kioschool.kioschoolapi.domain.statistics.dto.OrdersByHalfHour
import jakarta.persistence.AttributeConverter
import jakarta.persistence.Converter

@Converter
class OrdersByHalfHourListConverter : AttributeConverter<List<OrdersByHalfHour>, String> {
    private val mapper = jacksonObjectMapper()

    override fun convertToDatabaseColumn(attribute: List<OrdersByHalfHour>?): String {
        return attribute?.let { mapper.writeValueAsString(it) } ?: "[]"
    }

    override fun convertToEntityAttribute(dbData: String?): List<OrdersByHalfHour> {
        return dbData?.let { mapper.readValue(it, object : TypeReference<List<OrdersByHalfHour>>() {}) } ?: emptyList()
    }
}
