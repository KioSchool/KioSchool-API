package com.kioschool.kioschoolapi.domain.workspace.repository

import com.kioschool.kioschoolapi.domain.workspace.entity.Workspace
import com.kioschool.kioschoolapi.domain.workspace.entity.WorkspaceTable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository
import java.util.*

@Repository
interface WorkspaceTableRepository : JpaRepository<WorkspaceTable, Long> {
    fun findByTableNumberAndWorkspace(tableNumber: Int, workspace: Workspace): WorkspaceTable
    fun findAllByWorkspaceOrderByTableNumber(workspace: Workspace): List<WorkspaceTable>
    fun countAllByWorkspace(workspace: Workspace): Long
    fun findAllByOrderSessionIsNotNull(): List<WorkspaceTable>
    fun findAllByWorkspaceIdAndOrderSessionIsNotNull(workspaceId: Long): List<WorkspaceTable>
    fun countByOrderSessionIsNotNull(): Long

    @Query("select count(distinct t.workspace.id) from WorkspaceTable t where t.orderSession is not null")
    fun countDistinctWorkspaceByOrderSessionIsNotNull(): Long
    fun findByTableHashAndWorkspace(
        tableHash: String,
        workspace: Workspace
    ): Optional<WorkspaceTable>

    fun findByIdAndWorkspace(id: Long, workspace: Workspace): Optional<WorkspaceTable>

    fun existsByWorkspaceAndPositionXAndPositionYAndIdNot(
        workspace: Workspace,
        positionX: Int,
        positionY: Int,
        id: Long
    ): Boolean

    fun findAllByWorkspaceAndTableNumberLessThanEqualOrderByTableNumber(
        workspace: Workspace,
        tableNumber: Int
    ): List<WorkspaceTable>
}
