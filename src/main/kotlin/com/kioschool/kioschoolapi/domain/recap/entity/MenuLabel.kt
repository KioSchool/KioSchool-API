package com.kioschool.kioschoolapi.domain.recap.entity

import com.kioschool.kioschoolapi.global.common.entity.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Table

/** 영상과 포스터에 그릴 그림을 고르려고 AI에게 물은 답. 같은 메뉴는 다시 묻지 않는다. */
@Entity
@Table(name = "menu_label")
class MenuLabel(
    val name: String,
    val description: String,
    @Column(columnDefinition = "TEXT")
    var label: String
) : BaseEntity()
