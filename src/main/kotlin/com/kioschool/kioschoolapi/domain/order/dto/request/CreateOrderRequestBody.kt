package com.kioschool.kioschoolapi.domain.order.dto.request

import com.kioschool.kioschoolapi.global.common.enums.PaymentMethod
import com.kioschool.kioschoolapi.global.common.interfaces.WorkspaceAware

data class CreateOrderRequestBody(
    override val workspaceId: Long,
    val tableHash: String?,
    val orderProducts: List<OrderProductRequestBody>,
    val customerName: String,
    // 구버전 프론트와 0원 주문은 보내지 않는다. 후불 주점이면 프론트가 POSTPAID를 보낸다(설정과 대조하지 않음).
    val paymentMethod: PaymentMethod? = null
) : WorkspaceAware
