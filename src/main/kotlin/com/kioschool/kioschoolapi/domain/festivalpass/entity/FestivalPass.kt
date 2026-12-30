package com.kioschool.kioschoolapi.domain.festivalpass.entity

import com.kioschool.kioschoolapi.domain.user.entity.User
import com.kioschool.kioschoolapi.global.common.entity.BaseEntity
import jakarta.persistence.*
import java.time.LocalDateTime

@Entity
@Table(name = "festival_pass")
class FestivalPass(
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    val user: User,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "season_id")
    val season: FestivalPassSeason,

    // 무료로 발급한 패스는 입금 요청이 없다
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "request_id")
    val request: FestivalPassRequest?,

    val workspaceId: Long,
    val workspaceName: String,
    val issuedAt: LocalDateTime,
    val issuedBy: String,
    val issuedReason: String? = null
) : BaseEntity() {
    var revokedAt: LocalDateTime? = null
    var revokedBy: String? = null
    var revokedReason: String? = null
}
