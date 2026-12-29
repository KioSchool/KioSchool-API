package com.kioschool.kioschoolapi.domain.festivalpass.facade

import com.kioschool.kioschoolapi.domain.festivalpass.dto.FestivalPassReasonRequestBody
import com.kioschool.kioschoolapi.domain.festivalpass.dto.IssueFestivalPassRequestBody
import com.kioschool.kioschoolapi.domain.festivalpass.dto.IssueFreeFestivalPassRequestBody
import com.kioschool.kioschoolapi.domain.festivalpass.service.FestivalPassRequestService
import com.kioschool.kioschoolapi.domain.festivalpass.service.FestivalPassService
import com.kioschool.kioschoolapi.domain.user.service.UserService
import com.kioschool.kioschoolapi.domain.workspace.service.WorkspaceService
import com.kioschool.kioschoolapi.global.common.util.BusinessDay
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import org.slf4j.LoggerFactory
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Component
import java.time.LocalDateTime

// 트랜잭션을 걸지 않고, 요청과 패스도 미리 읽지 않는다. 먼저 읽어 두면 잠근 뒤에도 옛 상태가 보인다
@Component
class SuperAdminFestivalPassFacade(
    private val userService: UserService,
    private val workspaceService: WorkspaceService,
    private val festivalPassService: FestivalPassService,
    private val festivalPassRequestService: FestivalPassRequestService
) {
    private val log = LoggerFactory.getLogger(javaClass)

    fun issue(username: String, requestId: Long, body: IssueFestivalPassRequestBody) {
        val handledBy = nameOf(username)

        rejectDuplicatePass("requestId=$requestId") {
            festivalPassRequestService.issue(
                requestId, body.bankDepositorName.trim(), handledBy, LocalDateTime.now()
            )
        }
    }

    fun markDepositNotFound(username: String, requestId: Long) {
        festivalPassRequestService.markDepositNotFound(requestId, nameOf(username), LocalDateTime.now())
    }

    fun reopen(username: String, requestId: Long) {
        festivalPassRequestService.reopen(requestId, nameOf(username), LocalDateTime.now())
    }

    fun refund(username: String, requestId: Long, body: FestivalPassReasonRequestBody) {
        festivalPassRequestService.refund(requestId, body.reason.trim(), nameOf(username), LocalDateTime.now())
    }

    fun issueFree(username: String, body: IssueFreeFestivalPassRequestBody) {
        val now = LocalDateTime.now()
        val handledBy = nameOf(username)
        val workspace = workspaceService.getWorkspace(body.workspaceId)
        val season = festivalPassService.findSeasonOnSale(BusinessDay.of(now))
            ?: throw CustomException(ErrorCode.FESTIVAL_PASS_NOT_ON_SALE)

        val passId = rejectDuplicatePass("workspaceId=${workspace.id}") {
            festivalPassRequestService.issueFree(
                workspace.owner, workspace, season, body.reason.trim(), handledBy, now
            )
        }
        log.info(
            "[AUDIT] action=ISSUE_FREE_FESTIVAL_PASS passId={} workspaceId={} by={}",
            passId, workspace.id, username
        )
    }

    fun revoke(username: String, passId: Long, body: FestivalPassReasonRequestBody) {
        festivalPassRequestService.revoke(passId, body.reason.trim(), nameOf(username), LocalDateTime.now())
        log.info("[AUDIT] action=REVOKE_FESTIVAL_PASS passId={} by={}", passId, username)
    }

    private fun nameOf(username: String) = userService.getUser(username).name

    // PostgreSQL 오류 글에는 행의 값이 담길 수 있어 예외는 남기지 않는다
    private fun <T> rejectDuplicatePass(target: String, issue: () -> T): T =
        try {
            issue()
        } catch (e: DataIntegrityViolationException) {
            log.info("festival pass already issued. {}", target)
            throw CustomException(ErrorCode.FESTIVAL_PASS_ALREADY_ACTIVE)
        }
}
