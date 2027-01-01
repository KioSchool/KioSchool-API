package com.kioschool.kioschoolapi.domain.festival.repository

import com.kioschool.kioschoolapi.domain.festival.entity.WorkspaceOperatingDay
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
interface WorkspaceOperatingDayRepository : JpaRepository<WorkspaceOperatingDay, Long> {
    fun findAllByWorkspaceIdOrderByOperatingDate(workspaceId: Long): List<WorkspaceOperatingDay>
}
