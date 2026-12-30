package com.kioschool.kioschoolapi.domain.festivalpass.dto

import com.fasterxml.jackson.databind.ObjectMapper
import com.kioschool.kioschoolapi.domain.festivalpass.enums.FestivalPassHistoryStatus
import com.kioschool.kioschoolapi.domain.festivalpass.event.FestivalPassMailEvent
import com.kioschool.kioschoolapi.domain.festivalpass.event.FestivalPassMailType
import com.kioschool.kioschoolapi.global.logging.util.LogMasking
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder
import java.time.LocalDateTime

class FestivalPassDtoLogMaskingTest : DescribeSpec({
    val mapper = LogMasking.loggingMapper(Jackson2ObjectMapperBuilder.json().build<ObjectMapper>())
    val at = LocalDateTime.of(2027, 5, 10, 12, 0)

    describe("로그 직렬화") {
        it("메일 이벤트에 다시 적은 이름이 남지 않는다") {
            val logged = mapper.writeValueAsString(
                FestivalPassMailEvent(
                    type = FestivalPassMailType.DEPOSIT_NOT_FOUND,
                    userId = 31L,
                    workspaceId = 207L,
                    amount = 4900,
                    depositorName = "K207",
                    expiresOn = at.toLocalDate(),
                    reportedDepositorName = "박바다"
                )
            )

            logged shouldNotContain "박바다"
        }

        it("지난 기록에 처리한 사람의 이름이 남지 않는다") {
            val logged = mapper.writeValueAsString(
                FestivalPassHistoryRowDto(
                    requestId = 11L,
                    passId = 21L,
                    season = "2027-SPRING",
                    workspace = FestivalPassWorkspaceDto(207L, "컴공 주점"),
                    ownerName = "김운영",
                    amount = 4900,
                    depositorName = "K207",
                    reportedDepositorName = "박바다",
                    bankDepositorName = "이은행",
                    requestedAt = at,
                    status = FestivalPassHistoryStatus.ISSUED,
                    handledAt = at,
                    handledBy = "최관리",
                    reason = null
                )
            )

            listOf("김운영", "박바다", "이은행", "최관리").forEach { logged shouldNotContain it }
            logged shouldContain "K207"
        }
    }
})
