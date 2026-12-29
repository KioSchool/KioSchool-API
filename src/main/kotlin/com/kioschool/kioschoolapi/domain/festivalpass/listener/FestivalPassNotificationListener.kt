package com.kioschool.kioschoolapi.domain.festivalpass.listener

import com.kioschool.kioschoolapi.domain.email.service.EmailService
import com.kioschool.kioschoolapi.domain.festivalpass.event.FestivalPassMailEvent
import com.kioschool.kioschoolapi.domain.festivalpass.event.FestivalPassRequestSubmittedEvent
import com.kioschool.kioschoolapi.domain.festivalpass.repository.FestivalPassRequestRepository
import com.kioschool.kioschoolapi.domain.festivalpass.service.FestivalPassMailCopy
import com.kioschool.kioschoolapi.domain.user.repository.UserRepository
import com.kioschool.kioschoolapi.global.discord.service.DiscordService
import com.kioschool.kioschoolapi.global.template.TemplateService
import org.slf4j.LoggerFactory
import org.springframework.data.repository.findByIdOrNull
import org.springframework.scheduling.annotation.Async
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.event.TransactionPhase
import org.springframework.transaction.event.TransactionalEventListener

@Component
class FestivalPassNotificationListener(
    private val requestRepository: FestivalPassRequestRepository,
    private val userRepository: UserRepository,
    private val discordService: DiscordService,
    private val emailService: EmailService,
    private val templateService: TemplateService,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @Async("taskExecutor")
    @Transactional(readOnly = true)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun on(event: FestivalPassRequestSubmittedEvent) {
        val request = requestRepository.findByIdOrNull(event.requestId) ?: return

        runCatching { discordService.sendFestivalPassRequested(request, event.renamed) }
            .onFailure { log.error("Discord notification failed for festivalPassRequestId={}", request.id, it) }
    }

    @Async("taskExecutor")
    @Transactional(readOnly = true)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun on(event: FestivalPassMailEvent) {
        val user = userRepository.findByIdOrNull(event.userId)
        val email = user?.takeIf { it.withdrawnAt == null }?.email
        if (email.isNullOrBlank()) {
            log.warn("Festival pass mail skipped for userId={}, type={}", event.userId, event.type)
            return
        }

        runCatching {
            val template = templateService.getFestivalPassEmailTemplate(event)
            emailService.sendEmailSync(email, FestivalPassMailCopy.of(event).subject, template)
        }.onFailure {
            log.error("Festival pass mail failed for userId={}, type={}", event.userId, event.type, it)
        }
    }
}
