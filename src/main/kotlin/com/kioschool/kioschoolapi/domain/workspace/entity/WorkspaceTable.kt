package com.kioschool.kioschoolapi.domain.workspace.entity

import com.fasterxml.jackson.annotation.JsonIgnore
import com.kioschool.kioschoolapi.domain.order.entity.OrderSession
import com.kioschool.kioschoolapi.global.common.entity.BaseEntity
import jakarta.persistence.*

@Entity
@Table(
    name = "workspace_table",
    indexes = [
        Index(name = "idx_workspace_table_workspace_table_number", columnList = "workspace_id, table_number")
    ]
)
class WorkspaceTable(
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "workspace_id")
    @JsonIgnore
    val workspace: Workspace,
    // @Index의 columnList는 논리 이름으로 찾으므로, 인덱스에 쓰는 컬럼은 이름을 명시한다.
    @Column(name = "table_number")
    val tableNumber: Int,
    @Column(unique = true)
    val tableHash: String,
    @OneToOne(fetch = FetchType.LAZY)
    var orderSession: OrderSession? = null,
    // 두 필드 모두 명시적 컬럼명 필수: Hibernate의 CamelCaseToUnderscoresNamingStrategy는 이름 끝의
    // 대문자 한 글자에 언더스코어를 넣지 않아, 암시적 매핑은 positionx/positiony가 된다.
    @Column(name = "position_x")
    var positionX: Int? = null,
    @Column(name = "position_y")
    var positionY: Int? = null,
) : BaseEntity()