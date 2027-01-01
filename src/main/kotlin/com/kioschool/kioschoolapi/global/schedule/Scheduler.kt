package com.kioschool.kioschoolapi.global.schedule

import com.kioschool.kioschoolapi.domain.insight.service.DailyInsightCardGenerationService
import com.kioschool.kioschoolapi.domain.order.entity.GhostType
import com.kioschool.kioschoolapi.domain.order.repository.OrderSessionRepository
import com.kioschool.kioschoolapi.domain.order.service.OrderService
import com.kioschool.kioschoolapi.domain.statistics.entity.DailyOrderStatistic
import com.kioschool.kioschoolapi.domain.statistics.repository.DailyOrderStatisticRepository
import com.kioschool.kioschoolapi.domain.statistics.service.StatisticsCalculator
import com.kioschool.kioschoolapi.domain.workspace.repository.WorkspaceRepository
import com.kioschool.kioschoolapi.domain.workspace.repository.WorkspaceTableRepository
import com.kioschool.kioschoolapi.global.common.enums.OrderStatus
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.transaction.support.TransactionTemplate
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

@Component
class Scheduler(
    private val orderService: OrderService,
    private val orderSessionRepository: OrderSessionRepository,
    private val workspaceTableRepository: WorkspaceTableRepository,
    private val workspaceRepository: WorkspaceRepository,
    private val statisticsCalculator: StatisticsCalculator,
    private val dailyOrderStatisticRepository: DailyOrderStatisticRepository,
    private val dailyInsightCardGenerationService: DailyInsightCardGenerationService,
    private val transactionTemplate: TransactionTemplate
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @Scheduled(cron = "0 0 9 * * *", zone = "Asia/Seoul")
    fun resetAllOrderNumber() {
        orderService.resetAllOrderNumber()
    }

    // 주점마다 따로 저장한다. 한 트랜잭션으로 묶으면 한 곳의 DB 오류로 모든 주점이 되돌아가고, 다시 시도해도 저장되지 않는다.
    @Scheduled(cron = "0 0 9 * * *", zone = "Asia/Seoul")
    fun resetAllOrderSession() {
        val maxRetries = 3
        var lastException: Exception? = null

        repeat(maxRetries) { attempt ->
            val failedWorkspaceIds = mutableListOf<Long>()
            try {
                findWorkspaceIdsToReset().forEach { workspaceId ->
                    try {
                        transactionTemplate.executeWithoutResult { resetOrderSessions(workspaceId) }
                    } catch (e: Exception) {
                        lastException = e
                        failedWorkspaceIds.add(workspaceId)
                    }
                }
                if (failedWorkspaceIds.isEmpty()) return
            } catch (e: Exception) {
                lastException = e
            }
            log.warn("resetAllOrderSession attempt ${attempt + 1}/$maxRetries failed: workspaceIds=$failedWorkspaceIds, ${lastException?.message}")
        }

        log.error("resetAllOrderSession failed after $maxRetries attempts", lastException)
    }

    private fun findWorkspaceIdsToReset(): Set<Long> =
        orderSessionRepository.findAllByEndAtIsNull().map { it.workspace.id }.toSet() +
            workspaceTableRepository.findAllByOrderSessionIsNotNull().map { it.workspace.id }

    private fun resetOrderSessions(workspaceId: Long) {
        val notEndedOrderSessions = orderSessionRepository.findAllByWorkspaceIdAndEndAtIsNull(workspaceId)
        val workspaceTables = workspaceTableRepository.findAllByWorkspaceIdAndOrderSessionIsNotNull(workspaceId)

        notEndedOrderSessions.forEach { orderSession ->
            val orders = orderService.getAllOrdersByOrderSession(orderSession)
            val validOrders = orders.filter { it.status != OrderStatus.CANCELLED }

            if (validOrders.isEmpty()) {
                orderSession.endAt = orderSession.expectedEndAt ?: LocalDateTime.now()
                orderSession.ghostType = GhostType.BATCH
            } else {
                val lastOrder = validOrders.maxByOrNull { it.createdAt ?: LocalDateTime.MIN }
                orderSession.endAt = lastOrder?.createdAt ?: LocalDateTime.now()
                orderSession.totalOrderPrice = validOrders.sumOf { it.totalPrice.toLong() }
                orderSession.orderCount = validOrders.size
                orderSession.ghostType = GhostType.NONE

                if (orderSession.customerName == null) {
                    orderSession.customerName = validOrders.first().customerName
                }
            }

            val start = orderSession.createdAt ?: orderSession.endAt!!
            orderSession.usageTime = ChronoUnit.MINUTES.between(start, orderSession.endAt).toInt()

            orderSessionRepository.save(orderSession)
        }

        workspaceTables.forEach { table ->
            table.orderSession = null
            workspaceTableRepository.save(table)
        }
    }

    @Scheduled(cron = "0 10 9 * * *", zone = "Asia/Seoul")
    fun generateDailyInsightCards() {
        val maxRetries = 3
        repeat(maxRetries) { attempt ->
            try {
                dailyInsightCardGenerationService.generateForDate(LocalDate.now().minusDays(1))
                return
            } catch (e: Exception) {
                log.warn("generateDailyInsightCards attempt ${attempt + 1}/$maxRetries failed: ${e.message}")
            }
        }
        log.error("generateDailyInsightCards failed after $maxRetries attempts")
    }

    // 주점마다 따로 저장한다. 한 트랜잭션으로 묶으면 한 곳의 DB 오류로 그날 통계가 모두 되돌아간다.
    @Scheduled(cron = "0 5 9 * * *", zone = "Asia/Seoul")
    fun generateDailyStatistics() {
        val referenceDate = LocalDate.now().minusDays(1)

        workspaceRepository.findAll().forEach { workspace ->
            try {
                transactionTemplate.executeWithoutResult { generateDailyStatistic(workspace.id, referenceDate) }
            } catch (e: Exception) {
                log.error("Failed to generate daily statistics for workspace ${workspace.id}", e)
            }
        }
    }

    private fun generateDailyStatistic(workspaceId: Long, referenceDate: LocalDate) {
        if (dailyOrderStatisticRepository.findByWorkspaceIdAndReferenceDate(workspaceId, referenceDate).isPresent) return

        val statistic = statisticsCalculator.calculate(workspaceId, referenceDate)
        if (statistic.isIdleDay()) return
        if (statistic.totalOrders < DailyOrderStatistic.MIN_ORDERS_FOR_CALENDAR) {
            statistic.excludedFromCalendar = true
        }
        dailyOrderStatisticRepository.save(statistic)
    }
}

