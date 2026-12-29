package com.kioschool.kioschoolapi.domain.festivalpass.schedule

import com.kioschool.kioschoolapi.domain.festivalpass.enums.FestivalPassRequestStatus
import com.kioschool.kioschoolapi.domain.festivalpass.repository.FestivalPassRequestRepository
import com.kioschool.kioschoolapi.domain.festivalpass.service.FestivalPassRequestService
import com.kioschool.kioschoolapi.domain.festivalpass.service.fixtureRequest
import com.kioschool.kioschoolapi.global.discord.service.DiscordService
import io.kotest.core.spec.style.DescribeSpec
import io.mockk.*
import java.time.LocalDateTime

class FestivalPassReminderSchedulerTest : DescribeSpec({
    val requestRepository = mockk<FestivalPassRequestRepository>()
    val requestService = mockk<FestivalPassRequestService>()
    val discordService = mockk<DiscordService>(relaxed = true)
    val sut = FestivalPassReminderScheduler(requestRepository, requestService, discordService)

    fun requestAt(id: Long, at: LocalDateTime) =
        fixtureRequest(id, FestivalPassRequestStatus.REQUESTED, requestedAt = at)

    val noon = requestAt(11L, LocalDateTime.of(2027, 5, 10, 12, 12))

    beforeTest { every { requestService.claimReminder(any(), any(), any()) } returns true }

    afterTest { clearAllMocks() }

    describe("remind") {
        it("40분이 지나면 한 번 알린다") {
            val now = LocalDateTime.of(2027, 5, 10, 12, 55)
            every { requestRepository.findAllNotReminded(now.minusMinutes(40)) } returns listOf(noon)

            sut.remind(now)

            verify(exactly = 1) { requestService.claimReminder(11L, now, now.minusMinutes(40)) }
            verify(exactly = 1) { discordService.sendFestivalPassReminder(noon) }
        }

        it("다른 서버가 먼저 잡았으면 알리지 않는다") {
            every { requestRepository.findAllNotReminded(any()) } returns listOf(noon)
            every { requestService.claimReminder(11L, any(), any()) } returns false

            sut.remind(LocalDateTime.of(2027, 5, 10, 12, 55))

            verify(exactly = 0) { discordService.sendFestivalPassReminder(any()) }
        }

        it("새벽에는 알리지 않는다") {
            val night = requestAt(12L, LocalDateTime.of(2027, 5, 10, 23, 50))
            every { requestRepository.findAllNotReminded(any()) } returns listOf(night)

            sut.remind(LocalDateTime.of(2027, 5, 11, 2, 0))

            verify(exactly = 0) { requestService.claimReminder(any(), any(), any()) }
            verify(exactly = 0) { discordService.sendFestivalPassReminder(any()) }

            sut.remind(LocalDateTime.of(2027, 5, 11, 9, 30))

            verify(exactly = 1) { discordService.sendFestivalPassReminder(night) }
        }

        it("하나가 실패해도 남은 요청은 알린다") {
            val second = requestAt(13L, LocalDateTime.of(2027, 5, 10, 12, 0))
            every { requestRepository.findAllNotReminded(any()) } returns listOf(noon, second)
            every { discordService.sendFestivalPassReminder(noon) } throws RuntimeException("down")

            sut.remind(LocalDateTime.of(2027, 5, 10, 13, 0))

            verify(exactly = 1) { discordService.sendFestivalPassReminder(second) }
        }
    }
})
