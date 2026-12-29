package com.kioschool.kioschoolapi.workspace.facade

import com.kioschool.kioschoolapi.domain.changelog.repository.ChangeLogRepository
import com.kioschool.kioschoolapi.domain.email.service.EmailService
import com.kioschool.kioschoolapi.domain.festivalpass.service.FestivalPassService
import com.kioschool.kioschoolapi.domain.insight.repository.DailyInsightCardRepository
import com.kioschool.kioschoolapi.domain.user.service.UserService
import com.kioschool.kioschoolapi.domain.workspace.dto.common.TablePositionDto
import com.kioschool.kioschoolapi.domain.workspace.dto.common.TablePositionUpdateDto
import com.kioschool.kioschoolapi.domain.workspace.facade.WorkspaceFacade
import com.kioschool.kioschoolapi.domain.workspace.service.WorkspaceService
import com.kioschool.kioschoolapi.domain.order.repository.OrderRepository
import com.kioschool.kioschoolapi.domain.order.repository.OrderSessionRepository
import com.kioschool.kioschoolapi.domain.statistics.repository.DailyOrderStatisticRepository
import com.kioschool.kioschoolapi.factory.SampleEntity
import com.kioschool.kioschoolapi.global.discord.service.DiscordService
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import com.kioschool.kioschoolapi.domain.workspace.entity.Workspace
import com.kioschool.kioschoolapi.domain.workspace.entity.WorkspaceSetting
import com.kioschool.kioschoolapi.domain.account.entity.Account
import com.kioschool.kioschoolapi.domain.account.entity.Bank
import com.kioschool.kioschoolapi.domain.account.event.AccountChangedEvent
import com.kioschool.kioschoolapi.domain.account.event.AccountSnapshot
import com.kioschool.kioschoolapi.domain.user.entity.User
import com.kioschool.kioschoolapi.global.common.enums.UserRole
import com.kioschool.kioschoolapi.domain.workspace.event.OrderSettingSnapshot
import com.kioschool.kioschoolapi.domain.workspace.event.WorkspaceOrderSettingChangedEvent
import com.kioschool.kioschoolapi.domain.workspace.event.WorkspacePostpaidSettingChangedEvent
import com.kioschool.kioschoolapi.domain.workspace.event.WorkspaceTableCountChangedEvent
import com.kioschool.kioschoolapi.global.common.entity.BaseEntity
import org.springframework.context.ApplicationEventPublisher
import io.kotest.core.spec.style.DescribeSpec
import io.mockk.*
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.assertThrows
import org.springframework.web.multipart.MultipartFile
import com.kioschool.kioschoolapi.domain.workspace.dto.common.FocalPointDto
import com.kioschool.kioschoolapi.domain.workspace.dto.common.WorkspaceImageSlot
import com.kioschool.kioschoolapi.domain.workspace.dto.request.UpdateWorkspaceImageRequestBody
import io.kotest.matchers.shouldBe

class WorkspaceFacadeTest : DescribeSpec({
    val userService = mockk<UserService>()
    val discordService = mockk<DiscordService>()
    val emailService = mockk<EmailService>()
    val workspaceService = mockk<WorkspaceService>()
    val orderRepository = mockk<OrderRepository>()
    val orderSessionRepository = mockk<OrderSessionRepository>()
    val dailyOrderStatisticRepository = mockk<DailyOrderStatisticRepository>()
    val dailyInsightCardRepository = mockk<DailyInsightCardRepository>()
    val changeLogRepository = mockk<ChangeLogRepository>()
    val eventPublisher = mockk<ApplicationEventPublisher>(relaxed = true)
    val festivalPassService = mockk<FestivalPassService>(relaxUnitFun = true)

    val sut = WorkspaceFacade(userService, emailService, discordService, workspaceService, orderRepository, orderSessionRepository, dailyOrderStatisticRepository, dailyInsightCardRepository, changeLogRepository, eventPublisher, festivalPassService)

    beforeTest {
        mockkObject(userService)
        mockkObject(discordService)
        mockkObject(workspaceService)
        mockkObject(orderRepository)
        mockkObject(orderSessionRepository)
        mockkObject(dailyOrderStatisticRepository)
        mockkObject(dailyInsightCardRepository)
    }

    afterTest {
        clearAllMocks()
    }

    describe("getWorkspace") {
        it("should call workspaceService.getWorkspace") {
            val workspaceId = 1L
            val workspace = SampleEntity.workspace
            every { workspaceService.getWorkspace(workspaceId) } returns workspace

            val result = sut.getWorkspace(workspaceId)

            assert(result.id == workspace.id)

            verify { workspaceService.getWorkspace(workspaceId) }
        }
    }

    describe("getWorkspaces") {
        it("should call userService.getUser and return user.getWorkspaces") {
            val username = "username"
            val user = SampleEntity.user.apply {
                members.add(SampleEntity.workspaceMember)
            }
            val workspaces = user.getWorkspaces()
            every { userService.getUser(username) } returns user

            val result = sut.getWorkspaces(username)

            assert(result.first().id == workspaces.first().id)

            verify { userService.getUser(username) }
        }

        it("should throw CustomException(USER_NOT_FOUND) when user not found") {
            val username = "username"
            every { userService.getUser(username) } throws CustomException(ErrorCode.USER_NOT_FOUND)

            val ex = assertThrows<CustomException> {
                sut.getWorkspaces(username)
            }
            assertEquals(ErrorCode.USER_NOT_FOUND, ex.errorCode)

            verify { userService.getUser(username) }
        }
    }

    describe("getWorkspaceAccount") {
        it("should call workspaceService.getWorkspace and return decodedBank and accountNo") {
            val workspaceId = 1L
            val workspace = SampleEntity.workspace.apply {
                owner.account = SampleEntity.account
            }

            every { workspaceService.getWorkspace(workspaceId) } returns workspace

            val result = sut.getWorkspaceAccount(workspaceId)

            assert(result?.id == SampleEntity.account.id)

            verify { workspaceService.getWorkspace(workspaceId) }
        }
    }

    describe("createWorkspace") {
        it("should call userService.getUser, workspaceService.checkCanCreateWorkspace, workspaceService.saveNewWorkspace and discordService.sendWorkspaceCreate") {
            val username = "username"
            val user = SampleEntity.user
            val name = "name"
            val description = "description"
            val workspace = SampleEntity.workspace
            every { userService.getUser(username) } returns user
            every { workspaceService.checkCanCreateWorkspace(user) } just Runs
            every { workspaceService.saveNewWorkspace(user, name, description) } returns workspace
            every { workspaceService.updateWorkspaceTables(workspace) } just Runs
            every { discordService.sendWorkspaceCreate(workspace) } just Runs

            val result = sut.createWorkspace(username, name, description)

            assert(result.id == workspace.id)

            verify { userService.getUser(username) }
            verify { workspaceService.checkCanCreateWorkspace(user) }
            verify { workspaceService.saveNewWorkspace(user, name, description) }
            verify { workspaceService.updateWorkspaceTables(workspace) }
            verify { discordService.sendWorkspaceCreate(workspace) }
        }

        it("should throw CustomException(USER_NOT_FOUND) when user not found") {
            val username = "username"
            val name = "name"
            val description = "description"

            every { userService.getUser(username) } throws CustomException(ErrorCode.USER_NOT_FOUND)

            val ex = assertThrows<CustomException> {
                sut.createWorkspace(username, name, description)
            }
            assertEquals(ErrorCode.USER_NOT_FOUND, ex.errorCode)

            verify { userService.getUser(username) }
            verify(exactly = 0) { workspaceService.checkCanCreateWorkspace(any()) }
            verify(exactly = 0) { workspaceService.saveNewWorkspace(any(), any(), any()) }
            verify(exactly = 0) { workspaceService.updateWorkspaceTables(any()) }
            verify(exactly = 0) { discordService.sendWorkspaceCreate(any()) }
        }

        it("should throw CustomException(NO_PERMISSION_TO_CREATE_WORKSPACE) when user has no permission to create workspace") {
            val username = "username"
            val user = SampleEntity.user
            val name = "name"
            val description = "description"

            every { userService.getUser(username) } returns user
            every { workspaceService.checkCanCreateWorkspace(user) } throws CustomException(ErrorCode.NO_PERMISSION_TO_CREATE_WORKSPACE)

            val ex = assertThrows<CustomException> {
                sut.createWorkspace(username, name, description)
            }
            assertEquals(ErrorCode.NO_PERMISSION_TO_CREATE_WORKSPACE, ex.errorCode)

            verify { userService.getUser(username) }
            verify { workspaceService.checkCanCreateWorkspace(user) }
            verify(exactly = 0) { workspaceService.saveNewWorkspace(any(), any(), any()) }
            verify(exactly = 0) { workspaceService.updateWorkspaceTables(any()) }
            verify(exactly = 0) { discordService.sendWorkspaceCreate(any()) }
        }
    }

    describe("inviteWorkspace") {
        it("should call userService.getUser, workspaceService.getWorkspace, workspaceService.checkCanInviteWorkspace and workspaceService.inviteUserToWorkspace") {
            val hostUserName = "hostUserName"
            val hostUser = SampleEntity.user
            val workspaceId = 1L
            val workspace = SampleEntity.workspace
            val userLoginId = "userLoginId"
            val user = SampleEntity.user

            every { userService.getUser(hostUserName) } returns hostUser
            every { workspaceService.getWorkspace(workspaceId) } returns workspace
            every { workspaceService.checkCanInviteWorkspace(hostUser, workspace) } just Runs
            every { userService.getUser(userLoginId) } returns user
            every { workspaceService.inviteUserToWorkspace(workspace, user) } returns workspace

            val result = sut.inviteWorkspace(hostUserName, workspaceId, userLoginId)

            assert(result.id == workspace.id)

            verify { userService.getUser(hostUserName) }
            verify { workspaceService.getWorkspace(workspaceId) }
            verify { workspaceService.checkCanInviteWorkspace(hostUser, workspace) }
            verify { userService.getUser(userLoginId) }
            verify { workspaceService.inviteUserToWorkspace(workspace, user) }
        }

        it("should throw CustomException(USER_NOT_FOUND) when host user not found") {
            val hostUserName = "hostUserName"
            val workspaceId = 1L
            val userLoginId = "userLoginId"

            every { userService.getUser(hostUserName) } throws CustomException(ErrorCode.USER_NOT_FOUND)

            val ex = assertThrows<CustomException> {
                sut.inviteWorkspace(hostUserName, workspaceId, userLoginId)
            }
            assertEquals(ErrorCode.USER_NOT_FOUND, ex.errorCode)

            verify(exactly = 1) { userService.getUser(hostUserName) }
            verify(exactly = 0) { workspaceService.getWorkspace(any()) }
            verify(exactly = 0) { workspaceService.checkCanInviteWorkspace(any(), any()) }
            verify(exactly = 0) { workspaceService.inviteUserToWorkspace(any(), any()) }
        }

        it("should throw CustomException(NO_PERMISSION_TO_INVITE) when host user has no permission to invite") {
            val hostUserName = "hostUserName"
            val hostUser = SampleEntity.user
            val workspaceId = 1L
            val workspace = SampleEntity.workspace
            val userLoginId = "userLoginId"

            every { userService.getUser(hostUserName) } returns hostUser
            every { workspaceService.getWorkspace(workspaceId) } returns workspace
            every {
                workspaceService.checkCanInviteWorkspace(
                    hostUser,
                    workspace
                )
            } throws CustomException(ErrorCode.NO_PERMISSION_TO_INVITE)

            val ex = assertThrows<CustomException> {
                sut.inviteWorkspace(hostUserName, workspaceId, userLoginId)
            }
            assertEquals(ErrorCode.NO_PERMISSION_TO_INVITE, ex.errorCode)

            verify(exactly = 1) { userService.getUser(hostUserName) }
            verify { workspaceService.getWorkspace(workspaceId) }
            verify { workspaceService.checkCanInviteWorkspace(hostUser, workspace) }
            verify(exactly = 0) { workspaceService.inviteUserToWorkspace(any(), any()) }
        }
    }

    describe("joinWorkspace") {
        it("should call userService.getUser, workspaceService.getWorkspace, workspaceService.checkCanJoinWorkspace and workspaceService.addUserToWorkspace") {
            val username = "username"
            val user = SampleEntity.user
            val workspaceId = 1L
            val workspace = SampleEntity.workspace

            every { userService.getUser(username) } returns user
            every { workspaceService.getWorkspace(workspaceId) } returns workspace
            every { workspaceService.checkCanJoinWorkspace(user, workspace) } just Runs
            every { workspaceService.addUserToWorkspace(workspace, user) } just Runs

            val result = sut.joinWorkspace(username, workspaceId)

            assert(result.id == workspace.id)

            verify { userService.getUser(username) }
            verify { workspaceService.getWorkspace(workspaceId) }
            verify { workspaceService.checkCanJoinWorkspace(user, workspace) }
            verify { workspaceService.addUserToWorkspace(workspace, user) }
        }

        it("should throw CustomException(USER_NOT_FOUND) when user not found") {
            val username = "username"
            val workspaceId = 1L

            every { userService.getUser(username) } throws CustomException(ErrorCode.USER_NOT_FOUND)

            val ex = assertThrows<CustomException> {
                sut.joinWorkspace(username, workspaceId)
            }
            assertEquals(ErrorCode.USER_NOT_FOUND, ex.errorCode)

            verify { userService.getUser(username) }
            verify(exactly = 0) { workspaceService.getWorkspace(any()) }
            verify(exactly = 0) { workspaceService.checkCanJoinWorkspace(any(), any()) }
            verify(exactly = 0) { workspaceService.addUserToWorkspace(any(), any()) }
        }

        it("should throw CustomException(NO_PERMISSION_TO_JOIN_WORKSPACE) when user has no permission to join workspace") {
            val username = "username"
            val user = SampleEntity.user
            val workspaceId = 1L
            val workspace = SampleEntity.workspace

            every { userService.getUser(username) } returns user
            every { workspaceService.getWorkspace(workspaceId) } returns workspace
            every {
                workspaceService.checkCanJoinWorkspace(
                    user,
                    workspace
                )
            } throws CustomException(ErrorCode.NO_PERMISSION_TO_JOIN_WORKSPACE)

            val ex = assertThrows<CustomException> {
                sut.joinWorkspace(username, workspaceId)
            }
            assertEquals(ErrorCode.NO_PERMISSION_TO_JOIN_WORKSPACE, ex.errorCode)

            verify { userService.getUser(username) }
            verify { workspaceService.getWorkspace(workspaceId) }
            verify { workspaceService.checkCanJoinWorkspace(user, workspace) }
            verify(exactly = 0) { workspaceService.addUserToWorkspace(any(), any()) }
        }
    }

    describe("leaveWorkspace") {
        it("should call userService.getUser, workspaceService.getWorkspace and workspaceService.removeUserFromWorkspace") {
            val username = "username"
            val user = SampleEntity.user
            val workspaceId = 1L
            val workspace = SampleEntity.workspace

            every { userService.getUser(username) } returns user
            every { workspaceService.getWorkspace(workspaceId) } returns workspace
            every { workspaceService.removeUserFromWorkspace(workspace, user) } returns workspace

            val result = sut.leaveWorkspace(username, workspaceId)

            assert(result.id == workspace.id)

            verify { userService.getUser(username) }
            verify { workspaceService.getWorkspace(workspaceId) }
            verify { workspaceService.removeUserFromWorkspace(workspace, user) }
        }

        it("should throw CustomException(USER_NOT_FOUND) when user not found") {
            val username = "username"
            val workspaceId = 1L

            every { userService.getUser(username) } throws CustomException(ErrorCode.USER_NOT_FOUND)

            val ex = assertThrows<CustomException> {
                sut.leaveWorkspace(username, workspaceId)
            }
            assertEquals(ErrorCode.USER_NOT_FOUND, ex.errorCode)

            verify { userService.getUser(username) }
            verify(exactly = 0) { workspaceService.getWorkspace(any()) }
            verify(exactly = 0) { workspaceService.removeUserFromWorkspace(any(), any()) }
        }
    }

    describe("updateTableCount") {
        it("should call userService.getUser, workspaceService.getWorkspace and workspaceService.updateTableCount") {
            val username = "username"
            val user = SampleEntity.user
            val workspaceId = 1L
            val workspace = SampleEntity.workspace
            val tableCount = 10

            every { userService.getUser(username) } returns user
            every { workspaceService.getWorkspace(workspaceId) } returns workspace
            every { workspaceService.checkCanAccessWorkspace(user, workspace) } just Runs
            every { workspaceService.updateTableCount(workspace, tableCount) } returns workspace
            every { workspaceService.updateWorkspaceTables(workspace) } just Runs

            val result = sut.updateTableCount(username, workspaceId, tableCount)

            assert(result.id == workspace.id)

            verify { userService.getUser(username) }
            verify { workspaceService.getWorkspace(workspaceId) }
            verify { workspaceService.checkCanAccessWorkspace(user, workspace) }
            verify { workspaceService.updateTableCount(workspace, tableCount) }
            verify { workspaceService.updateWorkspaceTables(workspace) }
        }

        it("should throw CustomException(USER_NOT_FOUND) when user not found") {
            val username = "username"
            val workspaceId = 1L
            val tableCount = 10

            every { userService.getUser(username) } throws CustomException(ErrorCode.USER_NOT_FOUND)

            val ex = assertThrows<CustomException> {
                sut.updateTableCount(username, workspaceId, tableCount)
            }
            assertEquals(ErrorCode.USER_NOT_FOUND, ex.errorCode)

            verify { userService.getUser(username) }
            verify(exactly = 0) { workspaceService.getWorkspace(any()) }
            verify(exactly = 0) { workspaceService.checkCanAccessWorkspace(any(), any()) }
            verify(exactly = 0) { workspaceService.updateTableCount(any(), any()) }
        }

        it("should throw CustomException(WORKSPACE_INACCESSIBLE) when user has no permission to update table count") {
            val username = "username"
            val user = SampleEntity.user
            val workspaceId = 1L
            val workspace = SampleEntity.workspace
            val tableCount = 10

            every { userService.getUser(username) } returns user
            every { workspaceService.getWorkspace(workspaceId) } returns workspace
            every {
                workspaceService.checkCanAccessWorkspace(
                    user,
                    workspace
                )
            } throws CustomException(ErrorCode.WORKSPACE_INACCESSIBLE)

            val ex = assertThrows<CustomException> {
                sut.updateTableCount(username, workspaceId, tableCount)
            }
            assertEquals(ErrorCode.WORKSPACE_INACCESSIBLE, ex.errorCode)

            verify { userService.getUser(username) }
            verify { workspaceService.getWorkspace(workspaceId) }
            verify { workspaceService.checkCanAccessWorkspace(user, workspace) }
            verify(exactly = 0) { workspaceService.updateTableCount(any(), any()) }
        }
    }

    describe("updateWorkspaceInfo") {
        it("should call userService.getUser, workspaceService.getWorkspace and workspaceService.saveWorkspace") {
            val username = "username"
            val user = SampleEntity.user
            val workspaceId = 1L
            val workspace = SampleEntity.workspace
            val name = "name"
            val description = "description"
            val notice = "notice"

            every { userService.getUser(username) } returns user
            every { workspaceService.getWorkspace(workspaceId) } returns workspace
            every { workspaceService.checkCanAccessWorkspace(user, workspace) } just Runs
            every { workspaceService.saveWorkspace(workspace) } returns workspace

            val result = sut.updateWorkspaceInfo(
                username,
                workspaceId,
                name,
                description,
                notice,
            )

            assert(result.id == workspace.id)

            verify { userService.getUser(username) }
            verify { workspaceService.getWorkspace(workspaceId) }
            verify { workspaceService.checkCanAccessWorkspace(user, workspace) }
            verify { workspaceService.saveWorkspace(workspace) }
        }

        it("should throw CustomException(USER_NOT_FOUND) when user not found") {
            val username = "username"
            val workspaceId = 1L
            val name = "name"
            val description = "description"
            val notice = "notice"

            every { userService.getUser(username) } throws CustomException(ErrorCode.USER_NOT_FOUND)

            val ex = assertThrows<CustomException> {
                sut.updateWorkspaceInfo(
                    username,
                    workspaceId,
                    name,
                    description,
                    notice,
                )
            }
            assertEquals(ErrorCode.USER_NOT_FOUND, ex.errorCode)

            verify { userService.getUser(username) }
            verify(exactly = 0) { workspaceService.getWorkspace(any()) }
            verify(exactly = 0) { workspaceService.checkCanAccessWorkspace(any(), any()) }
            verify(exactly = 0) { workspaceService.saveWorkspace(any()) }
        }

        it("should throw CustomException(WORKSPACE_INACCESSIBLE) when user has no permission to update workspace") {
            val username = "username"
            val user = SampleEntity.user
            val workspaceId = 1L
            val workspace = SampleEntity.workspace
            val name = "name"
            val description = "description"
            val notice = "notice"

            every { userService.getUser(username) } returns user
            every { workspaceService.getWorkspace(workspaceId) } returns workspace
            every {
                workspaceService.checkCanAccessWorkspace(
                    user,
                    workspace
                )
            } throws CustomException(ErrorCode.WORKSPACE_INACCESSIBLE)

            val ex = assertThrows<CustomException> {
                sut.updateWorkspaceInfo(
                    username,
                    workspaceId,
                    name,
                    description,
                    notice,
                )
            }
            assertEquals(ErrorCode.WORKSPACE_INACCESSIBLE, ex.errorCode)

            verify { userService.getUser(username) }
            verify { workspaceService.getWorkspace(workspaceId) }
            verify { workspaceService.checkCanAccessWorkspace(user, workspace) }
            verify(exactly = 0) { workspaceService.saveWorkspace(any()) }
        }
    }

    describe("updateWorkspaceImage") {
        beforeTest {
            SampleEntity.workspace.images.clear()
        }

        it("should check access, delete removed images and apply the slots") {
            val username = "username"
            val user = SampleEntity.user
            val workspaceId = 1L
            val workspace = SampleEntity.workspace.apply {
                images.addAll(SampleEntity.workspaceImages)
            }
            val body = UpdateWorkspaceImageRequestBody(
                workspaceId = workspaceId,
                imageIds = listOf(1L, 2L, 3L),
                focalPoints = listOf(FocalPointDto(10, 20), null, null),
            )

            every { userService.getUser(username) } returns user
            every { workspaceService.getWorkspace(workspaceId) } returns workspace
            every { workspaceService.checkCanAccessWorkspace(user, workspace) } just Runs
            every { workspaceService.checkImagesBelongToWorkspace(workspace, body.imageIds) } just Runs
            every { workspaceService.deleteWorkspaceImages(workspace, any()) } just Runs
            every {
                workspaceService.applyImageSlots(workspace, any<List<WorkspaceImageSlot>>())
            } returns workspace

            val result = sut.updateWorkspaceImage(username, workspaceId, body, emptyList())

            assert(result.id == workspace.id)

            verify { workspaceService.checkCanAccessWorkspace(user, workspace) }
            verify {
                workspaceService.applyImageSlots(
                    workspace,
                    listOf(
                        WorkspaceImageSlot.Existing(1L, FocalPointDto(10, 20)),
                        WorkspaceImageSlot.Existing(2L, null),
                        WorkspaceImageSlot.Existing(3L, null),
                    ),
                )
            }
        }

        it("should delete images that are not kept") {
            val username = "username"
            val user = SampleEntity.user
            val workspaceId = 1L
            val workspace = SampleEntity.workspace.apply {
                images.addAll(SampleEntity.workspaceImages)
            }
            val body = UpdateWorkspaceImageRequestBody(
                workspaceId = workspaceId,
                imageIds = listOf(1L, null, null),
                focalPoints = null,
            )
            val deleted = slot<List<com.kioschool.kioschoolapi.domain.workspace.entity.WorkspaceImage>>()

            every { userService.getUser(username) } returns user
            every { workspaceService.getWorkspace(workspaceId) } returns workspace
            every { workspaceService.checkCanAccessWorkspace(user, workspace) } just Runs
            every { workspaceService.checkImagesBelongToWorkspace(workspace, body.imageIds) } just Runs
            every { workspaceService.deleteWorkspaceImages(workspace, capture(deleted)) } just Runs
            every {
                workspaceService.applyImageSlots(workspace, any<List<WorkspaceImageSlot>>())
            } returns workspace

            sut.updateWorkspaceImage(username, workspaceId, body, emptyList())

            deleted.captured.map { it.id } shouldBe listOf(2L, 3L)
        }

        it("should check access before rejecting a malformed slot mapping") {
            val username = "username"
            val user = SampleEntity.user
            val workspaceId = 1L
            val workspace = SampleEntity.workspace
            val body = UpdateWorkspaceImageRequestBody(
                workspaceId = workspaceId,
                imageIds = listOf(1L, 2L, 3L),
                focalPoints = null,
            )

            every { userService.getUser(username) } returns user
            every { workspaceService.getWorkspace(workspaceId) } returns workspace
            every { workspaceService.checkCanAccessWorkspace(user, workspace) } just Runs
            every { workspaceService.checkImagesBelongToWorkspace(workspace, body.imageIds) } just Runs
            every { workspaceService.deleteWorkspaceImages(workspace, any()) } just Runs

            val exception = assertThrows<CustomException> {
                sut.updateWorkspaceImage(username, workspaceId, body, listOf(mockk()))
            }

            exception.errorCode shouldBe ErrorCode.WORKSPACE_IMAGE_SLOT_MISMATCH
            verify { workspaceService.checkCanAccessWorkspace(user, workspace) }
        }

        it("should propagate access denial before touching images") {
            val username = "username"
            val user = SampleEntity.user
            val workspaceId = 1L
            val workspace = SampleEntity.workspace
            val body = UpdateWorkspaceImageRequestBody(
                workspaceId = workspaceId,
                imageIds = listOf(1L, 2L, 3L),
                focalPoints = null,
            )

            every { userService.getUser(username) } returns user
            every { workspaceService.getWorkspace(workspaceId) } returns workspace
            every {
                workspaceService.checkCanAccessWorkspace(user, workspace)
            } throws CustomException(ErrorCode.WORKSPACE_INACCESSIBLE)

            val exception = assertThrows<CustomException> {
                sut.updateWorkspaceImage(username, workspaceId, body, emptyList())
            }

            exception.errorCode shouldBe ErrorCode.WORKSPACE_INACCESSIBLE
            verify(exactly = 0) { workspaceService.deleteWorkspaceImages(any(), any()) }
            verify(exactly = 0) { workspaceService.applyImageSlots(any(), any()) }
        }

        it("should reject an imageId that is not in the workspace before deleting anything") {
            val username = "username"
            val user = SampleEntity.user
            val workspaceId = 1L
            val workspace = SampleEntity.workspace.apply {
                images.addAll(SampleEntity.workspaceImages)
            }
            val body = UpdateWorkspaceImageRequestBody(
                workspaceId = workspaceId,
                imageIds = listOf(999901L, 999902L, 999903L),
                focalPoints = null,
            )

            every { userService.getUser(username) } returns user
            every { workspaceService.getWorkspace(workspaceId) } returns workspace
            every { workspaceService.checkCanAccessWorkspace(user, workspace) } just Runs
            every {
                workspaceService.checkImagesBelongToWorkspace(workspace, body.imageIds)
            } throws CustomException(ErrorCode.WORKSPACE_IMAGE_NOT_FOUND)

            val exception = assertThrows<CustomException> {
                sut.updateWorkspaceImage(username, workspaceId, body, emptyList())
            }

            exception.errorCode shouldBe ErrorCode.WORKSPACE_IMAGE_NOT_FOUND
            verify(exactly = 0) { workspaceService.deleteWorkspaceImages(any(), any()) }
            verify(exactly = 0) {
                workspaceService.applyImageSlots(any(), any<List<WorkspaceImageSlot>>())
            }
        }
    }

    describe("getAllWorkspaceTables") {
        it("should get all workspace tables") {
            val username = "username"
            val user = SampleEntity.user
            val workspaceId = 1L
            val workspace = SampleEntity.workspace

            every { userService.getUser(username) } returns user
            every { workspaceService.getWorkspace(workspaceId) } returns workspace
            every { workspaceService.checkCanAccessWorkspace(user, workspace) } just Runs
            every { workspaceService.getAllWorkspaceTables(workspace) } returns listOf(SampleEntity.workspaceTable)

            val result = sut.getAllWorkspaceTables(username, workspaceId)

            assert(result.first().id == SampleEntity.workspaceTable.id)

            verify { userService.getUser(username) }
            verify { workspaceService.getWorkspace(workspaceId) }
            verify { workspaceService.checkCanAccessWorkspace(user, workspace) }
            verify { workspaceService.getAllWorkspaceTables(workspace) }
        }

        it("should fill active sessions with live order stats") {
            val username = "username"
            val user = SampleEntity.user
            val workspace = SampleEntity.workspace
            val table = SampleEntity.workspaceTableWithId(1L).apply {
                orderSession = SampleEntity.orderSessionWithId(10L)
            }

            every { userService.getUser(username) } returns user
            every { workspaceService.getWorkspace(1L) } returns workspace
            every { workspaceService.checkCanAccessWorkspace(user, workspace) } just Runs
            every { workspaceService.getAllWorkspaceTables(workspace) } returns listOf(table)
            every { orderRepository.sumValidOrdersByOrderSessionIds(listOf(10L)) } returns
                listOf(arrayOf<Any>(10L, 3L, 45000L))

            val session = sut.getAllWorkspaceTables(username, 1L).first().orderSession!!

            session.orderCount shouldBe 3
            session.totalOrderPrice shouldBe 45000L
        }

        it("should report zero for an active session without valid orders") {
            val username = "username"
            val user = SampleEntity.user
            val workspace = SampleEntity.workspace
            val table = SampleEntity.workspaceTableWithId(1L).apply {
                orderSession = SampleEntity.orderSessionWithId(10L, orderCount = 7, totalOrderPrice = 9000L)
            }

            every { userService.getUser(username) } returns user
            every { workspaceService.getWorkspace(1L) } returns workspace
            every { workspaceService.checkCanAccessWorkspace(user, workspace) } just Runs
            every { workspaceService.getAllWorkspaceTables(workspace) } returns listOf(table)
            every { orderRepository.sumValidOrdersByOrderSessionIds(listOf(10L)) } returns emptyList()

            val session = sut.getAllWorkspaceTables(username, 1L).first().orderSession!!

            session.orderCount shouldBe 0
            session.totalOrderPrice shouldBe 0L
        }

        it("should not query order stats when no table has an active session") {
            val username = "username"
            val user = SampleEntity.user
            val workspace = SampleEntity.workspace

            every { userService.getUser(username) } returns user
            every { workspaceService.getWorkspace(1L) } returns workspace
            every { workspaceService.checkCanAccessWorkspace(user, workspace) } just Runs
            every { workspaceService.getAllWorkspaceTables(workspace) } returns
                listOf(SampleEntity.workspaceTableWithId(1L))

            sut.getAllWorkspaceTables(username, 1L)

            verify(exactly = 0) { orderRepository.sumValidOrdersByOrderSessionIds(any()) }
        }
    }

    describe("updateTablePosition") {
        it("should fill the active session with live order stats") {
            val username = "username"
            val user = SampleEntity.user
            val workspace = SampleEntity.workspace
            val table = SampleEntity.workspaceTableWithId(1L).apply {
                orderSession = SampleEntity.orderSessionWithId(10L)
            }

            every { userService.getUser(username) } returns user
            every { workspaceService.getWorkspace(1L) } returns workspace
            every { workspaceService.checkCanAccessWorkspace(user, workspace) } just Runs
            every { workspaceService.updateTablePosition(workspace, 1L, null, null) } returns table
            every { orderRepository.sumValidOrdersByOrderSessionIds(listOf(10L)) } returns
                listOf(arrayOf<Any>(10L, 2L, 30000L))

            val session = sut.updateTablePosition(username, 1L, 1L, null).orderSession!!

            session.orderCount shouldBe 2
            session.totalOrderPrice shouldBe 30000L
        }

        it("should check access then delegate to workspaceService") {
            val username = "username"
            val user = SampleEntity.user
            val workspace = SampleEntity.workspace
            val table = SampleEntity.workspaceTableWithId(1L, positionX = 3, positionY = 2)

            every { userService.getUser(username) } returns user
            every { workspaceService.getWorkspace(1L) } returns workspace
            every { workspaceService.checkCanAccessWorkspace(user, workspace) } just Runs
            every { workspaceService.updateTablePosition(workspace, 1L, 3, 2) } returns table

            val result = sut.updateTablePosition(username, 1L, 1L, TablePositionDto(3, 2))

            assertEquals(TablePositionDto(3, 2), result.position)

            verify { workspaceService.checkCanAccessWorkspace(user, workspace) }
            verify { workspaceService.updateTablePosition(workspace, 1L, 3, 2) }
        }

        it("should pass null coordinates when position is null") {
            val username = "username"
            val user = SampleEntity.user
            val workspace = SampleEntity.workspace
            val table = SampleEntity.workspaceTableWithId(1L)

            every { userService.getUser(username) } returns user
            every { workspaceService.getWorkspace(1L) } returns workspace
            every { workspaceService.checkCanAccessWorkspace(user, workspace) } just Runs
            every { workspaceService.updateTablePosition(workspace, 1L, null, null) } returns table

            val result = sut.updateTablePosition(username, 1L, 1L, null)

            assertEquals(null, result.position)

            verify { workspaceService.updateTablePosition(workspace, 1L, null, null) }
        }

        it("should not call updateTablePosition when the workspace is inaccessible") {
            val username = "username"
            val user = SampleEntity.user
            val workspace = SampleEntity.workspace

            every { userService.getUser(username) } returns user
            every { workspaceService.getWorkspace(1L) } returns workspace
            every {
                workspaceService.checkCanAccessWorkspace(user, workspace)
            } throws CustomException(ErrorCode.WORKSPACE_INACCESSIBLE)

            val ex = assertThrows<CustomException> {
                sut.updateTablePosition(username, 1L, 1L, TablePositionDto(3, 2))
            }
            assertEquals(ErrorCode.WORKSPACE_INACCESSIBLE, ex.errorCode)

            verify(exactly = 0) { workspaceService.updateTablePosition(any(), any(), any(), any()) }
        }
    }

    describe("updateTablePositions") {
        val positions = listOf(TablePositionUpdateDto(1L, TablePositionDto(2, 0)))

        it("should check access, delegate to workspaceService, then return the GET view") {
            val username = "username"
            val user = SampleEntity.user
            val workspace = SampleEntity.workspace
            val tables = listOf(SampleEntity.workspaceTableWithId(1L, positionX = 2, positionY = 0))

            every { userService.getUser(username) } returns user
            every { workspaceService.getWorkspace(1L) } returns workspace
            every { workspaceService.checkCanAccessWorkspace(user, workspace) } just Runs
            every { workspaceService.updateTablePositions(workspace, positions) } just Runs
            every { workspaceService.getAllWorkspaceTables(workspace) } returns tables

            val result = sut.updateTablePositions(username, 1L, positions)

            assertEquals(1, result.size)
            assertEquals(TablePositionDto(2, 0), result.first().position)

            verify { workspaceService.checkCanAccessWorkspace(user, workspace) }
            verify { workspaceService.updateTablePositions(workspace, positions) }
            verify { workspaceService.getAllWorkspaceTables(workspace) }
        }

        it("should fill active sessions with live order stats") {
            val username = "username"
            val user = SampleEntity.user
            val workspace = SampleEntity.workspace
            val table = SampleEntity.workspaceTableWithId(1L, positionX = 2, positionY = 0).apply {
                orderSession = SampleEntity.orderSessionWithId(10L)
            }

            every { userService.getUser(username) } returns user
            every { workspaceService.getWorkspace(1L) } returns workspace
            every { workspaceService.checkCanAccessWorkspace(user, workspace) } just Runs
            every { workspaceService.updateTablePositions(workspace, positions) } just Runs
            every { workspaceService.getAllWorkspaceTables(workspace) } returns listOf(table)
            every { orderRepository.sumValidOrdersByOrderSessionIds(listOf(10L)) } returns
                listOf(arrayOf<Any>(10L, 4L, 52000L))

            val session = sut.updateTablePositions(username, 1L, positions).first().orderSession!!

            session.orderCount shouldBe 4
            session.totalOrderPrice shouldBe 52000L
        }

        it("should not call updateTablePositions when the workspace is inaccessible") {
            val username = "username"
            val user = SampleEntity.user
            val workspace = SampleEntity.workspace

            every { userService.getUser(username) } returns user
            every { workspaceService.getWorkspace(1L) } returns workspace
            every {
                workspaceService.checkCanAccessWorkspace(user, workspace)
            } throws CustomException(ErrorCode.WORKSPACE_INACCESSIBLE)

            assertThrows<CustomException> { sut.updateTablePositions(username, 1L, positions) }

            verify(exactly = 0) { workspaceService.updateTablePositions(any(), any()) }
        }
    }

    describe("resetTablePositions") {
        it("should check access then delegate to workspaceService") {
            val username = "username"
            val user = SampleEntity.user
            val workspace = SampleEntity.workspace
            val tables = listOf(SampleEntity.workspaceTableWithId(1L))

            every { userService.getUser(username) } returns user
            every { workspaceService.getWorkspace(1L) } returns workspace
            every { workspaceService.checkCanAccessWorkspace(user, workspace) } just Runs
            every { workspaceService.resetTablePositions(workspace) } just Runs
            every { workspaceService.getAllWorkspaceTables(workspace) } returns tables

            val result = sut.resetTablePositions(username, 1L)

            assertEquals(1, result.size)
            assertEquals(null, result.first().position)

            verify { workspaceService.checkCanAccessWorkspace(user, workspace) }
            verify { workspaceService.resetTablePositions(workspace) }
            verify { workspaceService.getAllWorkspaceTables(workspace) }
        }

        it("should fill active sessions with live order stats") {
            val username = "username"
            val user = SampleEntity.user
            val workspace = SampleEntity.workspace
            val table = SampleEntity.workspaceTableWithId(1L).apply {
                orderSession = SampleEntity.orderSessionWithId(10L)
            }

            every { userService.getUser(username) } returns user
            every { workspaceService.getWorkspace(1L) } returns workspace
            every { workspaceService.checkCanAccessWorkspace(user, workspace) } just Runs
            every { workspaceService.resetTablePositions(workspace) } just Runs
            every { workspaceService.getAllWorkspaceTables(workspace) } returns listOf(table)
            every { orderRepository.sumValidOrdersByOrderSessionIds(listOf(10L)) } returns
                listOf(arrayOf<Any>(10L, 1L, 8000L))

            val session = sut.resetTablePositions(username, 1L).first().orderSession!!

            session.orderCount shouldBe 1
            session.totalOrderPrice shouldBe 8000L
        }

        it("should not call resetTablePositions when the workspace is inaccessible") {
            val username = "username"
            val user = SampleEntity.user
            val workspace = SampleEntity.workspace

            every { userService.getUser(username) } returns user
            every { workspaceService.getWorkspace(1L) } returns workspace
            every {
                workspaceService.checkCanAccessWorkspace(user, workspace)
            } throws CustomException(ErrorCode.WORKSPACE_INACCESSIBLE)

            assertThrows<CustomException> { sut.resetTablePositions(username, 1L) }

            verify(exactly = 0) { workspaceService.resetTablePositions(any()) }
        }
    }

    describe("forceDeleteWorkspace") {
        it("should use the unsliced table accessor so out-of-range tables' orderSession refs are cleared before the FK-dependent deletes") {
            val workspaceId = 1L
            val workspace = SampleEntity.workspace.apply { tableCount = 2 }

            // 범위 안 테이블
            val inRangeTable = SampleEntity.workspaceTableWithId(1L, tableNumber = 1)
            // 범위 밖 테이블이지만 살아있는 orderSession을 참조 -- 슬라이스된 뷰였다면 누락되어
            // OrderSession 삭제 시 FK 제약 위반이 났을 행
            val outOfRangeTableWithSession = SampleEntity.workspaceTableWithId(2L, tableNumber = 5).apply {
                orderSession = SampleEntity.testSession1
            }
            val allTables = listOf(inRangeTable, outOfRangeTableWithSession)

            val orders = listOf(SampleEntity.order1)
            val sessions = listOf(SampleEntity.testSession1)

            every { workspaceService.getWorkspace(workspaceId) } returns workspace
            every { dailyOrderStatisticRepository.deleteByWorkspaceId(workspaceId) } just Runs
            every { dailyInsightCardRepository.deleteByWorkspaceId(workspaceId) } just Runs
            every { changeLogRepository.deleteByWorkspaceId(workspaceId) } just Runs
            every { orderRepository.findAllByWorkspaceId(workspaceId) } returns orders
            every { orderRepository.deleteAll(orders) } just Runs
            every { workspaceService.getAllWorkspaceTablesIncludingOutOfRange(workspace) } returns allTables
            every { workspaceService.saveWorkspaceTable(outOfRangeTableWithSession) } returns outOfRangeTableWithSession
            every { orderSessionRepository.findAllByWorkspaceId(workspaceId) } returns sessions
            every { orderSessionRepository.deleteAll(sessions) } just Runs
            every { workspaceService.deleteAllWorkspaceTables(workspace) } just Runs
            every { workspaceService.deleteWorkspace(workspace) } just Runs

            val result = sut.forceDeleteWorkspace(workspaceId)

            assert(result.id == workspace.id)
            assert(outOfRangeTableWithSession.orderSession == null)

            // 1. DailyOrderStatistic·DailyInsightCard·ChangeLog 삭제
            verify { dailyOrderStatisticRepository.deleteByWorkspaceId(workspaceId) }
            verify { dailyInsightCardRepository.deleteByWorkspaceId(workspaceId) }
            verify { changeLogRepository.deleteByWorkspaceId(workspaceId) }
            // 2. Order 삭제
            verify { orderRepository.findAllByWorkspaceId(workspaceId) }
            verify { orderRepository.deleteAll(orders) }
            // 3. WorkspaceTable의 orderSession 참조 해제 -- 반드시 범위 밖 테이블까지 포함하는
            //    접근자를 써야 하고, 관리자 화면용 슬라이스된 접근자는 절대 쓰지 않아야 한다
            verify { workspaceService.getAllWorkspaceTablesIncludingOutOfRange(workspace) }
            verify(exactly = 0) { workspaceService.getAllWorkspaceTables(any()) }
            verify { workspaceService.saveWorkspaceTable(outOfRangeTableWithSession) }
            verify(exactly = 0) { workspaceService.saveWorkspaceTable(inRangeTable) }
            // 4. OrderSession 삭제
            verify { orderSessionRepository.findAllByWorkspaceId(workspaceId) }
            verify { orderSessionRepository.deleteAll(sessions) }
            // 5. WorkspaceTable 삭제
            verify { workspaceService.deleteAllWorkspaceTables(workspace) }
            // 6. Workspace 삭제
            verify { workspaceService.deleteWorkspace(workspace) }
        }
    }

    describe("updateOrderSetting") {
        it("should update order setting") {
            val username = "username"
            val user = SampleEntity.user
            val workspaceId = 1L
            val workspace = SampleEntity.workspace
            val useOrderSessionTimeLimit = true
            val orderSessionTimeLimitMinutes = 60L

            every { userService.getUser(username) } returns user
            every { workspaceService.getWorkspace(workspaceId) } returns workspace
            every { workspaceService.checkCanAccessWorkspace(user, workspace) } just Runs
            every { workspaceService.saveWorkspace(workspace) } returns workspace

            val result = sut.updateOrderSetting(
                username,
                workspaceId,
                useOrderSessionTimeLimit,
                orderSessionTimeLimitMinutes
            )

            assert(result.id == workspace.id)

            verify { userService.getUser(username) }
            verify { workspaceService.getWorkspace(workspaceId) }
            verify { workspaceService.checkCanAccessWorkspace(user, workspace) }
            verify { workspaceService.saveWorkspace(workspace) }
        }

        it("should publish the order setting before and after the change") {
            val user = SampleEntity.user
            val workspace = Workspace(
                name = "test",
                owner = user,
                workspaceSetting = WorkspaceSetting(useOrderSessionTimeLimit = true, orderSessionTimeLimitMinutes = 90L)
            ).withId(1L)
            every { userService.getUser("username") } returns user
            every { workspaceService.getWorkspace(1L) } returns workspace
            every { workspaceService.checkCanAccessWorkspace(user, workspace) } just Runs
            every { workspaceService.saveWorkspace(workspace) } returns workspace

            sut.updateOrderSetting("username", 1L, false, 120L)

            verify(exactly = 1) {
                eventPublisher.publishEvent(
                    WorkspaceOrderSettingChangedEvent(
                        1L,
                        OrderSettingSnapshot(true, 90L),
                        OrderSettingSnapshot(false, 120L)
                    )
                )
            }
        }
    }

    describe("updatePostpaidSetting") {
        it("should turn on postpaid and publish the change") {
            val user = SampleEntity.user
            val workspace = Workspace(name = "test", owner = user, workspaceSetting = WorkspaceSetting()).withId(1L)
            every { userService.getUser("username") } returns user
            every { workspaceService.getWorkspace(1L) } returns workspace
            every { workspaceService.checkCanAccessWorkspace(user, workspace) } just Runs
            every { workspaceService.saveWorkspace(workspace) } returns workspace

            val result = sut.updatePostpaidSetting("username", 1L, true)

            result.workspaceSetting.usePostpaid shouldBe true
            verify { workspaceService.saveWorkspace(workspace) }
            verify(exactly = 1) {
                eventPublisher.publishEvent(WorkspacePostpaidSettingChangedEvent(1L, false, true))
            }
        }

        it("should neither save nor publish when the user cannot access the workspace") {
            val user = SampleEntity.user
            val workspace = Workspace(name = "test", owner = user, workspaceSetting = WorkspaceSetting()).withId(1L)
            every { userService.getUser("username") } returns user
            every { workspaceService.getWorkspace(1L) } returns workspace
            every { workspaceService.checkCanAccessWorkspace(user, workspace) } throws CustomException(ErrorCode.WORKSPACE_INACCESSIBLE)

            assertThrows<CustomException> { sut.updatePostpaidSetting("username", 1L, true) }

            workspace.workspaceSetting.usePostpaid shouldBe false
            verify(exactly = 0) { workspaceService.saveWorkspace(any()) }
            verify(exactly = 0) { eventPublisher.publishEvent(any<WorkspacePostpaidSettingChangedEvent>()) }
        }
    }

    describe("updateTableCount 축제 패스") {
        it("막히면 테이블 수를 바꾸지 않는다") {
            val user = SampleEntity.user
            val workspace = Workspace(
                name = "test",
                owner = user,
                workspaceSetting = WorkspaceSetting(),
                tableCount = 20
            ).withId(207L)
            every { userService.getUser("username") } returns user
            every { workspaceService.getWorkspace(207L) } returns workspace
            every { workspaceService.checkCanAccessWorkspace(user, workspace) } just Runs
            every {
                festivalPassService.checkTableCount(user, workspace, 31, any())
            } throws CustomException(ErrorCode.FESTIVAL_PASS_REQUIRED)

            val exception = assertThrows<CustomException> { sut.updateTableCount("username", 207L, 31) }

            assertEquals(ErrorCode.FESTIVAL_PASS_REQUIRED, exception.errorCode)
            verify(exactly = 0) { workspaceService.updateTableCount(any(), any()) }
            verify(exactly = 0) { workspaceService.updateWorkspaceTables(any()) }
            verify(exactly = 0) { eventPublisher.publishEvent(any<Any>()) }
        }
    }

    describe("updateTableCount change log") {
        it("should publish the table count before and after the change") {
            val user = SampleEntity.user
            val workspace = Workspace(
                name = "test",
                owner = user,
                workspaceSetting = WorkspaceSetting(),
                tableCount = 10
            ).withId(1L)
            every { userService.getUser("username") } returns user
            every { workspaceService.getWorkspace(1L) } returns workspace
            every { workspaceService.checkCanAccessWorkspace(user, workspace) } just Runs
            every { workspaceService.updateTableCount(workspace, 15) } returns workspace
            every { workspaceService.updateWorkspaceTables(workspace) } just Runs

            sut.updateTableCount("username", 1L, 15)

            verify(exactly = 1) {
                eventPublisher.publishEvent(WorkspaceTableCountChangedEvent(1L, 10, 15))
            }
        }

        it("should not publish when updating the table count fails") {
            val user = SampleEntity.user
            val workspace = Workspace(
                name = "test",
                owner = user,
                workspaceSetting = WorkspaceSetting(),
                tableCount = 10
            ).withId(1L)
            every { userService.getUser("username") } returns user
            every { workspaceService.getWorkspace(1L) } returns workspace
            every { workspaceService.checkCanAccessWorkspace(user, workspace) } just Runs
            every { workspaceService.updateTableCount(workspace, 15) } throws RuntimeException("save failed")

            assertThrows<RuntimeException> { sut.updateTableCount("username", 1L, 15) }

            verify(exactly = 0) { eventPublisher.publishEvent(any<Any>()) }
        }
    }

    describe("changeWorkspaceOwner change log") {
        fun owner(loginId: String, account: Account?) = User(
            loginId = loginId,
            loginPassword = "hash",
            name = "운영",
            email = "$loginId@korea.ac.kr",
            role = UserRole.ADMIN,
            members = mutableListOf()
        ).apply { this.account = account }

        it("손님 화면에 뜨는 계좌가 이전 주인 것에서 새 주인 것으로 바뀐 것을 알린다") {
            val oldOwner = owner(
                "old",
                Account(Bank(name = "KB국민은행", code = "004"), "12345678901234", "김운영", tossAccountUrl = "toss")
            )
            val newOwner = owner(
                "new",
                Account(Bank(name = "신한은행", code = "088"), "11012345678", "이운영", kakaoPayAccountUrl = "kakao")
            )
            val workspace = Workspace(name = "test", owner = oldOwner, workspaceSetting = WorkspaceSetting()).withId(1L)
            every { workspaceService.getWorkspace(1L) } returns workspace
            every { userService.getUser("new") } returns newOwner
            every { workspaceService.changeWorkspaceOwner(workspace, newOwner) } answers {
                workspace.apply { owner = newOwner }
            }

            sut.changeWorkspaceOwner(1L, "new")

            verify(exactly = 1) {
                eventPublisher.publishEvent(
                    AccountChangedEvent(
                        listOf(1L),
                        AccountSnapshot("KB국민은행", "1234", tossOn = true, kakaoPayOn = false),
                        AccountSnapshot("신한은행", "5678", tossOn = false, kakaoPayOn = true)
                    )
                )
            }
        }
    }
})

private fun <T : BaseEntity> T.withId(id: Long): T = apply {
    BaseEntity::class.java.getDeclaredField("id").apply { isAccessible = true }.set(this, id)
}
