package com.kioschool.kioschoolapi.domain.changelog.listener

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.kioschool.kioschoolapi.domain.account.event.AccountChangedEvent
import com.kioschool.kioschoolapi.domain.changelog.entity.ChangeTargetType
import com.kioschool.kioschoolapi.domain.changelog.service.ChangeLogService
import com.kioschool.kioschoolapi.domain.order.event.OrderProductComponentServedCountChangedEvent
import com.kioschool.kioschoolapi.domain.order.event.OrderProductServedCountChangedEvent
import com.kioschool.kioschoolapi.domain.order.event.OrderSessionExpectedEndAtChangedEvent
import com.kioschool.kioschoolapi.domain.order.event.OrderStatusChangedEvent
import com.kioschool.kioschoolapi.domain.product.event.ProductChangedEvent
import com.kioschool.kioschoolapi.domain.product.event.ProductDeletedEvent
import com.kioschool.kioschoolapi.domain.workspace.event.WorkspaceOrderSettingChangedEvent
import com.kioschool.kioschoolapi.domain.workspace.event.WorkspacePostpaidSettingChangedEvent
import com.kioschool.kioschoolapi.domain.workspace.event.WorkspaceTableCountChangedEvent
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

// 동기 @EventListener라 발행한 쪽 트랜잭션 안에서 저장된다.
// @TransactionalEventListener는 트랜잭션이 없는 ProductFacade에서 발화하지 않아 쓰지 않는다.
// 같은 값인지는 ChangeLogService.record가 거른다.
@Component
class ChangeLogListener(
    private val changeLogService: ChangeLogService
) {
    private val mapper = jacksonObjectMapper()

    @EventListener
    fun handle(event: OrderStatusChangedEvent) {
        changeLogService.record(
            event.workspaceId,
            ChangeTargetType.ORDER,
            event.orderId,
            "status",
            event.before.name,
            event.after.name
        )
    }

    @EventListener
    fun handle(event: OrderProductServedCountChangedEvent) {
        changeLogService.record(
            event.workspaceId,
            ChangeTargetType.ORDER_PRODUCT,
            event.orderProductId,
            "served_count",
            event.before.toString(),
            event.after.toString()
        )
    }

    @EventListener
    fun handle(event: OrderProductComponentServedCountChangedEvent) {
        changeLogService.record(
            event.workspaceId,
            ChangeTargetType.ORDER_PRODUCT_COMPONENT,
            event.orderProductComponentId,
            "served_count",
            event.before.toString(),
            event.after.toString()
        )
    }

    @EventListener
    fun handle(event: OrderSessionExpectedEndAtChangedEvent) {
        changeLogService.record(
            event.workspaceId,
            ChangeTargetType.ORDER_SESSION,
            event.orderSessionId,
            "expected_end_at",
            event.before?.let(::formatDateTime),
            event.after?.let(::formatDateTime)
        )
    }

    // 사진은 파일이 아니라 S3 주소만 남긴다. 바뀌면 이전 파일은 지워지므로 주소는 기록용이다.
    @EventListener
    fun handle(event: ProductChangedEvent) {
        val before = event.before
        val after = event.after
        recordProduct(event, "name", before.name, after.name)
        recordProduct(event, "price", before.price.toString(), after.price.toString())
        recordProduct(event, "status", before.status.name, after.status.name)
        recordProduct(event, "category_id", before.categoryId?.toString(), after.categoryId?.toString())
        recordProduct(event, "description", before.description, after.description)
        recordProduct(event, "image_url", before.imageUrl, after.imageUrl)
    }

    // 상품은 하드 삭제라 지운 뒤에는 원래 정보가 남지 않으므로 스냅샷을 통째로 남긴다.
    @EventListener
    fun handle(event: ProductDeletedEvent) {
        changeLogService.record(
            event.workspaceId,
            ChangeTargetType.PRODUCT,
            event.productId,
            "deleted",
            mapper.writeValueAsString(event.snapshot),
            null
        )
    }

    // 주문 설정은 주점마다 하나라 대상 id로 주점 id를 쓴다.
    // field 칸이 30자라 컬럼 이름(order_session_time_limit_minutes) 대신 줄인 이름을 쓴다.
    @EventListener
    fun handle(event: WorkspaceOrderSettingChangedEvent) {
        recordWorkspace(
            event.workspaceId,
            "use_session_time_limit",
            event.before.useTimeLimit.toString(),
            event.after.useTimeLimit.toString()
        )
        recordWorkspace(
            event.workspaceId,
            "session_time_limit_minutes",
            event.before.timeLimitMinutes.toString(),
            event.after.timeLimitMinutes.toString()
        )
    }

    @EventListener
    fun handle(event: WorkspacePostpaidSettingChangedEvent) {
        recordWorkspace(event.workspaceId, "use_postpaid", event.before.toString(), event.after.toString())
    }

    @EventListener
    fun handle(event: WorkspaceTableCountChangedEvent) {
        recordWorkspace(event.workspaceId, "table_count", event.before.toString(), event.after.toString())
    }

    // 계좌는 마스킹한 값(은행·끝 4자리)만 남긴다. 계좌가 없으면 손님 화면에 송금 수단도 없으므로 꺼짐으로 적는다.
    @EventListener
    fun handle(event: AccountChangedEvent) {
        event.workspaceIds.forEach { workspaceId ->
            recordWorkspace(workspaceId, "account", event.before?.masked, event.after?.masked)
            recordWorkspace(
                workspaceId,
                "toss_enabled",
                (event.before?.tossOn ?: false).toString(),
                (event.after?.tossOn ?: false).toString()
            )
            recordWorkspace(
                workspaceId,
                "kakaopay_enabled",
                (event.before?.kakaoPayOn ?: false).toString(),
                (event.after?.kakaoPayOn ?: false).toString()
            )
        }
    }

    private fun recordProduct(event: ProductChangedEvent, field: String, oldValue: String?, newValue: String?) {
        changeLogService.record(event.workspaceId, ChangeTargetType.PRODUCT, event.productId, field, oldValue, newValue)
    }

    private fun recordWorkspace(workspaceId: Long, field: String, oldValue: String?, newValue: String?) {
        changeLogService.record(workspaceId, ChangeTargetType.WORKSPACE, workspaceId, field, oldValue, newValue)
    }

    // LocalDateTime.toString()은 초가 0이면 생략해 값 형식이 섞이므로 초까지 고정한다.
    private fun formatDateTime(value: LocalDateTime): String = value.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
}
