package com.kioschool.kioschoolapi.domain.festivalpass.listener

import com.kioschool.kioschoolapi.domain.email.service.EmailService
import com.kioschool.kioschoolapi.domain.festivalpass.enums.FestivalPassRequestStatus
import com.kioschool.kioschoolapi.domain.festivalpass.event.FestivalPassMailEvent
import com.kioschool.kioschoolapi.domain.festivalpass.event.FestivalPassMailType
import com.kioschool.kioschoolapi.domain.festivalpass.event.FestivalPassRequestSubmittedEvent
import com.kioschool.kioschoolapi.domain.festivalpass.repository.FestivalPassRequestRepository
import com.kioschool.kioschoolapi.domain.festivalpass.service.fixtureRequest
import com.kioschool.kioschoolapi.domain.festivalpass.service.fixtureUser
import com.kioschool.kioschoolapi.domain.user.repository.UserRepository
import com.kioschool.kioschoolapi.global.discord.api.DiscordApi
import com.kioschool.kioschoolapi.global.discord.dto.DiscordWebhookRequest
import com.kioschool.kioschoolapi.global.discord.service.DiscordService
import com.kioschool.kioschoolapi.global.template.TemplateService
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.mockk.*
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Optional

class FestivalPassNotificationListenerTest : DescribeSpec({
    val requestRepository = mockk<FestivalPassRequestRepository>()
    val userRepository = mockk<UserRepository>()
    val discordService = mockk<DiscordService>(relaxed = true)
    val emailService = mockk<EmailService>(relaxed = true)
    val templateService = mockk<TemplateService>()
    val sut = FestivalPassNotificationListener(
        requestRepository, userRepository, discordService, emailService, templateService
    )

    val request = fixtureRequest(11L, FestivalPassRequestStatus.REQUESTED)
    val mailEvent = FestivalPassMailEvent(
        type = FestivalPassMailType.ISSUED,
        userId = 21L,
        workspaceId = 31L,
        amount = 4900,
        depositorName = "K31",
        expiresOn = LocalDate.of(2027, 6, 30)
    )

    beforeTest {
        every { requestRepository.findById(11L) } returns Optional.of(request)
        every { templateService.getFestivalPassEmailTemplate(mailEvent) } returns "html"
    }

    afterTest { clearAllMocks() }

    describe("디스코드") {
        it("요청이 저장되면 디스코드를 보낸다") {
            sut.on(FestivalPassRequestSubmittedEvent(11L, renamed = false))

            verify(exactly = 1) { discordService.sendFestivalPassRequested(request, false) }
        }

        it("이름을 다시 적으면 다른 제목으로 보낸다") {
            sut.on(FestivalPassRequestSubmittedEvent(11L, renamed = true))

            verify(exactly = 1) { discordService.sendFestivalPassRequested(request, true) }
        }

        it("디스코드가 실패해도 예외를 밖으로 내지 않는다") {
            every { discordService.sendFestivalPassRequested(any(), any()) } throws RuntimeException("down")

            sut.on(FestivalPassRequestSubmittedEvent(11L, renamed = false))
        }
    }

    describe("디스코드 글") {
        val discordApi = mockk<DiscordApi>(relaxed = true)
        val discord = DiscordService("webhook", "https://kio-school.com", discordApi)
        val target = fixtureRequest(
            id = 12L,
            status = FestivalPassRequestStatus.REQUESTED,
            workspaceId = 207L,
            workspaceName = "공대 주점",
            user = fixtureUser(41L, name = "김하늘"),
            requestedAt = LocalDateTime.of(2027, 5, 10, 12, 12),
            reportedDepositorName = "박바다"
        )

        fun sent(action: () -> Unit): String {
            val body = slot<DiscordWebhookRequest>()
            action()
            verify { discordApi.executeWebhook("webhook", capture(body)) }
            return body.captured.content
        }

        val content = """
            |공대 주점 (ID 207)
            |보내는 사람 K207 · 4,900원
            |운영진 김하늘 · 5/10 12:12에 요청
            |확인하러 가기: https://kio-school.com/super-admin/festival-pass
        """.trimMargin()

        it("요청 글") {
            sent { discord.sendFestivalPassRequested(target, false) } shouldBe "## [축제 패스 입금 확인]\n$content"
        }

        it("이름을 다시 적은 글에는 적은 이름을 넣지 않는다") {
            sent { discord.sendFestivalPassRequested(target, true) } shouldBe
                "## [축제 패스 입금한 이름을 다시 적었어요]\n$content"
        }

        it("재알림 글") {
            sent { discord.sendFestivalPassReminder(target) } shouldBe
                "## [축제 패스 40분 넘게 기다리고 있어요]\n$content"
        }
    }

    describe("메일") {
        it("계정 이메일로 정한 제목의 메일을 보낸다") {
            every { userRepository.findById(21L) } returns Optional.of(fixtureUser(21L))

            sut.on(mailEvent)

            verify(exactly = 1) {
                emailService.sendEmailSync("u21@test.com", "[키오스쿨] 축제 패스를 쓸 수 있습니다", "html")
            }
        }

        it("메일이 실패해도 예외를 밖으로 내지 않는다") {
            every { userRepository.findById(21L) } returns Optional.of(fixtureUser(21L))
            every { emailService.sendEmailSync(any(), any(), any()) } throws RuntimeException("smtp")

            sut.on(mailEvent)

            verify(exactly = 1) { emailService.sendEmailSync(any(), any(), any()) }
        }

        it("이메일이 없으면 메일을 보내지 않는다") {
            every { userRepository.findById(21L) } returns Optional.of(fixtureUser(21L).apply { email = null })

            sut.on(mailEvent)

            verify(exactly = 0) { emailService.sendEmailSync(any(), any(), any()) }
        }

        it("탈퇴했으면 메일을 보내지 않는다") {
            every { userRepository.findById(21L) } returns
                Optional.of(fixtureUser(21L).apply { withdrawnAt = LocalDateTime.of(2027, 5, 1, 0, 0) })

            sut.on(mailEvent)

            verify(exactly = 0) { emailService.sendEmailSync(any(), any(), any()) }
        }
    }
})
