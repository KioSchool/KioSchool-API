package com.kioschool.kioschoolapi.domain.festival.entity

import com.kioschool.kioschoolapi.domain.workspace.entity.Workspace
import com.kioschool.kioschoolapi.global.common.entity.BaseEntity
import jakarta.persistence.*
import java.time.LocalDate

/** 축제 하나의 결산. 축제는 저장하지 않으므로 주점과 첫날로 가리킨다. */
@Entity
@Table(name = "festival_settlement")
class FestivalSettlement(
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "workspace_id")
    val workspace: Workspace,

    val festivalStartDate: LocalDate,
    var reserveAmount: Int = 0,
    var memberCount: Int = 0,
    @Column(length = 1000)
    var memo: String = "",

    /** 저장할 때마다 1씩 는다. 두 기기에서 같이 고쳤는지 볼 때 쓴다. */
    var version: Int = 0,

    @OneToMany(mappedBy = "settlement", cascade = [CascadeType.ALL], orphanRemoval = true)
    @OrderBy("sortOrder")
    val items: MutableList<FestivalSettlementItem> = mutableListOf()
) : BaseEntity()
