package com.kioschool.kioschoolapi.global.template

import com.kioschool.kioschoolapi.domain.festivalpass.event.FestivalPassMailEvent
import com.kioschool.kioschoolapi.domain.festivalpass.event.FestivalPassMailType
import com.kioschool.kioschoolapi.domain.festivalpass.service.FestivalPassMailCopy
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import org.thymeleaf.spring6.SpringTemplateEngine
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver
import java.time.LocalDate

class TemplateServiceFestivalPassTest : DescribeSpec({
    // 표와 버튼이 빠지는지, 글이 이스케이프되는지까지 보려고 실제 틀을 그린다
    val templateEngine = SpringTemplateEngine().apply {
        setTemplateResolver(ClassLoaderTemplateResolver().apply {
            prefix = "templates/"
            suffix = ".html"
            characterEncoding = "UTF-8"
        })
    }
    val sut = TemplateService("https://kio-school.com", templateEngine)

    fun event(type: FestivalPassMailType, amount: Int = 4900, depositorName: String? = "K207") =
        FestivalPassMailEvent(
            type = type,
            userId = 21L,
            workspaceId = 207L,
            amount = amount,
            depositorName = depositorName,
            expiresOn = LocalDate.of(2027, 6, 30)
        )

    val buttonUrl = "https://kio-school.com/admin/workspace/207/festival-pass"
    val footer = "궁금한 점은 키오스쿨 문의하기로 보내 주시기 바랍니다."

    describe("getFestivalPassEmailTemplate") {
        it("발급") {
            val html = sut.getFestivalPassEmailTemplate(event(FestivalPassMailType.ISSUED))

            listOf(
                "입금이 확인되었습니다", "이제 축제 패스를 쓸 수 있습니다.", "금액", "4,900원",
                "쓸 수 있는 기간", "6월 30일까지", "쓸 수 있는 주점", "내 계정의 모든 주점",
                "축제 패스 보기", buttonUrl, "#eb6d09", footer
            ).forEach { html shouldContain it }
        }

        it("무료 발급에는 금액이 없다") {
            val html = sut.getFestivalPassEmailTemplate(
                event(FestivalPassMailType.ISSUED_FREE, amount = 0, depositorName = null)
            )

            listOf(
                "축제 패스를 무료로 발급해 드렸습니다", "이제 축제 패스를 쓸 수 있습니다.",
                "6월 30일까지", "내 계정의 모든 주점", "축제 패스 보기", buttonUrl, footer
            ).forEach { html shouldContain it }
            html shouldNotContain "원"
            html shouldNotContain "금액"
        }

        it("입금 확인 못 함") {
            val html = sut.getFestivalPassEmailTemplate(event(FestivalPassMailType.DEPOSIT_NOT_FOUND))

            listOf(
                "입금을 확인하지 못했습니다",
                "K207 이름으로 들어온 4,900원이 아직 없습니다. 이미 보냈다면 축제 패스 화면에서 입금한 이름을 알려 주시기 바랍니다. " +
                    "아직 보내지 않았다면 QR을 다시 볼 수 있습니다.",
                "축제 패스로 가기", buttonUrl, footer
            ).forEach { html shouldContain it }
            html shouldNotContain "<table"
        }

        it("이름을 다시 적었으면 두 이름을 알리고 다시 확인해 달라고 한다") {
            val html = sut.getFestivalPassEmailTemplate(
                event(FestivalPassMailType.DEPOSIT_NOT_FOUND).copy(reportedDepositorName = "김하늘")
            )

            html shouldContain
                "K207 또는 김하늘 이름으로 들어온 4,900원이 아직 없습니다. 이미 보냈다면 축제 패스 화면에서 입금한 이름을 다시 확인해 주시기 바랍니다. " +
                "아직 보내지 않았다면 QR을 다시 볼 수 있습니다."
        }

        it("다시 적은 이름도 이스케이프한다") {
            val html = sut.getFestivalPassEmailTemplate(
                event(FestivalPassMailType.DEPOSIT_NOT_FOUND).copy(reportedDepositorName = "<b>")
            )

            html shouldContain "K207 또는 &lt;b&gt; 이름으로"
            html shouldNotContain "<b>"
        }

        it("환불") {
            val html = sut.getFestivalPassEmailTemplate(event(FestivalPassMailType.REFUNDED))

            listOf(
                "4,900원을 돌려드렸습니다", "보내 주신 4,900원을 돌려드렸습니다. 통장을 확인해 주시기 바랍니다.", footer
            ).forEach { html shouldContain it }
            html shouldNotContain "<table"
            html shouldNotContain "<a "
        }

        it("발급한 뒤에 환불") {
            val html = sut.getFestivalPassEmailTemplate(event(FestivalPassMailType.PASS_REFUNDED))

            listOf(
                "4,900원을 돌려드렸습니다",
                "보내 주신 4,900원을 돌려드렸습니다. 통장을 확인해 주시기 바랍니다. " +
                    "이제 축제 패스는 쓸 수 없습니다. 주문과 테이블은 그대로입니다.",
                footer
            ).forEach { html shouldContain it }
            html shouldNotContain "<table"
            html shouldNotContain "<a "
        }

        it("취소") {
            val html = sut.getFestivalPassEmailTemplate(event(FestivalPassMailType.REVOKED))

            listOf(
                "축제 패스가 잘못 발급되어 취소했습니다",
                "다른 주점에 보낼 축제 패스가 잘못 발급되었습니다. 혼란을 드려 죄송합니다. 주문과 테이블은 그대로입니다.",
                footer
            ).forEach { html shouldContain it }
            html shouldNotContain "<table"
            html shouldNotContain "<a "
        }

        it("글을 이스케이프한다") {
            val html = sut.getFestivalPassEmailTemplate(
                event(FestivalPassMailType.DEPOSIT_NOT_FOUND, depositorName = "<b>")
            )

            html shouldContain "&lt;b&gt;"
        }
    }

    describe("제목") {
        it("종류마다 정한 제목을 쓴다") {
            FestivalPassMailType.entries.associateWith { FestivalPassMailCopy.of(event(it)).subject } shouldBe mapOf(
                FestivalPassMailType.ISSUED to "[키오스쿨] 축제 패스를 쓸 수 있습니다",
                FestivalPassMailType.ISSUED_FREE to "[키오스쿨] 축제 패스를 쓸 수 있습니다",
                FestivalPassMailType.DEPOSIT_NOT_FOUND to "[키오스쿨] 입금을 확인하지 못했습니다",
                FestivalPassMailType.REFUNDED to "[키오스쿨] 축제 패스 값을 돌려드렸습니다",
                FestivalPassMailType.PASS_REFUNDED to "[키오스쿨] 축제 패스 값을 돌려드렸습니다",
                FestivalPassMailType.REVOKED to "[키오스쿨] 축제 패스가 잘못 발급되어 취소했습니다"
            )
        }
    }
})
