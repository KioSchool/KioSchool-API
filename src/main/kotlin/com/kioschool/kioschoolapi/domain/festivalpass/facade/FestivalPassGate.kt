package com.kioschool.kioschoolapi.domain.festivalpass.facade

import com.kioschool.kioschoolapi.domain.festivalpass.service.FestivalPassService
import com.kioschool.kioschoolapi.domain.user.service.UserService
import com.kioschool.kioschoolapi.domain.workspace.entity.Workspace
import com.kioschool.kioschoolapi.domain.workspace.service.WorkspaceService
import com.kioschool.kioschoolapi.global.common.util.BusinessPeriod
import org.springframework.stereotype.Component
import java.time.LocalDate

/** 축제 패스가 필요한 주소의 Facade가 기록을 읽기 전에 부른다. 무료로 바꾸려면 이 호출을 checkAccessible로 바꾼다. */
@Component
class FestivalPassGate(
    private val userService: UserService,
    private val workspaceService: WorkspaceService,
    private val festivalPassService: FestivalPassService
) {
    /** 들어갈 수 있는 주점인지, 보려는 날짜에 쓸 수 있는 패스가 있는지 확인하고 그 주점을 준다. */
    fun open(username: String, workspaceId: Long, date: LocalDate): Workspace =
        open(username, workspaceId, listOf(date))

    // 패스는 시즌마다 사므로 시작일의 패스로 다음 시즌까지 열리면 안 된다
    fun open(username: String, workspaceId: Long, period: BusinessPeriod): Workspace =
        open(username, workspaceId, listOf(period.startDate, period.endDate))

    private fun open(username: String, workspaceId: Long, dates: List<LocalDate>): Workspace {
        workspaceService.checkAccessible(username, workspaceId)
        val workspace = workspaceService.getWorkspace(workspaceId)
        val user = userService.getUser(username)
        dates.forEach { festivalPassService.checkUnlocked(user, workspace, it) }
        return workspace
    }
}
