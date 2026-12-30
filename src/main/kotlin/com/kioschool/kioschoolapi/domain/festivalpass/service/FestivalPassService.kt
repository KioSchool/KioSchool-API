package com.kioschool.kioschoolapi.domain.festivalpass.service

import com.kioschool.kioschoolapi.domain.festivalpass.dto.FestivalPassDto
import com.kioschool.kioschoolapi.domain.festivalpass.dto.FestivalPassRequestDto
import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPassSeason
import com.kioschool.kioschoolapi.domain.festivalpass.enums.FestivalPassRequestStatus
import com.kioschool.kioschoolapi.domain.festivalpass.enums.FestivalPassStatus
import com.kioschool.kioschoolapi.domain.festivalpass.repository.FestivalPassRepository
import com.kioschool.kioschoolapi.domain.festivalpass.repository.FestivalPassRequestRepository
import com.kioschool.kioschoolapi.domain.festivalpass.repository.FestivalPassSeasonRepository
import com.kioschool.kioschoolapi.domain.user.entity.User
import com.kioschool.kioschoolapi.domain.workspace.entity.Workspace
import com.kioschool.kioschoolapi.global.common.enums.UserRole
import com.kioschool.kioschoolapi.global.common.util.BusinessDay
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate
import java.time.LocalDateTime

@Service
class FestivalPassService(
    private val seasonRepository: FestivalPassSeasonRepository,
    private val requestRepository: FestivalPassRequestRepository,
    private val passRepository: FestivalPassRepository
) {
    /** 파는지는 여기서만 정한다. */
    fun findSeasonOnSale(today: LocalDate): FestivalPassSeason? =
        seasonRepository.findFirstByStartsOnLessThanEqualAndEndsOnGreaterThanEqual(today, today)
            ?.takeIf { it.onSaleFrom <= today }

    fun getStatus(user: User, now: LocalDateTime): FestivalPassDto {
        val season = findSeasonOnSale(BusinessDay.of(now))
        val passes = passRepository.findIssued(user.id)
        val pass = passes.find { it.season.id == season?.id }
        val request = if (season == null || pass != null) null else {
            requestRepository.findFirstByUserIdAndSeasonIdAndStatusIn(
                user.id, season.id, FestivalPassRequestStatus.OPEN
            )
        }

        val status = when {
            season == null -> FestivalPassStatus.NOT_ON_SALE
            pass != null -> FestivalPassStatus.ACTIVE
            request == null -> FestivalPassStatus.NONE
            request.status == FestivalPassRequestStatus.REQUESTED -> FestivalPassStatus.REQUESTED
            else -> FestivalPassStatus.DEPOSIT_NOT_FOUND
        }

        return FestivalPassDto(
            season = season?.code,
            status = status,
            price = season?.price,
            regularPrice = season?.regularPrice,
            expiresOn = season?.endsOn,
            issuedAt = pass?.issuedAt,
            issuedSeasons = passes.map { it.season.code },
            request = request?.let {
                val overdue = it.status == FestivalPassRequestStatus.REQUESTED &&
                    WaitingTime.minutesBetween(it.lastSubmittedAt, now) >= OVERDUE_MINUTES
                FestivalPassRequestDto.of(it, overdue)
            }
        )
    }

    /** 탈퇴할 때 쓴다. 돈 기록은 남기고 사람 이름만 지운다(depositorName은 K207 같은 주점 번호다). */
    @Transactional
    fun clearDepositorNames(user: User) {
        requestRepository.findAllByUserId(user.id).forEach {
            it.reportedDepositorName = null
            it.bankDepositorName = null
        }
    }

    fun checkUnlocked(user: User, workspace: Workspace, date: LocalDate) {
        if (user.role == UserRole.SUPER_ADMIN) return
        if (!isUnlocked(workspace, date)) throw CustomException(ErrorCode.FESTIVAL_PASS_REQUIRED)
    }

    /** 패스는 주점을 만든 계정의 것이라, 누가 부르든 주인의 패스를 본다. */
    fun isUnlocked(workspace: Workspace, date: LocalDate): Boolean =
        findUnlockedDates(workspace, listOf(date)).isNotEmpty()

    /** 보려는 날짜 가운데 열려 있는 것만 준다. */
    fun findUnlockedDates(user: User, workspace: Workspace, dates: List<LocalDate>): Set<LocalDate> =
        if (user.role == UserRole.SUPER_ADMIN) dates.toSet() else findUnlockedDates(workspace, dates)

    private fun findUnlockedDates(workspace: Workspace, dates: List<LocalDate>): Set<LocalDate> {
        val seasons = passRepository.findIssued(workspace.owner.id).map { it.season }
        return dates.filter { date -> seasons.any { date in it } }.toSet()
    }

    /** 이미 30개를 넘긴 주점도 그대로 두거나 줄일 수 있어야 해서, 늘릴 때만 본다. */
    fun checkTableCount(user: User, workspace: Workspace, tableCount: Int, today: LocalDate) {
        if (tableCount <= FREE_TABLE_COUNT || tableCount <= workspace.tableCount) return
        if (findSeasonOnSale(today) == null) return

        checkUnlocked(user, workspace, today)
    }

    companion object {
        private const val FREE_TABLE_COUNT = 30
        private const val OVERDUE_MINUTES = 60L
    }
}
