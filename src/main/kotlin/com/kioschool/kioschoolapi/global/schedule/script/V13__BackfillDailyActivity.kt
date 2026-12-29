package com.kioschool.kioschoolapi.global.schedule.script

import com.kioschool.kioschoolapi.domain.statistics.repository.DailyOrderStatisticRepository
import com.kioschool.kioschoolapi.domain.statistics.service.StatisticsCalculator
import com.kioschool.kioschoolapi.global.schedule.Runnable
import jakarta.persistence.EntityManager
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import java.time.LocalDateTime

/**
 * 영업 기록 칸(첫 주문·마지막 주문 등)이 생기기 전의 일별 통계를 채운다.
 * 다른 값은 그대로 두며, 화면의 "최종 업데이트"인 updatedAt도 원래 값으로 되돌린다.
 */
@Component
class V13__BackfillDailyActivity(
    private val dailyOrderStatisticRepository: DailyOrderStatisticRepository,
    private val statisticsCalculator: StatisticsCalculator,
    private val entityManager: EntityManager
) : Runnable {
    private val logger = LoggerFactory.getLogger(javaClass)

    companion object {
        private const val BATCH_SIZE = 50
    }

    override fun run() {
        logger.info("Starting BackfillDailyActivity script...")

        var updated = 0
        var failed = 0

        dailyOrderStatisticRepository.findIdsWithoutActivity().chunked(BATCH_SIZE).forEach { ids ->
            val originalUpdatedAts = mutableMapOf<Long, LocalDateTime>()

            dailyOrderStatisticRepository.findAllById(ids).forEach { statistic ->
                try {
                    val originalUpdatedAt = statistic.updatedAt!!
                    val activity = statisticsCalculator.calculateActivity(
                        statistic.workspace.id,
                        statistic.referenceDate
                    )
                    statistic.applyActivity(activity)
                    originalUpdatedAts[statistic.id] = originalUpdatedAt
                    updated++
                } catch (e: Exception) {
                    failed++
                    logger.error("Failed to backfill activity for daily statistic ${statistic.id}", e)
                }
            }

            // flush하면 updatedAt이 지금으로 바뀌므로 그 뒤에 되돌린다
            entityManager.flush()
            originalUpdatedAts.forEach { (id, updatedAt) ->
                dailyOrderStatisticRepository.restoreUpdatedAt(id, updatedAt)
            }
            entityManager.clear()
        }

        logger.info("Completed BackfillDailyActivity script. Updated=$updated, Failed=$failed")
    }
}
