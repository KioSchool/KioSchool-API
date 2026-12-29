package com.kioschool.kioschoolapi.domain.recap.service

import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import org.springframework.data.redis.core.RedisTemplate
import org.springframework.data.redis.core.ValueOperations
import org.springframework.stereotype.Component
import java.time.Duration
import java.time.LocalDate

/** 포스터는 그릴 때마다 돈이 든다. 프로그램이 잘못돼 끝없이 그리는 일을 하루 300장에서 막는다. */
@Component
class RecapDrawingLimit(
    private val valueOperations: ValueOperations<String, Int>,
    private val redisTemplate: RedisTemplate<String, Int>
) {
    /** 그리기 전에 부른다. 오늘 그린 장수를 준다. Redis가 안 되면 그리지 않도록 예외를 그대로 둔다. */
    fun add(count: Int, today: LocalDate): Long {
        val key = "recap:drawings:$today"
        val drawn = valueOperations.increment(key, count.toLong())!!
        redisTemplate.expire(key, Duration.ofDays(2))
        if (drawn > DAILY_LIMIT) {
            valueOperations.decrement(key, count.toLong())
            throw CustomException(ErrorCode.RECAP_DRAWING_LIMIT_EXCEEDED)
        }
        return drawn
    }

    companion object {
        private const val DAILY_LIMIT = 300
    }
}
