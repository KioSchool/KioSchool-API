package com.kioschool.kioschoolapi.domain.festival.entity

import com.kioschool.kioschoolapi.domain.workspace.entity.Workspace
import com.kioschool.kioschoolapi.global.common.entity.BaseEntity
import jakarta.persistence.*
import java.time.LocalDate

@Entity
@Table(name = "workspace_operating_day")
class WorkspaceOperatingDay(
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "workspace_id")
    val workspace: Workspace,

    @Column(name = "operating_date")
    val operatingDate: LocalDate
) : BaseEntity()
