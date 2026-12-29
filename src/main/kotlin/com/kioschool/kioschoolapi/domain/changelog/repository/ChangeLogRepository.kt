package com.kioschool.kioschoolapi.domain.changelog.repository

import com.kioschool.kioschoolapi.domain.changelog.entity.ChangeLog
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.LocalDateTime

interface ChangeLogRepository : JpaRepository<ChangeLog, Long> {
    // 파생 delete는 행을 전부 읽어 한 건씩 지우므로, 이력이 많이 쌓인 주점도 한 번에 지우도록 벌크로 둔다.
    @Modifying
    @Query("delete from ChangeLog c where c.workspaceId = :workspaceId")
    fun deleteByWorkspaceId(@Param("workspaceId") workspaceId: Long)

    @Query(
        "select c from ChangeLog c where c.workspaceId = :workspaceId " +
            "and c.createdAt >= :start and c.createdAt < :end " +
            "and c.targetType = com.kioschool.kioschoolapi.domain.changelog.entity.ChangeTargetType.ORDER " +
            "and c.field = 'status' and c.newValue = 'SERVED' " +
            "order by c.createdAt"
    )
    fun findOrderServedLogs(
        @Param("workspaceId") workspaceId: Long,
        @Param("start") start: LocalDateTime,
        @Param("end") end: LocalDateTime
    ): List<ChangeLog>

    @Query(
        "select c from ChangeLog c where c.workspaceId = :workspaceId " +
            "and c.createdAt >= :start and c.createdAt < :end " +
            "and c.targetType = com.kioschool.kioschoolapi.domain.changelog.entity.ChangeTargetType.PRODUCT " +
            "and c.field = 'status' " +
            "order by c.createdAt, c.id"
    )
    fun findProductStatusLogs(
        @Param("workspaceId") workspaceId: Long,
        @Param("start") start: LocalDateTime,
        @Param("end") end: LocalDateTime
    ): List<ChangeLog>

    @Query(
        "select c from ChangeLog c where c.workspaceId = :workspaceId " +
            "and c.createdAt >= :start " +
            "and c.targetType = com.kioschool.kioschoolapi.domain.changelog.entity.ChangeTargetType.WORKSPACE " +
            "and c.field = 'table_count' " +
            "order by c.createdAt, c.id"
    )
    fun findTableCountLogsSince(
        @Param("workspaceId") workspaceId: Long,
        @Param("start") start: LocalDateTime
    ): List<ChangeLog>
}
