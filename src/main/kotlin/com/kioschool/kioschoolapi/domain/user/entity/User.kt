package com.kioschool.kioschoolapi.domain.user.entity

import com.fasterxml.jackson.annotation.JsonIgnore
import com.kioschool.kioschoolapi.domain.account.entity.Account
import com.kioschool.kioschoolapi.domain.workspace.entity.WorkspaceInvitation
import com.kioschool.kioschoolapi.domain.workspace.entity.WorkspaceMember
import com.kioschool.kioschoolapi.global.common.entity.BaseEntity
import com.kioschool.kioschoolapi.global.common.enums.UserRole
import com.kioschool.kioschoolapi.global.logging.annotation.LogMasked
import jakarta.persistence.*
import java.time.LocalDateTime

@Entity
@Table(name = "user", schema = "PUBLIC")
class User(
    @JsonIgnore
    var loginId: String,
    @JsonIgnore
    var loginPassword: String,
    @LogMasked
    var name: String,
    var email: String?,
    var role: UserRole,
    var accountUrl: String? = null,
    @OneToOne(fetch = FetchType.LAZY, cascade = [CascadeType.ALL], orphanRemoval = true)
    var account: Account? = null,
    @JsonIgnore
    @OneToMany(mappedBy = "user", cascade = [CascadeType.ALL], orphanRemoval = true)
    var members: MutableList<WorkspaceMember>,
    @JsonIgnore
    @OneToMany(mappedBy = "user", cascade = [CascadeType.ALL], orphanRemoval = true)
    var invitations: MutableList<WorkspaceInvitation> = mutableListOf(),
) : BaseEntity() {
    // 탈퇴 시각. 탈퇴 계정은 지우지 않고 개인정보만 익명값으로 바꾼다(주점·주문 기록이 이 계정을 가리킨다).
    var withdrawnAt: LocalDateTime? = null

    // 여러 곳 발송의 수신 거부. 토큰이 응답에 실리면 다른 사람이 대신 거부할 수 있으므로 내보내지 않는다.
    @JsonIgnore
    var mailUnsubscribedAt: LocalDateTime? = null

    @JsonIgnore
    var mailUnsubscribeToken: String? = null

    // 개인정보 수집·이용 동의 기록. 동의 기능 전에 가입한 계정은 null이라 관리자 화면에 들어올 때 다시 묻는다.
    @Column(name = "privacy_consented_at")
    var privacyConsentedAt: LocalDateTime? = null

    // 동의할 때 보여 준 개인정보처리방침 시행일
    @Column(name = "privacy_policy_version")
    var privacyPolicyVersion: String? = null

    // 암시적 매핑은 숫자 앞뒤에 밑줄을 넣지 않아(over14confirmed) 컬럼 이름을 적어 둔다
    @Column(name = "age_over_14_confirmed_at")
    var ageOver14ConfirmedAt: LocalDateTime? = null

    // 개인정보 동의는 만 14세 이상 확인과 함께 받으므로 두 시각을 같이 남긴다.
    fun recordPrivacyConsent(policyVersion: String, at: LocalDateTime) {
        privacyConsentedAt = at
        privacyPolicyVersion = policyVersion
        ageOver14ConfirmedAt = at
    }

    @JsonIgnore
    fun getWorkspaces() = members.map { it.workspace }.sortedBy { it.id }
}