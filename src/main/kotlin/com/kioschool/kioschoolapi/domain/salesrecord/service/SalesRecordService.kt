package com.kioschool.kioschoolapi.domain.salesrecord.service

import com.kioschool.kioschoolapi.domain.order.entity.Order
import com.kioschool.kioschoolapi.domain.order.repository.OrderRepository
import com.kioschool.kioschoolapi.domain.salesrecord.dto.HalfHourlyMenuSalesDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.MenuSalesDto
import com.kioschool.kioschoolapi.global.common.util.BusinessPeriod
import org.springframework.stereotype.Service
import java.time.LocalDate

@Service
class SalesRecordService(
    private val orderRepository: OrderRepository
) {
    fun getMenuSales(workspaceId: Long, period: BusinessPeriod): MenuSalesDto =
        MenuSalesCalculator.calculate(findOrders(workspaceId, period))

    fun getHalfHourlyMenuSales(workspaceId: Long, date: LocalDate): HalfHourlyMenuSalesDto =
        MenuSalesCalculator.calculateHalfHourly(date, findOrders(workspaceId, BusinessPeriod(date, date)))

    private fun findOrders(workspaceId: Long, period: BusinessPeriod): List<Order> =
        orderRepository.findValidOrders(workspaceId, period.startAt, period.endAt)
}
