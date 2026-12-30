package com.kioschool.kioschoolapi.domain.salesrecord.facade

import com.kioschool.kioschoolapi.domain.festivalpass.service.FestivalPassService
import com.kioschool.kioschoolapi.domain.salesrecord.dto.HalfHourlyMenuSalesDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.MenuSalesDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.SoldOutSummaryDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.SoldOutsDto
import com.kioschool.kioschoolapi.domain.salesrecord.service.SalesRecordService
import com.kioschool.kioschoolapi.domain.user.service.UserService
import com.kioschool.kioschoolapi.domain.workspace.service.WorkspaceService
import com.kioschool.kioschoolapi.global.common.util.BusinessPeriod
import org.springframework.stereotype.Component
import java.time.LocalDate

@Component
class SalesRecordFacade(
    private val userService: UserService,
    private val workspaceService: WorkspaceService,
    private val festivalPassService: FestivalPassService,
    private val salesRecordService: SalesRecordService
) {
    fun getMenuSales(username: String, workspaceId: Long, startDate: LocalDate, endDate: LocalDate): MenuSalesDto {
        workspaceService.checkAccessible(username, workspaceId)
        return salesRecordService.getMenuSales(workspaceId, BusinessPeriod(startDate, endDate))
    }

    fun getHalfHourlyMenuSales(username: String, workspaceId: Long, date: LocalDate): HalfHourlyMenuSalesDto {
        workspaceService.checkAccessible(username, workspaceId)
        checkUnlocked(username, workspaceId, date)
        return salesRecordService.getHalfHourlyMenuSales(workspaceId, date)
    }

    fun getSoldOutSummary(username: String, workspaceId: Long, date: LocalDate): SoldOutSummaryDto {
        workspaceService.checkAccessible(username, workspaceId)
        return salesRecordService.getSoldOutSummary(workspaceId, date)
    }

    fun getSoldOuts(username: String, workspaceId: Long, startDate: LocalDate, endDate: LocalDate): SoldOutsDto {
        workspaceService.checkAccessible(username, workspaceId)
        val period = BusinessPeriod(startDate, endDate)
        // 패스는 시즌마다 사므로 시작일의 패스로 다음 시즌까지 열리면 안 된다
        checkUnlocked(username, workspaceId, startDate)
        checkUnlocked(username, workspaceId, endDate)
        return salesRecordService.getSoldOuts(workspaceId, period)
    }

    private fun checkUnlocked(username: String, workspaceId: Long, date: LocalDate) {
        festivalPassService.checkUnlocked(
            userService.getUser(username),
            workspaceService.getWorkspace(workspaceId),
            date
        )
    }
}
