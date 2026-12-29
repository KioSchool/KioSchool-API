package com.kioschool.kioschoolapi.domain.salesrecord.service

import com.kioschool.kioschoolapi.domain.changelog.repository.ChangeLogRepository
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalDayDto
import com.kioschool.kioschoolapi.domain.order.entity.Order
import com.kioschool.kioschoolapi.domain.order.repository.OrderRepository
import com.kioschool.kioschoolapi.domain.salesrecord.dto.HalfHourlyMenuSalesDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.MenuPairsDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.MenuSalesDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.ServingTimesDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.SoldOutDayDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.SoldOutSummaryDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.SoldOutsDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.TableUsageDto
import com.kioschool.kioschoolapi.domain.statistics.service.ServedTimeReader
import com.kioschool.kioschoolapi.domain.workspace.entity.Workspace
import com.kioschool.kioschoolapi.global.common.util.BusinessDay
import com.kioschool.kioschoolapi.global.common.util.BusinessPeriod
import org.springframework.stereotype.Service
import java.time.LocalDate
import java.time.LocalDateTime

@Service
class SalesRecordService(
    private val orderRepository: OrderRepository,
    private val changeLogRepository: ChangeLogRepository,
    private val servedTimeReader: ServedTimeReader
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
        val orders = findOrders(workspaceId, BusinessPeriod(date, date))
        return SoldOutCalculator.summarize(getSoldOutDay(workspaceId, date, orders), orders.size)
    }

    fun getTableUsage(workspace: Workspace, date: LocalDate, now: LocalDateTime): TableUsageDto {
        val tableCountLogs = changeLogRepository.findTableCountLogsSince(workspace.id, BusinessDay.startOf(date))
        return TableUsageCalculator.calculate(
            date,
            findOrders(workspace.id, BusinessPeriod(date, date)),
            TableCountHistory(tableCountLogs, workspace.tableCount),
            now
        )
    }

    fun getServingTimes(workspaceId: Long, date: LocalDate): ServingTimesDto {
        val orders = findOrders(workspaceId, BusinessPeriod(date, date))
        return ServingTimesCalculator.calculate(date, orders, servedTimeReader.findServedTimes(workspaceId, date, orders))
    }

    fun getMenuPairs(workspaceId: Long, period: BusinessPeriod): MenuPairsDto =
        MenuPairsCalculator.calculate(findOrders(workspaceId, period))

    /** 준비할 개수의 바탕이 될 그날의 기록. 주문이 없으면 null. */
    fun getPrepBase(workspaceId: Long, day: FestivalDayDto): PrepBase? {
        val orders = findOrders(workspaceId, BusinessPeriod(day.date, day.date))
        if (orders.isEmpty()) return null

        return PrepBase(day.date, day.closed, orders, getSoldOutDay(workspaceId, day.date, orders).items)
    }

    private fun getSoldOutDay(workspaceId: Long, date: LocalDate, orders: List<Order>): SoldOutDayDto {
        val period = BusinessPeriod(date, date)
        val statusLogs = changeLogRepository.findProductStatusLogs(workspaceId, period.startAt, period.endAt)
        return SoldOutCalculator.calculate(date, orders, statusLogs)
    }

    private fun findOrders(workspaceId: Long, period: BusinessPeriod): List<Order> =
        orderRepository.findValidOrders(workspaceId, period.startAt, period.endAt)
}
