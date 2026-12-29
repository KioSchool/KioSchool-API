package com.kioschool.kioschoolapi.domain.user.dto

import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.kioschool.kioschoolapi.domain.user.dto.common.UserDto
import com.kioschool.kioschoolapi.factory.SampleEntity
import com.kioschool.kioschoolapi.global.configuration.CacheConfiguration
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain

class UserDtoJsonTest : DescribeSpec({
    val objectMapper = jacksonObjectMapper().registerModule(JavaTimeModule())
    val serializer = CacheConfiguration.cacheValueSerializer()

    describe("festivalPass") {
        it("축제 패스를 채우지 않으면 JSON에 칸이 없다") {
            val json = objectMapper.writeValueAsString(UserDto.of(SampleEntity.user))

            objectMapper.readTree(json).has("festivalPass") shouldBe false
        }

        // 칸을 빼고 쓰므로 지금 쓴 캐시의 모양이 배포 전 캐시의 모양과 같다.
        it("옛 캐시처럼 칸이 없는 JSON도 읽는다") {
            val dto = UserDto.of(SampleEntity.user)
            val cached = serializer.serialize(dto)!!

            String(cached) shouldNotContain "festivalPass"
            val restored = serializer.deserialize(cached) as UserDto
            restored.festivalPass shouldBe null
            restored shouldBe dto
        }
    }
})
