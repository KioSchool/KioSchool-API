package com.kioschool.kioschoolapi.domain.festivalpass.schedule

import com.kioschool.kioschoolapi.domain.festivalpass.repository.FestivalPassRequestRepository
import com.kioschool.kioschoolapi.domain.festivalpass.service.FestivalPassRequestService
import com.kioschool.kioschoolapi.domain.festivalpass.service.WaitingTime
import com.kioschool.kioschoolapi.global.discord.service.DiscordService
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import java.time.LocalDateTime

@Component
class FestivalPassReminderScheduler(
    private val requestRepository: FestivalPassRequestRepository,
    private val requestService: FestivalPassRequestService,
    private val discordService: DiscordService,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    // 자정~오전 9시에는 디스코드가 울리지 않아야 해서 그 시간에는 돌지 않는다
    @Scheduled(cron = "0 */5 9-23 * * *", zone = "Asia/Seoul")
    fun remind() = remind(LocalDateTime.now())

    fun remind(now: LocalDateTime) {
        val submittedBefore = now.minusMinutes(REMIND_AFTER_MINUTES)

        requestRepository.findAllNotReminded(submittedBefore)
            .filter { WaitingTime.minutesBetween(it.lastSubmittedAt, now) >= REMIND_AFTER_MINUTES }
            .forEach { request ->
                runCatching {
                    // 서버 두 대가 같이 떠 있어도 먼저 잡은 쪽만 보낸다
                    if (requestService.claimReminder(request.id, now, submittedBefore)) {
                        discordService.sendFestivalPassReminder(request)
                    }
                }.onFailure { log.error("Reminder failed for festivalPassRequestId={}", request.id, it) }
            }
    }

    companion object {
        private const val REMIND_AFTER_MINUTES = 40L
    }
}
