package com.kioschool.kioschoolapi.domain.festivalpass.facade

import com.kioschool.kioschoolapi.domain.benchmark.service.DailySalesSurvey
import com.kioschool.kioschoolapi.domain.festival.service.FestivalFinder
import com.kioschool.kioschoolapi.domain.festival.service.FestivalPosition
import com.kioschool.kioschoolapi.domain.festivalpass.dto.DailySalesSurveyDto
import com.kioschool.kioschoolapi.domain.festivalpass.dto.FestivalPassFunnelDto
import com.kioschool.kioschoolapi.domain.festivalpass.dto.FestivalPassHistoryDto
import com.kioschool.kioschoolapi.domain.festivalpass.dto.FestivalPassReasonRequestBody
import com.kioschool.kioschoolapi.domain.festivalpass.dto.FestivalPassSalesDto
import com.kioschool.kioschoolapi.domain.festivalpass.dto.FestivalPassSummaryDto
import com.kioschool.kioschoolapi.domain.festivalpass.dto.FestivalPassWorkspaceDto
import com.kioschool.kioschoolapi.domain.festivalpass.dto.IssueFestivalPassRequestBody
import com.kioschool.kioschoolapi.domain.festivalpass.dto.IssueFreeFestivalPassRequestBody
import com.kioschool.kioschoolapi.domain.festivalpass.dto.PendingDepositDto
import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPassSeason
import com.kioschool.kioschoolapi.domain.festivalpass.enums.FestivalPassHistoryStatus
import com.kioschool.kioschoolapi.domain.festivalpass.enums.FestivalPassRequestStatus
import com.kioschool.kioschoolapi.domain.festivalpass.repository.FestivalPassRepository
import com.kioschool.kioschoolapi.domain.festivalpass.repository.FestivalPassRequestRepository
import com.kioschool.kioschoolapi.domain.festivalpass.repository.FestivalPassSeasonRepository
import com.kioschool.kioschoolapi.domain.festivalpass.service.FestivalPassFunnel
import com.kioschool.kioschoolapi.domain.festivalpass.service.FestivalPassHistory
import com.kioschool.kioschoolapi.domain.festivalpass.service.FestivalPassRequestService
import com.kioschool.kioschoolapi.domain.festivalpass.service.FestivalPassSales
import com.kioschool.kioschoolapi.domain.festivalpass.service.FestivalPassService
import com.kioschool.kioschoolapi.domain.festivalpass.service.FestivalPassVisitReader
import com.kioschool.kioschoolapi.domain.statistics.repository.DailyOrderStatisticRepository
import com.kioschool.kioschoolapi.domain.user.service.UserService
import com.kioschool.kioschoolapi.domain.workspace.service.WorkspaceService
import com.kioschool.kioschoolapi.global.common.util.BusinessDay
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import org.slf4j.LoggerFactory
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Component
import java.time.LocalDate
import java.time.LocalDateTime

// 트랜잭션을 걸지 않고, 요청과 패스도 미리 읽지 않는다. 먼저 읽어 두면 잠근 뒤에도 옛 상태가 보인다
@Component
class SuperAdminFestivalPassFacade(
    private val userService: UserService,
    private val workspaceService: WorkspaceService,
    private val festivalPassService: FestivalPassService,
    private val festivalPassRequestService: FestivalPassRequestService,
    private val requestRepository: FestivalPassRequestRepository,
    private val passRepository: FestivalPassRepository,
    private val seasonRepository: FestivalPassSeasonRepository,
    private val dailyOrderStatisticRepository: DailyOrderStatisticRepository,
    private val festivalFinder: FestivalFinder,
    private val festivalPassVisitReader: FestivalPassVisitReader
) {
    private val log = LoggerFactory.getLogger(javaClass)

    fun getSummary(): FestivalPassSummaryDto {
        val today = BusinessDay.of(LocalDateTime.now())
        val pending = requestRepository.findAllByStatusWithUser(FestivalPassRequestStatus.REQUESTED)
        val issuedToday = passRepository.findAllByRevokedAtIsNullAndIssuedAtGreaterThanEqualAndIssuedAtLessThan(
            BusinessDay.startOf(today), BusinessDay.endOf(today)
        )
        val season = festivalPassService.findSeasonOnSale(today)
        val sold = season
            ?.let { onSale -> requestRepository.findAllBySeasonIdWithUser(onSale.id) }
            .orEmpty()
            .filter { it.status == FestivalPassRequestStatus.ISSUED }

        return FestivalPassSummaryDto(
            pendingCount = pending.size,
            oldestRequestedAt = pending.minOfOrNull { it.requestedAt },
            issuedTodayCount = issuedToday.size,
            freeIssuedTodayCount = issuedToday.count { it.request == null },
            season = season?.code,
            soldCount = sold.size,
            revenue = sold.sumOf { it.amount.toLong() },
            dailySalesSurvey = DailySalesSurveyDto(
                DailySalesSurvey.SURVEYED_UNTIL, DailySalesSurvey.isOutdated(today)
            )
        )
    }

    fun getRequests(status: FestivalPassRequestStatus): List<PendingDepositDto> {
        val now = LocalDateTime.now()
        val today = BusinessDay.of(now)
        val requests = requestRepository.findAllByStatusWithUser(status)
        // 한 주점의 요청이 여럿이어도 축제는 한 번만 센다
        val positions = requests.map { it.workspaceId }.distinct()
            .associateWith { FestivalPosition.of(festivalFinder.find(it, now), today) }

        return requests.map {
            PendingDepositDto(
                id = it.id,
                season = it.season.code,
                workspace = FestivalPassWorkspaceDto(it.workspaceId, it.workspaceName),
                ownerName = it.user.name,
                amount = it.amount,
                depositorName = it.depositorName,
                reportedDepositorName = it.reportedDepositorName,
                requestedAt = it.requestedAt,
                festival = positions[it.workspaceId]
            )
        }
    }

    fun getHistory(
        status: FestivalPassHistoryStatus?,
        keyword: String?,
        page: Int,
        size: Int
    ): FestivalPassHistoryDto =
        FestivalPassHistory.build(
            requestRepository.findAllWithUser(),
            passRepository.findAllWithUserAndSeason(),
            status,
            keyword,
            page,
            size
        )

    fun getSales(seasonCode: String): FestivalPassSalesDto {
        val season = findSeason(seasonCode)

        return FestivalPassSales.calculate(
            requestRepository.findAllBySeasonIdWithUser(season.id),
            passRepository.findAllBySeasonIdWithUserAndSeason(season.id),
            dailyOrderStatisticRepository.countOpenedWorkspaces(season.startsOn, season.endsOn)
        )
    }

    fun getFunnel(seasonCode: String): FestivalPassFunnelDto {
        val season = findSeason(seasonCode)
        val visits = festivalPassVisitReader.read(season, LocalDate.now()).visits

        return FestivalPassFunnel.calculate(visits, requestRepository.findAllBySeasonIdWithUser(season.id))
    }

    private fun findSeason(code: String): FestivalPassSeason =
        seasonRepository.findByCode(code) ?: throw CustomException(ErrorCode.FESTIVAL_PASS_NOT_ON_SALE)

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

    fun cancel(username: String, requestId: Long) {
        festivalPassRequestService.cancel(requestId, nameOf(username), LocalDateTime.now())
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

    fun refundPass(username: String, passId: Long, body: FestivalPassReasonRequestBody) {
        festivalPassRequestService.refundPass(passId, body.reason.trim(), nameOf(username), LocalDateTime.now())
        log.info("[AUDIT] action=REFUND_FESTIVAL_PASS passId={} by={}", passId, username)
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
