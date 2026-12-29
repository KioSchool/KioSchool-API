package com.kioschool.kioschoolapi.domain.festival.entity

import com.kioschool.kioschoolapi.domain.festival.enums.SettlementItemKind
import com.kioschool.kioschoolapi.global.common.entity.BaseEntity
import jakarta.persistence.*

@Entity
@Table(name = "festival_settlement_item")
class FestivalSettlementItem(
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "settlement_id")
    val settlement: FestivalSettlement,

    @Enumerated(EnumType.STRING)
    val kind: SettlementItemKind,

    @Column(length = 50)
    val name: String,
    val unitPrice: Int,
    val quantity: Int,
    val sortOrder: Int
) : BaseEntity()
