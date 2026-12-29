package com.kioschool.kioschoolapi.domain.festivalpass.entity

import com.kioschool.kioschoolapi.domain.festival.dto.FestivalPhase
import com.kioschool.kioschoolapi.domain.festivalpass.enums.FestivalPassRequestStatus
import com.kioschool.kioschoolapi.domain.user.entity.User
import com.kioschool.kioschoolapi.global.common.entity.BaseEntity
import com.kioschool.kioschoolapi.global.logging.annotation.LogMasked
import jakarta.persistence.*
import java.time.LocalDateTime

@Entity
@Table(name = "festival_pass_request")
class FestivalPassRequest(
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    val user: User,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "season_id")
    val season: FestivalPassSeason,

    // 주점을 지워도 돈 기록이 남도록 주점은 연관 없이 값만 적는다
    val workspaceId: Long,
    val workspaceName: String,
    val amount: Int,
    val depositorName: String,

    @Enumerated(EnumType.STRING)
    var status: FestivalPassRequestStatus,

    val source: String,
    val refundPolicyVersion: String,

    @Enumerated(EnumType.STRING)
    val phase: FestivalPhase?,

    val requestedAt: LocalDateTime,
    var lastSubmittedAt: LocalDateTime
) : BaseEntity() {
    @LogMasked
    var reportedDepositorName: String? = null

    @LogMasked
    var bankDepositorName: String? = null

    var remindedAt: LocalDateTime? = null
    var handledAt: LocalDateTime? = null
    var handledBy: String? = null
    var handledReason: String? = null
}
