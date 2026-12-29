package com.kioschool.kioschoolapi.domain.recap.service

import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.mockk.*
import org.springframework.data.redis.core.RedisTemplate
import org.springframework.data.redis.core.ValueOperations
import java.time.Duration
import java.time.LocalDate

class RecapDrawingLimitTest : DescribeSpec({
    val valueOperations = mockk<ValueOperations<String, Int>>()
    val redisTemplate = mockk<RedisTemplate<String, Int>>()
    val sut = RecapDrawingLimit(valueOperations, redisTemplate)
    val today = LocalDate.of(2027, 5, 23)
    val key = "recap:drawings:2027-05-23"

    beforeEach { every { redisTemplate.expire(key, any<Duration>()) } returns true }
    afterEach { clearAllMocks() }

    it("하루 300장까지 받고 오늘 그린 수를 준다") {
        every { valueOperations.increment(key, 6) } returns 300

        sut.add(6, today) shouldBe 300

        verify { redisTemplate.expire(key, Duration.ofDays(2)) }
    }

    it("넘으면 거절하고, 거절한 장수는 세지 않는다") {
        every { valueOperations.increment(key, 6) } returns 301
        every { valueOperations.decrement(key, 6) } returns 295

        shouldThrow<CustomException> { sut.add(6, today) }.errorCode shouldBe ErrorCode.RECAP_DRAWING_LIMIT_EXCEEDED

        verify { valueOperations.decrement(key, 6) }
    }
})
