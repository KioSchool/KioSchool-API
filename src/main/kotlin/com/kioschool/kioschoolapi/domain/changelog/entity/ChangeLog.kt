package com.kioschool.kioschoolapi.domain.changelog.entity

import com.kioschool.kioschoolapi.global.common.entity.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Index
import jakarta.persistence.Table
import java.time.LocalDate

// 운영 데이터의 값 변경 이력. 통계 계산(음식이 나간 시각, 품절된 시각)과 분석·문의 대응에 쓴다.
// 상품 하드 삭제·주점 강제 삭제를 막지 않도록 대상에 FK를 걸지 않는다.
@Entity
@Table(
    name = "change_log",
    indexes = [
        Index(name = "idx_change_log_workspace_created", columnList = "workspace_id, created_at"),
        Index(name = "idx_change_log_target", columnList = "target_type, target_id")
    ]
)
class ChangeLog(
    // @Index의 columnList는 논리 이름으로 찾으므로, 인덱스에 쓰는 컬럼은 이름을 명시한다.
    @Column(name = "workspace_id")
    val workspaceId: Long,
    @Enumerated(EnumType.STRING)
    @Column(name = "target_type")
    val targetType: ChangeTargetType,
    @Column(name = "target_id")
    val targetId: Long,
    val field: String,
    @Column(columnDefinition = "TEXT")
    val oldValue: String?,
    @Column(columnDefinition = "TEXT")
    val newValue: String?
) : BaseEntity() {
    companion object {
        /** 2026-10-09 밤부터 쌓였다. 하루가 온전히 남은 첫 영업일. */
        val FIRST_FULL_DAY: LocalDate = LocalDate.of(2026, 10, 10)
    }
}
