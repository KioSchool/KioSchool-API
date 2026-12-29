package com.kioschool.kioschoolapi.domain.workspace.facade

import com.kioschool.kioschoolapi.domain.account.dto.common.AccountDto
import com.kioschool.kioschoolapi.domain.account.event.AccountChangedEvent
import com.kioschool.kioschoolapi.domain.account.event.AccountSnapshot
import com.kioschool.kioschoolapi.domain.changelog.repository.ChangeLogRepository
import com.kioschool.kioschoolapi.domain.email.service.EmailService
import com.kioschool.kioschoolapi.domain.festivalpass.service.FestivalPassService
import com.kioschool.kioschoolapi.domain.insight.repository.DailyInsightCardRepository
import com.kioschool.kioschoolapi.domain.order.repository.OrderRepository
import com.kioschool.kioschoolapi.domain.order.repository.OrderSessionRepository
import com.kioschool.kioschoolapi.domain.statistics.repository.DailyOrderStatisticRepository
import com.kioschool.kioschoolapi.domain.user.service.UserService
import com.kioschool.kioschoolapi.domain.workspace.dto.common.SuperAdminWorkspaceDto
import com.kioschool.kioschoolapi.domain.workspace.dto.common.TablePositionDto
import com.kioschool.kioschoolapi.domain.workspace.dto.common.TablePositionUpdateDto
import com.kioschool.kioschoolapi.domain.workspace.dto.common.WorkspaceAdminDetailDto
import com.kioschool.kioschoolapi.domain.workspace.dto.common.WorkspaceDto
import com.kioschool.kioschoolapi.domain.workspace.dto.common.WorkspaceTableDto
import com.kioschool.kioschoolapi.domain.workspace.dto.request.UpdateWorkspaceImageRequestBody
import com.kioschool.kioschoolapi.domain.workspace.entity.WorkspaceTable
import com.kioschool.kioschoolapi.domain.workspace.event.OrderSettingSnapshot
import com.kioschool.kioschoolapi.domain.workspace.event.WorkspaceOrderSettingChangedEvent
import com.kioschool.kioschoolapi.domain.workspace.event.WorkspacePostpaidSettingChangedEvent
import com.kioschool.kioschoolapi.domain.workspace.event.WorkspaceTableCountChangedEvent
import com.kioschool.kioschoolapi.domain.workspace.service.WorkspaceService
import com.kioschool.kioschoolapi.global.cache.constant.CacheNames
import com.kioschool.kioschoolapi.global.common.util.BusinessDay
import com.kioschool.kioschoolapi.global.discord.service.DiscordService
import org.slf4j.LoggerFactory
import org.springframework.cache.annotation.CacheEvict
import org.springframework.cache.annotation.Cacheable
import org.springframework.cache.annotation.Caching
import org.springframework.context.ApplicationEventPublisher
import org.springframework.data.domain.Page
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime
import org.springframework.web.multipart.MultipartFile

@Component
class WorkspaceFacade(
    val userService: UserService,
    val emailService: EmailService,
    val discordService: DiscordService,
    val workspaceService: WorkspaceService,
    val orderRepository: OrderRepository,
    val orderSessionRepository: OrderSessionRepository,
    val dailyOrderStatisticRepository: DailyOrderStatisticRepository,
    val dailyInsightCardRepository: DailyInsightCardRepository,
    val changeLogRepository: ChangeLogRepository,
    val eventPublisher: ApplicationEventPublisher,
    val festivalPassService: FestivalPassService
) {
    private val log = LoggerFactory.getLogger(javaClass)

    fun getAllWorkspaces(keyword: String?, page: Int, size: Int, updatedAfter: LocalDateTime? = null): Page<SuperAdminWorkspaceDto> {
        val schoolResolver = emailService.getSchoolResolver()
        return workspaceService.getAllWorkspaces(keyword, page, size, updatedAfter, schoolResolver.domainsMatching(keyword))
            .map { SuperAdminWorkspaceDto.of(it, schoolResolver.schoolOf(it.owner.email)) }
    }

    @Cacheable(cacheNames = [CacheNames.WORKSPACES], key = "#workspaceId")
    fun getWorkspace(workspaceId: Long): WorkspaceDto {
        return WorkspaceDto.of(workspaceService.getWorkspace(workspaceId))
    }

    fun getWorkspace(username: String, workspaceId: Long): WorkspaceDto {
        val user = userService.getUser(username)
        val workspace = workspaceService.getWorkspace(workspaceId)

        workspaceService.checkCanAccessWorkspace(user, workspace)

        return WorkspaceDto.of(workspace)
    }

    fun getWorkspaces(username: String): List<WorkspaceDto> {
        val user = userService.getUser(username)
        return user.getWorkspaces().map { WorkspaceDto.of(it) }
    }

    fun getWorkspaceAccount(workspaceId: Long): AccountDto? {
        val workspace = workspaceService.getWorkspace(workspaceId)
        val workspaceOwner = workspace.owner

        return workspaceOwner.account?.let { AccountDto.of(it) }
    }

    fun createWorkspace(username: String, name: String, description: String): WorkspaceDto {
        val user = userService.getUser(username)
        workspaceService.checkCanCreateWorkspace(user)

        val workspace = workspaceService.saveNewWorkspace(user, name, description)
        workspaceService.updateWorkspaceTables(workspace)
        discordService.sendWorkspaceCreate(workspace)

        return WorkspaceDto.of(
            workspace
        )
    }

    fun inviteWorkspace(
        hostUserName: String,
        workspaceId: Long,
        userLoginId: String
    ): WorkspaceDto {
        val hostUser = userService.getUser(hostUserName)
        val workspace = workspaceService.getWorkspace(workspaceId)
        workspaceService.checkCanInviteWorkspace(hostUser, workspace)

        val user = userService.getUser(userLoginId)
        return WorkspaceDto.of(workspaceService.inviteUserToWorkspace(workspace, user))
    }

    fun joinWorkspace(username: String, workspaceId: Long): WorkspaceDto {
        val user = userService.getUser(username)
        val workspace = workspaceService.getWorkspace(workspaceId)

        workspaceService.checkCanJoinWorkspace(user, workspace)
        workspaceService.addUserToWorkspace(workspace, user)

        return WorkspaceDto.of(
            workspace
        )
    }

    fun leaveWorkspace(username: String, workspaceId: Long): WorkspaceDto {
        val user = userService.getUser(username)
        val workspace = workspaceService.getWorkspace(workspaceId)

        return WorkspaceDto.of(workspaceService.removeUserFromWorkspace(workspace, user))
    }

    fun updateTableCount(username: String, workspaceId: Long, tableCount: Int): WorkspaceDto {
        val user = userService.getUser(username)
        val workspace = workspaceService.getWorkspace(workspaceId)

        workspaceService.checkCanAccessWorkspace(user, workspace)
        festivalPassService.checkTableCount(user, workspace, tableCount, BusinessDay.of(LocalDateTime.now()))
        val before = workspace.tableCount
        workspaceService.updateTableCount(workspace, tableCount)
        workspaceService.updateWorkspaceTables(workspace)
        eventPublisher.publishEvent(WorkspaceTableCountChangedEvent(workspace.id, before, tableCount))

        return WorkspaceDto.of(
            workspace
        )
    }

    fun updateIsOnboarding(username: String, workspaceId: Long, isOnboarding: Boolean): WorkspaceDto {
        val user = userService.getUser(username)
        val workspace = workspaceService.getWorkspace(workspaceId)

        workspaceService.checkCanAccessWorkspace(user, workspace)
        workspaceService.updateIsOnboarding(workspace, isOnboarding)

        return WorkspaceDto.of(
            workspace
        )
    }

    fun updateWorkspaceInfo(
        username: String,
        workspaceId: Long,
        name: String,
        description: String,
        notice: String,
    ): WorkspaceDto {
        val user = userService.getUser(username)
        val workspace = workspaceService.getWorkspace(workspaceId)

        workspaceService.checkCanAccessWorkspace(user, workspace)
        workspace.name = name
        workspace.description = description
        workspace.notice = notice

        return WorkspaceDto.of(workspaceService.saveWorkspace(workspace))
    }

    /** 경계가 없으면 업로드 실패 시 삭제만 확정된다. */
    @Transactional
    fun updateWorkspaceImage(
        username: String,
        workspaceId: Long,
        body: UpdateWorkspaceImageRequestBody,
        imageFiles: List<MultipartFile>,
    ): WorkspaceDto {
        val user = userService.getUser(username)
        val workspace = workspaceService.getWorkspace(workspaceId)

        workspaceService.checkCanAccessWorkspace(user, workspace)
        workspaceService.checkImagesBelongToWorkspace(workspace, body.imageIds)

        val slots = body.toSlots(imageFiles)

        val deleteImages = workspace.images.filter { !body.imageIds.contains(it.id) }
        workspaceService.deleteWorkspaceImages(workspace, deleteImages)

        return WorkspaceDto.of(workspaceService.applyImageSlots(workspace, slots))
    }

    fun getAllWorkspaceTables(username: String, workspaceId: Long): List<WorkspaceTableDto> {
        val user = userService.getUser(username)
        val workspace = workspaceService.getWorkspace(workspaceId)

        workspaceService.checkCanAccessWorkspace(user, workspace)

        return toTableDtos(workspaceService.getAllWorkspaceTables(workspace))
    }

    fun updateTablePosition(
        username: String,
        workspaceId: Long,
        tableId: Long,
        position: TablePositionDto?
    ): WorkspaceTableDto {
        val user = userService.getUser(username)
        val workspace = workspaceService.getWorkspace(workspaceId)

        workspaceService.checkCanAccessWorkspace(user, workspace)

        return toTableDto(
            workspaceService.updateTablePosition(workspace, tableId, position?.x, position?.y)
        )
    }

    fun updateTablePositions(
        username: String,
        workspaceId: Long,
        positions: List<TablePositionUpdateDto>
    ): List<WorkspaceTableDto> {
        val user = userService.getUser(username)
        val workspace = workspaceService.getWorkspace(workspaceId)

        workspaceService.checkCanAccessWorkspace(user, workspace)

        // 하나라도 실패하면 아무것도 저장되지 않는다. 응답은 GET /workspace/tables와 같은 뷰.
        workspaceService.updateTablePositions(workspace, positions)
        return toTableDtos(workspaceService.getAllWorkspaceTables(workspace))
    }

    fun resetTablePositions(username: String, workspaceId: Long): List<WorkspaceTableDto> {
        val user = userService.getUser(username)
        val workspace = workspaceService.getWorkspace(workspaceId)

        workspaceService.checkCanAccessWorkspace(user, workspace)

        // 쓰기는 tableCount 범위 밖 테이블까지 비운다(복구 경로). 응답은 GET과 같은 뷰를 준다.
        workspaceService.resetTablePositions(workspace)
        return toTableDtos(workspaceService.getAllWorkspaceTables(workspace))
    }

    fun updateOrderSetting(
        username: String,
        workspaceId: Long,
        useOrderSessionTimeLimit: Boolean,
        orderSessionTimeLimitMinutes: Long
    ): WorkspaceDto {
        val user = userService.getUser(username)
        val workspace = workspaceService.getWorkspace(workspaceId)

        workspaceService.checkCanAccessWorkspace(user, workspace)

        val setting = workspace.workspaceSetting
        val before = OrderSettingSnapshot(setting.useOrderSessionTimeLimit, setting.orderSessionTimeLimitMinutes)
        setting.useOrderSessionTimeLimit = useOrderSessionTimeLimit
        setting.orderSessionTimeLimitMinutes = orderSessionTimeLimitMinutes

        val saved = workspaceService.saveWorkspace(workspace)
        eventPublisher.publishEvent(
            WorkspaceOrderSettingChangedEvent(
                workspace.id,
                before,
                OrderSettingSnapshot(useOrderSessionTimeLimit, orderSessionTimeLimitMinutes)
            )
        )
        return WorkspaceDto.of(saved)
    }

    fun updatePostpaidSetting(username: String, workspaceId: Long, usePostpaid: Boolean): WorkspaceDto {
        val user = userService.getUser(username)
        val workspace = workspaceService.getWorkspace(workspaceId)

        workspaceService.checkCanAccessWorkspace(user, workspace)

        val setting = workspace.workspaceSetting
        val before = setting.usePostpaid
        setting.usePostpaid = usePostpaid

        val saved = workspaceService.saveWorkspace(workspace)
        eventPublisher.publishEvent(WorkspacePostpaidSettingChangedEvent(workspace.id, before, usePostpaid))
        return WorkspaceDto.of(saved)
    }

    fun updateWorkspaceMemo(username: String, workspaceId: Long, memo: String): WorkspaceDto {
        val user = userService.getUser(username)
        val workspace = workspaceService.getWorkspace(workspaceId)

        workspaceService.checkCanAccessWorkspace(user, workspace)
        workspace.memo = memo

        return WorkspaceDto.of(workspaceService.saveWorkspace(workspace))
    }

    fun getWorkspaceAdminDetail(workspaceId: Long): WorkspaceAdminDetailDto {
        val workspace = workspaceService.getWorkspace(workspaceId)
        return WorkspaceAdminDetailDto.of(workspace)
    }

    @Transactional
    @Caching(
        evict = [
            CacheEvict(cacheNames = [CacheNames.WORKSPACES], key = "#workspaceId"),
            CacheEvict(cacheNames = [CacheNames.PRODUCTS], key = "#workspaceId"),
            CacheEvict(cacheNames = [CacheNames.PRODUCT_CATEGORIES], key = "#workspaceId"),
            CacheEvict(cacheNames = [CacheNames.INSIGHT_CARD], key = "#workspaceId"),
            CacheEvict(cacheNames = ["${CacheNames.FESTIVAL_CALENDAR}#1h"], allEntries = true)
        ]
    )
    fun forceDeleteWorkspace(workspaceId: Long): WorkspaceAdminDetailDto {
        val workspace = workspaceService.getWorkspace(workspaceId)
        val detail = WorkspaceAdminDetailDto.of(workspace)

        // 1. DailyOrderStatistic·DailyInsightCard 삭제 (Workspace FK), ChangeLog 삭제 (FK 없음)
        dailyOrderStatisticRepository.deleteByWorkspaceId(workspaceId)
        dailyInsightCardRepository.deleteByWorkspaceId(workspaceId)
        changeLogRepository.deleteByWorkspaceId(workspaceId)

        // 2. Order 삭제 - cascade로 OrderProduct도 함께 삭제됨 (Workspace + OrderSession FK)
        val orders = orderRepository.findAllByWorkspaceId(workspaceId)
        orderRepository.deleteAll(orders)

        // 3. WorkspaceTable의 orderSession 참조를 null로 해제 (OrderSession FK)
        val tables = workspaceService.getAllWorkspaceTablesIncludingOutOfRange(workspace)
        tables.filter { it.orderSession != null }.forEach {
            it.orderSession = null
            workspaceService.saveWorkspaceTable(it)
        }

        // 4. OrderSession 삭제 (Workspace FK)
        val sessions = orderSessionRepository.findAllByWorkspaceId(workspaceId)
        orderSessionRepository.deleteAll(sessions)

        // 5. WorkspaceTable 삭제 (Workspace FK)
        workspaceService.deleteAllWorkspaceTables(workspace)

        // 6. Workspace 삭제 - cascade로 members, images, setting, products, productCategories, invitations 처리
        workspaceService.deleteWorkspace(workspace)

        // 삭제 후에는 이름으로 찾을 수 없으므로 문의 대응에 필요한 요약을 남긴다.
        log.info(
            "[AUDIT] action=FORCE_DELETE_WORKSPACE workspaceId={} name={} ownerLoginId={} productCount={} orderCount={}",
            workspaceId,
            detail.name,
            detail.ownerLoginId,
            detail.productCount,
            orders.size
        )
        return detail
    }

    fun changeWorkspaceOwner(workspaceId: Long, newOwnerLoginId: String): WorkspaceAdminDetailDto {
        val workspace = workspaceService.getWorkspace(workspaceId)
        val previousOwnerLoginId = workspace.owner.loginId
        val accountBefore = AccountSnapshot.of(workspace.owner.account)
        val newOwner = userService.getUser(newOwnerLoginId)
        val changed = workspaceService.changeWorkspaceOwner(workspace, newOwner)
        // 손님 화면에는 주인의 계좌가 뜨므로 주인이 바뀌면 이 주점의 계좌도 바뀐다.
        val accountAfter = AccountSnapshot.of(newOwner.account)
        if (accountBefore != accountAfter) {
            eventPublisher.publishEvent(AccountChangedEvent(listOf(workspaceId), accountBefore, accountAfter))
        }
        log.info(
            "[AUDIT] action=CHANGE_WORKSPACE_OWNER workspaceId={} previousOwnerLoginId={} newOwnerLoginId={}",
            workspaceId,
            previousOwnerLoginId,
            newOwnerLoginId
        )
        return WorkspaceAdminDetailDto.of(changed)
    }

    private fun toTableDto(table: WorkspaceTable): WorkspaceTableDto = toTableDtos(listOf(table)).first()

    // 세션의 orderCount·totalOrderPrice는 종료 시에만 저장된다(OrderFacade.endOrderSession).
    // 운영 중인 세션은 같은 규칙(취소 제외)으로 조회 시점에 계산해 채운다.
    private fun toTableDtos(tables: List<WorkspaceTable>): List<WorkspaceTableDto> {
        val activeSessionIds = tables.mapNotNull { it.orderSession?.id }
        if (activeSessionIds.isEmpty()) return tables.map { WorkspaceTableDto.of(it) }

        val statsBySessionId = orderRepository.sumValidOrdersByOrderSessionIds(activeSessionIds)
            .associate { row ->
                (row[0] as Number).toLong() to Pair((row[1] as Number).toInt(), (row[2] as Number).toLong())
            }

        return tables.map { table ->
            val dto = WorkspaceTableDto.of(table)
            val session = dto.orderSession ?: return@map dto
            val (orderCount, totalOrderPrice) = statsBySessionId[session.id] ?: Pair(0, 0L)
            dto.copy(orderSession = session.copy(orderCount = orderCount, totalOrderPrice = totalOrderPrice))
        }
    }
}
