package com.kioschool.kioschoolapi.domain.recap.schedule

import com.kioschool.kioschoolapi.domain.recap.facade.RecapRegistrar
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import java.time.LocalDateTime

@Component
class RecapScheduler(
    private val recapRegistrar: RecapRegistrar
) {
    private val log = LoggerFactory.getLogger(javaClass)

    // 9시에 안 끝난 테이블이 정리되고 9시 5~15분에 통계가 계산된 뒤에 시작한다
    @Scheduled(cron = "0 20 9 * * *", zone = "Asia/Seoul")
    fun registerEnded() {
        repeat(MAX_ATTEMPTS) { attempt ->
            try {
                recapRegistrar.registerEnded(LocalDateTime.now())
                return
            } catch (e: Exception) {
                log.warn("RECAP 등록 ${attempt + 1}/${MAX_ATTEMPTS}번째 실패", e)
            }
        }
        log.error("RECAP을 등록하지 못했습니다. 내일 일주일 전 축제까지 다시 봅니다")
    }

    companion object {
        private const val MAX_ATTEMPTS = 3
    }
}
