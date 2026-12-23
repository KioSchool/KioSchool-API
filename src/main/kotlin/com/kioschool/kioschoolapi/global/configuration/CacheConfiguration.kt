package com.kioschool.kioschoolapi.global.configuration

import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.jsontype.BasicPolymorphicTypeValidator
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule
import com.fasterxml.jackson.module.kotlin.KotlinModule
import com.kioschool.kioschoolapi.global.cache.constant.CacheNames
import com.kioschool.kioschoolapi.global.cache.handler.RedisCacheErrorHandler
import org.springframework.cache.CacheManager
import org.springframework.cache.annotation.CachingConfigurer
import org.springframework.cache.annotation.EnableCaching
import org.springframework.cache.interceptor.CacheErrorHandler
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.data.redis.cache.RedisCacheConfiguration
import org.springframework.data.redis.cache.RedisCacheManager
import org.springframework.data.redis.connection.RedisConnectionFactory
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer
import org.springframework.data.redis.serializer.RedisSerializationContext
import org.springframework.data.redis.serializer.StringRedisSerializer
import org.springframework.data.redis.cache.CacheStatisticsCollector
import org.springframework.data.redis.cache.RedisCache
import org.springframework.data.redis.cache.RedisCacheWriter
import java.time.Duration

@EnableCaching
@Configuration
class CacheConfiguration : CachingConfigurer {

    // 캐시 계층(Redis) 장애가 요청을 500으로 만들지 않고 원본 조회로 폴백되도록 한다.
    override fun errorHandler(): CacheErrorHandler = RedisCacheErrorHandler()

    class CustomRedisCacheManager(
        cacheWriter: RedisCacheWriter,
        defaultCacheConfiguration: RedisCacheConfiguration,
        initialCacheConfigurations: Map<String, RedisCacheConfiguration>
    ) : RedisCacheManager(cacheWriter, defaultCacheConfiguration, initialCacheConfigurations) {

        override fun createRedisCache(name: String, cacheConfig: RedisCacheConfiguration?): RedisCache {
            var finalName = name
            var finalConfig = cacheConfig ?: defaultCacheConfiguration
            
            if (name.contains("#")) {
                val parts = name.split("#")
                if (parts.size == 2) {
                    finalName = parts[0]
                    val ttlDuration = parseDuration(parts[1])
                    if (ttlDuration != null) {
                        finalConfig = finalConfig.entryTtl(ttlDuration)
                    }
                }
            }
            return super.createRedisCache(finalName, finalConfig)
        }

        private fun parseDuration(ttlString: String): Duration? {
            return when {
                ttlString.endsWith("s", ignoreCase = true) -> {
                    ttlString.dropLast(1).toLongOrNull()?.let { Duration.ofSeconds(it) }
                }
                ttlString.endsWith("m", ignoreCase = true) -> {
                    ttlString.dropLast(1).toLongOrNull()?.let { Duration.ofMinutes(it) }
                }
                ttlString.endsWith("h", ignoreCase = true) -> {
                    ttlString.dropLast(1).toLongOrNull()?.let { Duration.ofHours(it) }
                }
                else -> {
                    ttlString.toLongOrNull()?.let { Duration.ofMinutes(it) } // 기본 분 단위
                }
            }
        }
    }

    companion object {
        fun cacheValueSerializer(): GenericJackson2JsonRedisSerializer {
            val objectMapper = ObjectMapper().apply {
                registerModule(JavaTimeModule())
                registerModule(KotlinModule.Builder().build())
                activateDefaultTyping(
                    BasicPolymorphicTypeValidator.builder()
                        .allowIfBaseType(Any::class.java)
                        .build(),
                    ObjectMapper.DefaultTyping.EVERYTHING
                )
                // 배포 사이에 DTO 필드가 빠져도 이전 버전이 쓴 캐시를 읽을 수 있게 한다.
                configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
            }
            return GenericJackson2JsonRedisSerializer(objectMapper)
        }
    }

    @Bean
    fun cacheManager(redisConnectionFactory: RedisConnectionFactory): CacheManager {
        val redisCacheConfiguration = RedisCacheConfiguration.defaultCacheConfig()
            .serializeKeysWith(
                RedisSerializationContext.SerializationPair.fromSerializer(
                    StringRedisSerializer()
                )
            )
            .serializeValuesWith(
                RedisSerializationContext.SerializationPair.fromSerializer(
                    cacheValueSerializer()
                )
            )
            // 주점·상품·카테고리는 쓸 때 비우므로 TTL은 비우기를 놓쳤을 때의 안전망이다.
            // 2026-11~12 prod 요청 30일을 다시 돌려 보면 5분이 30분 적중률의 대부분을 지킨다(주점 92%→85%).
            .entryTtl(Duration.ofMinutes(5))

        val cacheConfigurations = CacheNames.ALL.associateWith { redisCacheConfiguration } + mapOf(
            // 손님 대기 화면이 5초마다 조회해서 1분이어도 대부분 캐시에서 나간다. 옛 상태를 보는 시간을 1분 안으로 묶는다.
            CacheNames.ORDERS to redisCacheConfiguration.entryTtl(Duration.ofMinutes(1)),
            // 지난 날 통계는 한 번 계산하면 그대로고, 인사이트 카드는 하루 한 번 생성할 때 비운다.
            CacheNames.HISTORY_STATISTICS to redisCacheConfiguration.entryTtl(Duration.ofMinutes(30)),
            CacheNames.INSIGHT_CARD to redisCacheConfiguration.entryTtl(Duration.ofMinutes(30)),
        )

        // 통계를 켜야 cache.gets{result=hit|miss} 메트릭에 값이 찬다 (꺼져 있으면 항상 0)
        val cacheWriter = RedisCacheWriter.nonLockingRedisCacheWriter(redisConnectionFactory)
            .withStatisticsCollector(CacheStatisticsCollector.create())
        return CustomRedisCacheManager(cacheWriter, redisCacheConfiguration, cacheConfigurations)
    }
}