package com.kioschool.kioschoolapi.domain.workspace.entity

import com.kioschool.kioschoolapi.global.common.entity.BaseEntity
import jakarta.persistence.Entity
import jakarta.persistence.Table

@Entity
@Table(name = "workspace_setting")
class WorkspaceSetting(
    var useOrderSessionTimeLimit: Boolean = true,
    var orderSessionTimeLimitMinutes: Long = 90,
    // 켜면 손님 화면이 송금·대기 화면을 건너뛰고 바로 주문한다. 계산은 운영진이 따로 받는다.
    var usePostpaid: Boolean = false,
) : BaseEntity()