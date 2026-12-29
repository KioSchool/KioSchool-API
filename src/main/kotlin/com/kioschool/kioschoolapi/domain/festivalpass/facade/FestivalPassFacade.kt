package com.kioschool.kioschoolapi.domain.festivalpass.facade

import com.kioschool.kioschoolapi.domain.festival.service.FestivalFinder
import com.kioschool.kioschoolapi.domain.festival.service.FestivalPosition
import com.kioschool.kioschoolapi.domain.festivalpass.dto.CreateFestivalPassRequestBody
import com.kioschool.kioschoolapi.domain.festivalpass.dto.FestivalPassDto
import com.kioschool.kioschoolapi.domain.festivalpass.dto.PaymentAccountDto
import com.kioschool.kioschoolapi.domain.festivalpass.dto.PaymentInfoDto
import com.kioschool.kioschoolapi.domain.festivalpass.dto.ReportDepositorNameRequestBody
import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPassSeason
import com.kioschool.kioschoolapi.domain.festivalpass.enums.FestivalPassStatus
import com.kioschool.kioschoolapi.domain.festivalpass.property.FestivalPassProperties
import com.kioschool.kioschoolapi.domain.festivalpass.service.FestivalPassRequestService
import com.kioschool.kioschoolapi.domain.festivalpass.service.FestivalPassService
import com.kioschool.kioschoolapi.domain.user.entity.User
import com.kioschool.kioschoolapi.domain.user.service.UserService
import com.kioschool.kioschoolapi.domain.workspace.entity.Workspace
import com.kioschool.kioschoolapi.domain.workspace.service.WorkspaceService
import com.kioschool.kioschoolapi.global.common.util.BusinessDay
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import org.slf4j.LoggerFactory
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Component
import java.time.LocalDateTime

@Component
class FestivalPassFacade(
    private val userService: UserService,
    private val workspaceService: WorkspaceService,
    private val festivalPassService: FestivalPassService,
    private val festivalPassRequestService: FestivalPassRequestService,
    private val festivalFinder: FestivalFinder,
    private val properties: FestivalPassProperties
) {
    private val log = LoggerFactory.getLogger(javaClass)

    fun getPaymentInfo(username: String, workspaceId: Long): PaymentInfoDto {
        val now = LocalDateTime.now()
        val (user, workspace) = findOwned(username, workspaceId)
        val season = seasonOnSale(now)
        val account = paymentAccount()
        // 열린 요청이 있으면 다른 주점에서 열어도 처음 안내한 이름과 금액을 보여 준다
        val request = festivalPassService.getStatus(user, now).request

        return PaymentInfoDto(
            amount = request?.amount ?: season.price,
            depositorName = request?.depositorName
                ?: FestivalPassRequestService.depositorNameOf(workspace.id),
            account = account
        )
    }

    // 트랜잭션을 걸면 유일 조건에 걸려 되돌린 트랜잭션으로 상태를 읽게 된다
    fun submitRequest(username: String, body: CreateFestivalPassRequestBody): FestivalPassDto {
        val now = LocalDateTime.now()
        val (user, workspace) = findOwned(username, body.workspaceId)
        val season = seasonOnSale(now)
        val phase = FestivalPosition.of(festivalFinder.find(workspace.id, now), BusinessDay.of(now))?.phase

        try {
            festivalPassRequestService.submit(user, workspace, season, body.source, phase, now)
        } catch (e: DataIntegrityViolationException) {
            // 동시에 누른 다른 요청이 먼저 저장됐다면 요청이 남아 있다. 없으면 다른 오류라 성공으로 답하지 않는다
            val status = festivalPassService.getStatus(user, now)
            if (status.status == FestivalPassStatus.NONE) throw e

            log.info("festival pass request already saved. userId={}", user.id)
            return status
        }

        return festivalPassService.getStatus(user, now)
    }

    fun reportDepositorName(
        username: String,
        requestId: Long,
        body: ReportDepositorNameRequestBody
    ): FestivalPassDto {
        val now = LocalDateTime.now()
        val (user, _) = findOwned(username, body.workspaceId)

        festivalPassRequestService.reportDepositorName(user, requestId, body.reportedDepositorName.trim(), now)

        return festivalPassService.getStatus(user, now)
    }

    /** 패스는 주점을 만든 계정만 산다. */
    private fun findOwned(username: String, workspaceId: Long): Pair<User, Workspace> {
        workspaceService.checkAccessible(username, workspaceId)
        val user = userService.getUser(username)
        val workspace = workspaceService.getWorkspace(workspaceId)
        if (workspace.owner.id != user.id) throw CustomException(ErrorCode.FESTIVAL_PASS_OWNER_ONLY)

        return user to workspace
    }

    private fun seasonOnSale(now: LocalDateTime): FestivalPassSeason =
        festivalPassService.findSeasonOnSale(BusinessDay.of(now))
            ?: throw CustomException(ErrorCode.FESTIVAL_PASS_NOT_ON_SALE)

    private fun paymentAccount(): PaymentAccountDto {
        val account = properties.account
        val values = listOf(account.bankName, account.bankCode, account.accountNumber, account.accountHolder)
        if (values.any { it.isBlank() }) {
            log.error("festival pass account is not configured")
            throw CustomException(ErrorCode.FESTIVAL_PASS_NOT_ON_SALE)
        }

        return PaymentAccountDto(
            account.bankName, account.bankCode, account.accountNumber, account.accountHolder
        )
    }
}
