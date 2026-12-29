package com.kioschool.kioschoolapi.domain.salesrecord.service

import com.kioschool.kioschoolapi.domain.changelog.repository.ChangeLogRepository
import com.kioschool.kioschoolapi.domain.order.entity.Order
import com.kioschool.kioschoolapi.domain.order.repository.OrderRepository
import com.kioschool.kioschoolapi.domain.salesrecord.dto.HalfHourlyMenuSalesDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.MenuSalesDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.SoldOutSummaryDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.SoldOutsDto
import com.kioschool.kioschoolapi.global.common.util.BusinessDay
import com.kioschool.kioschoolapi.global.common.util.BusinessPeriod
import org.springframework.stereotype.Service
import java.time.LocalDate

@Service
class SalesRecordService(
    private val orderRepository: OrderRepository,
    private val changeLogRepository: ChangeLogRepository
) {
    fun getMenuSales(workspaceId: Long, period: BusinessPeriod): MenuSalesDto =
        MenuSalesCalculator.calculate(findOrders(workspaceId, period))

    fun getHalfHourlyMenuSales(workspaceId: Long, date: LocalDate): HalfHourlyMenuSalesDto =
        MenuSalesCalculator.calculateHalfHourly(date, findOrders(workspaceId, BusinessPeriod(date, date)))

    fun getSoldOuts(workspaceId: Long, period: BusinessPeriod): SoldOutsDto {
        val orders = findOrders(workspaceId, period).groupBy { BusinessDay.of(it.createdAt!!) }
        val statusLogs = changeLogRepository.findProductStatusLogs(workspaceId, period.startAt, period.endAt)
            .groupBy { BusinessDay.of(it.createdAt!!) }

        return SoldOutsDto(
            period.dates.map { SoldOutCalculator.calculate(it, orders[it].orEmpty(), statusLogs[it].orEmpty()) }
        )
    }

    fun getSoldOutSummary(workspaceId: Long, date: LocalDate): SoldOutSummaryDto {
        val period = BusinessPeriod(date, date)
        val orders = findOrders(workspaceId, period)
        val statusLogs = changeLogRepository.findProductStatusLogs(workspaceId, period.startAt, period.endAt)

        return SoldOutCalculator.summarize(SoldOutCalculator.calculate(date, orders, statusLogs), orders.size)
    }

    private fun findOrders(workspaceId: Long, period: BusinessPeriod): List<Order> =
        orderRepository.findValidOrders(workspaceId, period.startAt, period.endAt)
}
