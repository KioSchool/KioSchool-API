package com.kioschool.kioschoolapi.global.discord.service

import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPassRequest
import com.kioschool.kioschoolapi.domain.inquiry.entity.Inquiry
import com.kioschool.kioschoolapi.domain.user.entity.User
import com.kioschool.kioschoolapi.domain.workspace.entity.Workspace
import com.kioschool.kioschoolapi.global.discord.api.DiscordApi
import com.kioschool.kioschoolapi.global.discord.dto.DiscordWebhookRequest
import org.springframework.beans.factory.annotation.Value
import org.springframework.scheduling.annotation.Async
import org.springframework.stereotype.Service
import java.time.format.DateTimeFormatter
import java.util.Locale

@Service
class DiscordService(
    @Value("\${discord.webhook-url}")
    private val webhookUrl: String,
    @Value("\${kioschool.base-url}")
    private val baseUrl: String,
    private val discordApi: DiscordApi
) {
    @Async
    fun sendUserRegister(user: User) {
        val message =
            """## [회원가입]
            |아이디: ${user.loginId}
            |이름: ${user.name}
            |이메일: ${user.email}
            """.trimMargin()

        send(message)
    }

    @Async
    fun sendWorkspaceCreate(workspace: Workspace) {
        val message =
            """## [워크스페이스 생성]
            |워크스페이스 ID: ${workspace.id}
            |워크스페이스 이름: ${workspace.name}
            |워크스페이스 생성자: ${workspace.owner.name}
            |바로가기: $baseUrl/admin/workspace/${workspace.id}
            """.trimMargin()

        send(message)
    }

    @Async
    fun sendRecapAlert(message: String) = send("## [RECAP]\n$message")

    @Async
    fun sendPopupResult(sender: String, result: String) {
        val message = """## [팝업 결과]
        |전송자: $sender
        $result
        """.trimMargin()

        send(message)
    }

    @Async
    fun sendInsightCardSummary(
        referenceDate: java.time.LocalDate,
        successCount: Int,
        failedWorkspaceIds: List<Long>
    ) {
        if (successCount == 0 && failedWorkspaceIds.isEmpty()) return

        val failedSection = if (failedWorkspaceIds.isEmpty()) "없음"
        else failedWorkspaceIds.joinToString(", ")

        val message =
            """## [데일리 인사이트 카드 생성]
            |기준일: $referenceDate
            |성공: ${successCount}건
            |실패 워크스페이스: $failedSection
            """.trimMargin()

        send(message)
    }

    // 개인정보를 지운 뒤라 회원 번호와 주점 수만 보낸다
    @Async
    fun sendUserWithdraw(userId: Long, workspaceCount: Int) {
        val message =
            """## [회원 탈퇴]
            |회원 번호: $userId
            |운영한 주점: ${workspaceCount}개
            """.trimMargin()

        send(message)
    }

    @Async
    fun sendInquiryPurgeSummary(purgedCount: Int, failedCount: Int) {
        if (purgedCount == 0 && failedCount == 0) return

        val message =
            """## [문의 파기 배치]
            |파기: ${purgedCount}건
            |실패: ${failedCount}건
            """.trimMargin()

        send(message)
    }

    fun sendInquiryCreated(inquiry: Inquiry) {
        val message =
            """## [신규 문의]
            |문의 ID: ${inquiry.id}
            |제목: ${inquiry.title}
            |첨부 이미지: ${inquiry.images.size}개
            |접수 시각: ${inquiry.createdAt}
            |관리자 확인: $baseUrl/super-admin/inquiries/${inquiry.id}
            """.trimMargin()

        send(message)
    }

    // 메일 내용은 외부 채널에 남기지 않으므로 제목과 보낸 사람을 넣지 않는다
    fun sendNewMail() {
        val message =
            """## [새 메일]
            |새 메일이 왔어요.
            |바로가기: $baseUrl/super-admin/mail
            """.trimMargin()

        send(message)
    }

    // 제목과 보낸 사람은 넣지 않는다
    fun sendMailSyncFailed() {
        val message =
            """## [메일 동기화 실패]
            |새 메일을 가져오지 못했어요. 서버 로그와 Resend 메일함을 확인해 주세요.
            """.trimMargin()

        send(message)
    }

    fun sendFestivalPassRequested(request: FestivalPassRequest, renamed: Boolean) {
        val title = if (renamed) "축제 패스 입금한 이름을 다시 적었어요" else "축제 패스 입금 확인"
        sendFestivalPass(title, request)
    }

    fun sendFestivalPassReminder(request: FestivalPassRequest) {
        sendFestivalPass("축제 패스 40분 넘게 기다리고 있어요", request)
    }

    // 다시 적은 입금자 이름은 탈퇴해도 디스코드에서 지울 수 없어 넣지 않는다
    private fun sendFestivalPass(title: String, request: FestivalPassRequest) {
        val amount = "%,d원".format(Locale.KOREA, request.amount)
        val message =
            """## [$title]
            |${request.workspaceName} (ID ${request.workspaceId})
            |보내는 사람 ${request.depositorName} · $amount
            |운영진 ${request.user.name} · ${request.requestedAt.format(REQUESTED_AT_FORMAT)}에 요청
            |확인하러 가기: $baseUrl/super-admin/festival-pass
            """.trimMargin()

        send(message)
    }

    private fun send(message: String) {
        discordApi.executeWebhook(webhookUrl, DiscordWebhookRequest(message)).execute()
    }

    companion object {
        private val REQUESTED_AT_FORMAT = DateTimeFormatter.ofPattern("M/d HH:mm")
    }
}
