package com.kioschool.kioschoolapi.domain.festivalpass.service

import com.kioschool.kioschoolapi.domain.festivalpass.event.FestivalPassMailEvent
import com.kioschool.kioschoolapi.domain.festivalpass.event.FestivalPassMailType
import java.util.Locale

/** 처리 결과 메일의 글. rows가 비어 있으면 표가 없고, buttonLabel이 null이면 버튼이 없다. */
data class FestivalPassMailCopy(
    val subject: String,
    val heading: String,
    val body: String,
    val rows: List<Pair<String, String>> = emptyList(),
    val buttonLabel: String? = null
) {
    companion object {
        private const val SUBJECT_PREFIX = "[키오스쿨] "
        private const val ISSUED_SUBJECT = "${SUBJECT_PREFIX}축제 패스를 쓸 수 있습니다"
        private const val ISSUED_BODY = "이제 축제 패스를 쓸 수 있습니다."
        private const val ISSUED_BUTTON = "축제 패스 보기"

        fun of(event: FestivalPassMailEvent): FestivalPassMailCopy {
            val amount = "%,d원".format(Locale.KOREA, event.amount)
            val periodRows = listOf(
                "쓸 수 있는 기간" to "${event.expiresOn.monthValue}월 ${event.expiresOn.dayOfMonth}일까지",
                "쓸 수 있는 주점" to "내 계정의 모든 주점"
            )

            return when (event.type) {
                FestivalPassMailType.ISSUED -> FestivalPassMailCopy(
                    subject = ISSUED_SUBJECT,
                    heading = "입금이 확인되었습니다",
                    body = ISSUED_BODY,
                    rows = listOf("금액" to amount) + periodRows,
                    buttonLabel = ISSUED_BUTTON
                )

                FestivalPassMailType.ISSUED_FREE -> FestivalPassMailCopy(
                    subject = ISSUED_SUBJECT,
                    heading = "축제 패스를 무료로 발급해 드렸습니다",
                    body = ISSUED_BODY,
                    rows = periodRows,
                    buttonLabel = ISSUED_BUTTON
                )

                FestivalPassMailType.DEPOSIT_NOT_FOUND -> {
                    val depositorName = requireNotNull(event.depositorName)
                    val reported = event.reportedDepositorName
                    val names = if (reported == null) depositorName else "$depositorName 또는 $reported"
                    // 이미 이름을 적은 사람에게는 알려 달라고 하지 않고 다시 확인해 달라고 한다
                    val ask = if (reported == null) "알려" else "다시 확인해"

                    FestivalPassMailCopy(
                        subject = "${SUBJECT_PREFIX}입금을 확인하지 못했습니다",
                        heading = "입금을 확인하지 못했습니다",
                        body = "$names 이름으로 들어온 ${amount}이 아직 없습니다. " +
                            "이미 보냈다면 축제 패스 화면에서 입금한 이름을 $ask 주시기 바랍니다. " +
                            "아직 보내지 않았다면 QR을 다시 볼 수 있습니다.",
                        buttonLabel = "축제 패스로 가기"
                    )
                }

                FestivalPassMailType.REFUNDED -> FestivalPassMailCopy(
                    subject = "${SUBJECT_PREFIX}축제 패스 값을 돌려드렸습니다",
                    heading = "${amount}을 돌려드렸습니다",
                    body = "보내 주신 ${amount}을 돌려드렸습니다. 통장을 확인해 주시기 바랍니다."
                )

                FestivalPassMailType.PASS_REFUNDED -> FestivalPassMailCopy(
                    subject = "${SUBJECT_PREFIX}축제 패스 값을 돌려드렸습니다",
                    heading = "${amount}을 돌려드렸습니다",
                    body = "보내 주신 ${amount}을 돌려드렸습니다. 통장을 확인해 주시기 바랍니다. " +
                        "이제 축제 패스는 쓸 수 없습니다. 주문과 테이블은 그대로입니다."
                )

                FestivalPassMailType.REVOKED -> FestivalPassMailCopy(
                    subject = "${SUBJECT_PREFIX}축제 패스가 잘못 발급되어 취소했습니다",
                    heading = "축제 패스가 잘못 발급되어 취소했습니다",
                    body = "다른 주점에 보낼 축제 패스가 잘못 발급되었습니다. 혼란을 드려 죄송합니다. " +
                        "주문과 테이블은 그대로입니다."
                )
            }
        }
    }
}
