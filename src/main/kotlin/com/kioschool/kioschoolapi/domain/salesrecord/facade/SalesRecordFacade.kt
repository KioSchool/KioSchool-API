package com.kioschool.kioschoolapi.domain.salesrecord.facade

import com.kioschool.kioschoolapi.domain.festivalpass.facade.FestivalPassGate
import com.kioschool.kioschoolapi.domain.menuname.service.MenuNameService
import com.kioschool.kioschoolapi.domain.salesrecord.dto.HalfHourlyMenuSalesDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.MenuPairsDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.MenuSalesDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.ServingTimesDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.SoldOutSummaryDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.SoldOutsDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.TableUsageDto
import com.kioschool.kioschoolapi.domain.salesrecord.service.SalesRecordService
import com.kioschool.kioschoolapi.domain.workspace.service.WorkspaceService
import com.kioschool.kioschoolapi.global.common.util.BusinessPeriod
import org.springframework.stereotype.Component
import java.time.LocalDate
import java.time.LocalDateTime

@Component
class SalesRecordFacade(
    private val workspaceService: WorkspaceService,
    private val festivalPassGate: FestivalPassGate,
    private val salesRecordService: SalesRecordService,
    private val menuNameService: MenuNameService
) {
    fun getMenuSales(username: String, workspaceId: Long, startDate: LocalDate, endDate: LocalDate): MenuSalesDto {
        workspaceService.checkAccessible(username, workspaceId)
        val sales = salesRecordService.getMenuSales(workspaceId, BusinessPeriod(startDate, endDate))
        val dictionary = menuNameService.getDictionary(sales.menus.map { it.name })
        return sales.copy(menus = sales.menus.map { it.copy(kind = dictionary.find(it.name)?.kind) })
    }

    fun getHalfHourlyMenuSales(username: String, workspaceId: Long, date: LocalDate): HalfHourlyMenuSalesDto {
        festivalPassGate.open(username, workspaceId, date)
        return salesRecordService.getHalfHourlyMenuSales(workspaceId, date)
    }

    fun getSoldOutSummary(username: String, workspaceId: Long, date: LocalDate): SoldOutSummaryDto {
        workspaceService.checkAccessible(username, workspaceId)
        return salesRecordService.getSoldOutSummary(workspaceId, date)
    }

    fun getSoldOuts(username: String, workspaceId: Long, startDate: LocalDate, endDate: LocalDate): SoldOutsDto {
        val period = BusinessPeriod(startDate, endDate)
        festivalPassGate.open(username, workspaceId, period)
        return salesRecordService.getSoldOuts(workspaceId, period)
    }

    fun getTableUsage(username: String, workspaceId: Long, date: LocalDate): TableUsageDto {
        val workspace = festivalPassGate.open(username, workspaceId, date)
        return salesRecordService.getTableUsage(workspace, date, LocalDateTime.now())
    }

    fun getServingTimes(username: String, workspaceId: Long, date: LocalDate): ServingTimesDto {
        festivalPassGate.open(username, workspaceId, date)
        return salesRecordService.getServingTimes(workspaceId, date)
    }

    fun getMenuPairs(username: String, workspaceId: Long, period: BusinessPeriod): MenuPairsDto {
        festivalPassGate.open(username, workspaceId, period)
        val sales = salesRecordService.getMenuPairs(workspaceId, period)
        val dictionary = menuNameService.getDictionary(sales.pairs.flatMap { it.products }.map { it.name }.toSet())
        return sales.copy(
            pairs = sales.pairs.map { pair ->
                pair.copy(products = pair.products.map { it.copy(kind = dictionary.find(it.name)?.kind) })
            }
        )
    }
}
