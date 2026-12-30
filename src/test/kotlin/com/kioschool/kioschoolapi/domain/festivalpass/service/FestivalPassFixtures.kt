package com.kioschool.kioschoolapi.domain.festivalpass.service

import com.kioschool.kioschoolapi.domain.festival.dto.FestivalPhase
import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPass
import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPassRequest
import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPassSeason
import com.kioschool.kioschoolapi.domain.festivalpass.enums.FestivalPassRequestStatus
import com.kioschool.kioschoolapi.domain.user.entity.User
import com.kioschool.kioschoolapi.global.common.entity.BaseEntity
import com.kioschool.kioschoolapi.global.common.enums.UserRole
import java.time.LocalDate
import java.time.LocalDateTime

val fixtureSeason = FestivalPassSeason(
    code = "2027-SPRING",
    startsOn = LocalDate.of(2027, 1, 1),
    endsOn = LocalDate.of(2027, 6, 30),
    onSaleFrom = LocalDate.of(2027, 5, 1),
    price = 4900,
    regularPrice = 9900,
    refundPolicyVersion = "2027-01"
).apply { fixtureId(3L) }

fun fixtureUser(id: Long, name: String = "주인$id") = User(
    loginId = "login$id",
    loginPassword = "test",
    name = name,
    email = "u$id@test.com",
    role = UserRole.ADMIN,
    members = mutableListOf()
).apply { fixtureId(id) }

fun fixtureRequest(
    id: Long,
    status: FestivalPassRequestStatus,
    workspaceId: Long = id + 1000,
    workspaceName: String = "컴공 주점",
    user: User = fixtureUser(id + 500),
    requestedAt: LocalDateTime = LocalDateTime.of(2027, 5, 10, 12, 0),
    handledAt: LocalDateTime? = null,
    reportedDepositorName: String? = null,
    bankDepositorName: String? = null,
    source: String = "TABLE_LIMIT",
    phase: FestivalPhase? = FestivalPhase.UPCOMING
) = FestivalPassRequest(
    user = user,
    season = fixtureSeason,
    workspaceId = workspaceId,
    workspaceName = workspaceName,
    amount = 4900,
    depositorName = FestivalPassRequestService.depositorNameOf(workspaceId),
    status = status,
    source = source,
    refundPolicyVersion = "2027-01",
    phase = phase,
    requestedAt = requestedAt,
    lastSubmittedAt = requestedAt
).also {
    it.fixtureId(id)
    it.reportedDepositorName = reportedDepositorName
    it.bankDepositorName = bankDepositorName
    if (handledAt != null) {
        it.handledAt = handledAt
        it.handledBy = "관리자"
    }
}

fun fixturePass(
    id: Long,
    request: FestivalPassRequest? = null,
    workspaceId: Long = request?.workspaceId ?: (id + 2000),
    user: User = request?.user ?: fixtureUser(id + 600),
    issuedAt: LocalDateTime = request?.handledAt ?: LocalDateTime.of(2027, 5, 10, 12, 0)
) = FestivalPass(
    user = user,
    season = fixtureSeason,
    request = request,
    workspaceId = workspaceId,
    workspaceName = request?.workspaceName ?: "무료 주점",
    issuedAt = issuedAt,
    issuedBy = "관리자",
    issuedReason = if (request == null) "행사 지원" else null
).apply { fixtureId(id) }

fun BaseEntity.fixtureId(id: Long) {
    BaseEntity::class.java.getDeclaredField("id").apply { isAccessible = true }.set(this, id)
}
