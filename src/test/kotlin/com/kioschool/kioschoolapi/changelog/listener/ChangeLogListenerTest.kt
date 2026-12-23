package com.kioschool.kioschoolapi.changelog.listener

import com.kioschool.kioschoolapi.domain.account.event.AccountChangedEvent
import com.kioschool.kioschoolapi.domain.account.event.AccountSnapshot
import com.kioschool.kioschoolapi.domain.changelog.entity.ChangeTargetType
import com.kioschool.kioschoolapi.domain.changelog.listener.ChangeLogListener
import com.kioschool.kioschoolapi.domain.changelog.service.ChangeLogService
import com.kioschool.kioschoolapi.domain.order.event.OrderProductComponentServedCountChangedEvent
import com.kioschool.kioschoolapi.domain.order.event.OrderProductServedCountChangedEvent
import com.kioschool.kioschoolapi.domain.order.event.OrderSessionExpectedEndAtChangedEvent
import com.kioschool.kioschoolapi.domain.order.event.OrderStatusChangedEvent
import com.kioschool.kioschoolapi.domain.product.event.ProductChangedEvent
import com.kioschool.kioschoolapi.domain.product.event.ProductDeletedEvent
import com.kioschool.kioschoolapi.domain.product.event.ProductSnapshot
import com.kioschool.kioschoolapi.domain.workspace.event.OrderSettingSnapshot
import com.kioschool.kioschoolapi.domain.workspace.event.WorkspaceOrderSettingChangedEvent
import com.kioschool.kioschoolapi.domain.workspace.event.WorkspacePostpaidSettingChangedEvent
import com.kioschool.kioschoolapi.domain.workspace.event.WorkspaceTableCountChangedEvent
import com.kioschool.kioschoolapi.global.common.enums.OrderStatus
import com.kioschool.kioschoolapi.global.common.enums.ProductStatus
import io.kotest.assertions.json.shouldEqualJson
import io.kotest.core.spec.style.DescribeSpec
import io.mockk.*
import java.time.LocalDateTime

class ChangeLogListenerTest : DescribeSpec({
    val changeLogService = mockk<ChangeLogService>()

    val sut = ChangeLogListener(changeLogService)

    beforeTest {
        every { changeLogService.record(any(), any(), any(), any(), any(), any()) } just Runs
    }

    afterTest {
        clearAllMocks()
    }

    describe("OrderStatusChangedEvent") {
        it("should record the status change by enum name") {
            sut.handle(OrderStatusChangedEvent(1L, 10L, OrderStatus.PAID, OrderStatus.CANCELLED))

            verify(exactly = 1) {
                changeLogService.record(1L, ChangeTargetType.ORDER, 10L, "status", "PAID", "CANCELLED")
            }
        }
    }

    describe("OrderProductServedCountChangedEvent") {
        it("should record the served count change") {
            sut.handle(OrderProductServedCountChangedEvent(1L, 20L, 1, 2))

            verify(exactly = 1) {
                changeLogService.record(1L, ChangeTargetType.ORDER_PRODUCT, 20L, "served_count", "1", "2")
            }
        }
    }

    describe("OrderProductComponentServedCountChangedEvent") {
        it("should record the component served count change") {
            sut.handle(OrderProductComponentServedCountChangedEvent(1L, 901L, 1, 2))

            verify(exactly = 1) {
                changeLogService.record(1L, ChangeTargetType.ORDER_PRODUCT_COMPONENT, 901L, "served_count", "1", "2")
            }
        }
    }

    describe("OrderSessionExpectedEndAtChangedEvent") {
        it("should keep seconds in the ISO value even when they are zero") {
            sut.handle(
                OrderSessionExpectedEndAtChangedEvent(
                    1L,
                    30L,
                    LocalDateTime.of(2026, 10, 5, 21, 30),
                    LocalDateTime.of(2026, 10, 5, 22, 0)
                )
            )

            verify(exactly = 1) {
                changeLogService.record(
                    1L,
                    ChangeTargetType.ORDER_SESSION,
                    30L,
                    "expected_end_at",
                    "2026-10-05T21:30:00",
                    "2026-10-05T22:00:00"
                )
            }
        }

        it("should record null when the session had no expected end") {
            sut.handle(
                OrderSessionExpectedEndAtChangedEvent(1L, 30L, null, LocalDateTime.of(2026, 10, 5, 22, 0, 15))
            )

            verify(exactly = 1) {
                changeLogService.record(
                    1L,
                    ChangeTargetType.ORDER_SESSION,
                    30L,
                    "expected_end_at",
                    null,
                    "2026-10-05T22:00:15"
                )
            }
        }
    }

    describe("ProductChangedEvent") {
        it("should record every tracked field separately") {
            val before = ProductSnapshot("감자전", 5000, ProductStatus.SELLING, 3L, "바삭한 감자전", "https://img/a.png")
            val after = ProductSnapshot("감자전(마감)", 3000, ProductStatus.SOLD_OUT, 4L, "마감 할인", "https://img/b.png")

            sut.handle(ProductChangedEvent(1L, 40L, before, after))

            verify(exactly = 1) {
                changeLogService.record(1L, ChangeTargetType.PRODUCT, 40L, "name", "감자전", "감자전(마감)")
            }
            verify(exactly = 1) {
                changeLogService.record(1L, ChangeTargetType.PRODUCT, 40L, "price", "5000", "3000")
            }
            verify(exactly = 1) {
                changeLogService.record(1L, ChangeTargetType.PRODUCT, 40L, "status", "SELLING", "SOLD_OUT")
            }
            verify(exactly = 1) {
                changeLogService.record(1L, ChangeTargetType.PRODUCT, 40L, "category_id", "3", "4")
            }
            verify(exactly = 1) {
                changeLogService.record(1L, ChangeTargetType.PRODUCT, 40L, "description", "바삭한 감자전", "마감 할인")
            }
            verify(exactly = 1) {
                changeLogService.record(
                    1L,
                    ChangeTargetType.PRODUCT,
                    40L,
                    "image_url",
                    "https://img/a.png",
                    "https://img/b.png"
                )
            }
            verify(exactly = 6) { changeLogService.record(any(), any(), any(), any(), any(), any()) }
        }

        it("should record null when the product had no category or image") {
            val before = ProductSnapshot("감자전", 5000, ProductStatus.SELLING, null, "", null)
            val after = ProductSnapshot("감자전", 5000, ProductStatus.SELLING, 4L, "", "https://img/b.png")

            sut.handle(ProductChangedEvent(1L, 40L, before, after))

            verify(exactly = 1) {
                changeLogService.record(1L, ChangeTargetType.PRODUCT, 40L, "category_id", null, "4")
            }
            verify(exactly = 1) {
                changeLogService.record(1L, ChangeTargetType.PRODUCT, 40L, "image_url", null, "https://img/b.png")
            }
        }
    }

    describe("ProductDeletedEvent") {
        it("should record the snapshot as JSON in the old value") {
            val oldValue = slot<String>()
            every {
                changeLogService.record(1L, ChangeTargetType.PRODUCT, 40L, "deleted", capture(oldValue), isNull())
            } just Runs

            sut.handle(
                ProductDeletedEvent(
                    1L,
                    40L,
                    ProductSnapshot("감자전", 5000, ProductStatus.HIDDEN, null, "바삭한 감자전", "https://img/a.png")
                )
            )

            verify(exactly = 1) {
                changeLogService.record(1L, ChangeTargetType.PRODUCT, 40L, "deleted", any(), isNull())
            }
            oldValue.captured shouldEqualJson """
                {"name":"감자전","price":5000,"status":"HIDDEN","categoryId":null,
                 "description":"바삭한 감자전","imageUrl":"https://img/a.png"}
            """
        }
    }

    describe("WorkspaceOrderSettingChangedEvent") {
        it("should record the time limit switch and the minutes separately") {
            sut.handle(
                WorkspaceOrderSettingChangedEvent(
                    1L,
                    OrderSettingSnapshot(true, 90L),
                    OrderSettingSnapshot(false, 120L)
                )
            )

            verify(exactly = 1) {
                changeLogService.record(1L, ChangeTargetType.WORKSPACE, 1L, "use_session_time_limit", "true", "false")
            }
            verify(exactly = 1) {
                changeLogService.record(1L, ChangeTargetType.WORKSPACE, 1L, "session_time_limit_minutes", "90", "120")
            }
            verify(exactly = 2) { changeLogService.record(any(), any(), any(), any(), any(), any()) }
        }
    }

    describe("WorkspacePostpaidSettingChangedEvent") {
        it("should record the postpaid switch") {
            sut.handle(WorkspacePostpaidSettingChangedEvent(1L, false, true))

            verify(exactly = 1) {
                changeLogService.record(1L, ChangeTargetType.WORKSPACE, 1L, "use_postpaid", "false", "true")
            }
        }
    }

    describe("WorkspaceTableCountChangedEvent") {
        it("should record the table count change") {
            sut.handle(WorkspaceTableCountChangedEvent(1L, 10, 15))

            verify(exactly = 1) {
                changeLogService.record(1L, ChangeTargetType.WORKSPACE, 1L, "table_count", "10", "15")
            }
        }
    }

    describe("AccountChangedEvent") {
        it("주인인 주점마다 은행·끝 4자리와 송금 수단 켜짐을 남긴다") {
            sut.handle(
                AccountChangedEvent(
                    listOf(1L, 2L),
                    AccountSnapshot("KB국민은행", "1234", tossOn = true, kakaoPayOn = true),
                    AccountSnapshot("신한은행", "5678", tossOn = true, kakaoPayOn = false)
                )
            )

            listOf(1L, 2L).forEach { workspaceId ->
                verify(exactly = 1) {
                    changeLogService.record(
                        workspaceId, ChangeTargetType.WORKSPACE, workspaceId, "account",
                        "KB국민은행 ****1234", "신한은행 ****5678"
                    )
                }
                verify(exactly = 1) {
                    changeLogService.record(workspaceId, ChangeTargetType.WORKSPACE, workspaceId, "toss_enabled", "true", "true")
                }
                verify(exactly = 1) {
                    changeLogService.record(workspaceId, ChangeTargetType.WORKSPACE, workspaceId, "kakaopay_enabled", "true", "false")
                }
            }
        }

        it("계좌가 없던 쪽은 계좌 칸을 비우고 송금 수단은 꺼짐으로 남긴다") {
            sut.handle(
                AccountChangedEvent(
                    listOf(1L),
                    AccountSnapshot("KB국민은행", "1234", tossOn = true, kakaoPayOn = false),
                    null
                )
            )

            verify(exactly = 1) {
                changeLogService.record(1L, ChangeTargetType.WORKSPACE, 1L, "account", "KB국민은행 ****1234", null)
            }
            verify(exactly = 1) {
                changeLogService.record(1L, ChangeTargetType.WORKSPACE, 1L, "toss_enabled", "true", "false")
            }
            verify(exactly = 1) {
                changeLogService.record(1L, ChangeTargetType.WORKSPACE, 1L, "kakaopay_enabled", "false", "false")
            }
        }
    }
})
