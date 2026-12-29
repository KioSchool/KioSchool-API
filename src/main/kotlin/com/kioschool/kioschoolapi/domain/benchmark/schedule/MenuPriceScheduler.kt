package com.kioschool.kioschoolapi.domain.benchmark.schedule

import com.kioschool.kioschoolapi.domain.benchmark.facade.BenchmarkFacade
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import java.time.LocalDate

@Component
class MenuPriceScheduler(
    private val benchmarkFacade: BenchmarkFacade
) {
    private val log = LoggerFactory.getLogger(javaClass)

    // 전날 통계(09:05)로 비교할 날을 고르므로 그 뒤에 돈다
    @Scheduled(cron = "0 15 9 * * *", zone = "Asia/Seoul")
    fun refresh() {
        repeat(MAX_ATTEMPTS) { attempt ->
            try {
                benchmarkFacade.refreshMenuPrices(LocalDate.now())
                return
            } catch (e: Exception) {
                log.warn("메뉴 가격 계산 ${attempt + 1}/${MAX_ATTEMPTS}번째 실패", e)
            }
        }
        log.error("메뉴 가격을 다시 계산하지 못해 어제 값을 그대로 씁니다")
    }

    companion object {
        private const val MAX_ATTEMPTS = 3
    }
}
