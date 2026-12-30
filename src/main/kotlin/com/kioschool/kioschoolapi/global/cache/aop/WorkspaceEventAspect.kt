package com.kioschool.kioschoolapi.global.cache.aop

import com.kioschool.kioschoolapi.domain.workspace.entity.Workspace
import com.kioschool.kioschoolapi.domain.workspace.event.WorkspaceUpdatedEvent
import com.kioschool.kioschoolapi.global.aspect.WITHIN_APP
import org.aspectj.lang.annotation.AfterReturning
import org.aspectj.lang.annotation.Aspect
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Component

@Aspect
@Component
class WorkspaceEventAspect(
    private val eventPublisher: ApplicationEventPublisher
) {

    @AfterReturning(
        pointcut = "$WITHIN_APP && @annotation(com.kioschool.kioschoolapi.global.cache.annotation.WorkspaceUpdateEvent)",
        returning = "workspace"
    )
    fun handleWorkspaceUpdate(workspace: Workspace) {
        eventPublisher.publishEvent(WorkspaceUpdatedEvent(workspace.id))
    }
}
