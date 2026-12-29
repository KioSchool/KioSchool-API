package com.kioschool.kioschoolapi.domain.salesrecord.service

import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkDay
import com.kioschool.kioschoolapi.domain.benchmark.enums.BenchmarkGroupCode
import com.kioschool.kioschoolapi.domain.benchmark.service.BenchmarkGroup
import com.kioschool.kioschoolapi.domain.salesrecord.dto.LastBusinessDayEstimateDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.PrepBaseDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.PrepMenuDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.PrepQuantitiesDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.PrepQuantityRequest
import com.kioschool.kioschoolapi.domain.salesrecord.dto.SimilarTablesEstimateDto
import com.kioschool.kioschoolapi.domain.salesrecord.enums.ExpectedOrdersBasis
import com.kioschool.kioschoolapi.global.common.enums.UnavailableReason
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import kotlin.math.max
import kotlin.math.min
import kotlin.math.nextDown
import kotlin.math.roundToInt

/**
 * 오늘 메뉴를 몇 개씩 준비할지 계산한다. '어제'는 바로 앞 영업일(base)이다.
 * 추천 개수 = (어제 판 개수 + 품절로 못 판 개수) × 예상 주문 수 ÷ 어제 주문 수
 */
object PrepQuantityCalculator {
    // 지난 축제에서 마지막 날 주문이 전날보다 많았던 주점의 비율
    private const val LAST_DAY_INCREASE_SHARE = 0.8

    // 영업시간이 달라서 늘어난 주문은 지난 축제에서 많아야 2.2배였다. 이보다 크면 낮과 저녁처럼 견줄 수 없는 시간이다
    private const val MAX_GROWTH = 3

    /** @param similarTables 테이블 수가 비슷한 주점. 우리가 들어 있어도 된다 */
    fun calculate(
        request: PrepQuantityRequest,
        base: PrepBase?,
        similarTables: BenchmarkGroup,
        workspaceId: Long,
        isLastDay: Boolean
    ): PrepQuantitiesDto {
        val hours = openingHoursOf(request, base)
        val baseEstimate = if (base != null && hours != null) estimateFromBase(base, hours) else null
        val similarEstimate =
            if (similarTables.hasEnoughWorkspaces) {
                estimateFromSimilarTables(similarTables.daysByOtherWorkspace(workspaceId), hours)
            } else null
        val canRaiseLastDay = isLastDay && similarTables.code == BenchmarkGroupCode.SIMILAR_TABLES
        val (expectedOrders, basis) = expectedOrdersOf(request, baseEstimate, similarEstimate, canRaiseLastDay)

        return PrepQuantitiesDto(
            date = request.date,
            openAt = request.openAt ?: hours?.openAt(request.date),
            closeAt = request.closeAt ?: hours?.closeAt(request.date),
            expectedOrders = expectedOrders,
            expectedOrdersBasis = basis,
            estimates = PrepQuantitiesDto.Estimates(
                lastBusinessDay = LastBusinessDayEstimateDto(
                    orders = baseEstimate,
                    unavailableReason = missingReasonOf(base, baseEstimate)
                ),
                similarTables = SimilarTablesEstimateDto(
                    group = similarTables.code,
                    orders = similarEstimate,
                    workspaceCount = similarTables.workspaceCount,
                    unavailableReason = if (similarEstimate == null) UnavailableReason.NOT_ENOUGH_PEERS else null
                )
            ),
            lastDayIncreaseShare = if (isLastDay && base != null) LAST_DAY_INCREASE_SHARE else null,
            base = base?.let(::toDto),
            menus = if (base != null && expectedOrders != null) menusOf(base, expectedOrders) else emptyList(),
            unavailableReason = missingReasonOf(base, expectedOrders)
        )
    }

    private fun missingReasonOf(base: PrepBase?, orders: Int?): UnavailableReason? = when {
        base == null -> UnavailableReason.NO_ORDERS
        orders == null -> UnavailableReason.NOT_ENOUGH_RECORDS
        else -> null
    }

    /** 비운 시각은 어제와 같다고 본다. 어제가 없는데 하나라도 비웠으면 영업시간을 모른다. */
    private fun openingHoursOf(request: PrepQuantityRequest, base: PrepBase?): OpeningHours? {
        val openAt = request.openAt ?: base?.openingHours?.openAt(request.date) ?: return null
        val closeAt = request.closeAt ?: base?.openingHours?.closeAt(request.date) ?: return null
        if (openAt >= closeAt) {
            throw CustomException(ErrorCode.INVALID_INPUT, "닫는 시각은 여는 시각보다 늦어야 합니다.")
        }
        return OpeningHours.of(request.date, openAt, closeAt)
    }

    /** 어제 주문 가운데 오늘 영업시간에 든 것 + 어제보다 늘린 시간에 더 들어올 것. 견줄 수 없으면 null. */
    private fun estimateFromBase(base: PrepBase, hours: OpeningHours): Int? {
        val baseHours = base.openingHours
        // 영업시간에서 뺀 한두 건은 막 열었을 때나 닫기 직전에 들어온 것으로 센다
        val orderMinutes = base.orderTimes.map {
            OpeningHours.minuteOf(it).coerceIn(baseHours.openMinute, baseHours.closeMinute.nextDown())
        }
        val keptOrders = orderMinutes.count { it >= hours.openMinute && it < hours.closeMinute }

        val earlier = OpeningHours(hours.openMinute, min(hours.closeMinute, baseHours.openMinute))
        val later = OpeningHours(max(hours.openMinute, baseHours.closeMinute), hours.closeMinute)
        val addedShare = OrderTimeShare.between(earlier) + OrderTimeShare.between(later)

        val estimate = keptOrders + orderMinutes.size * addedShare / OrderTimeShare.between(baseHours)

        return if (estimate > orderMinutes.size * MAX_GROWTH) null else estimate.roundToInt()
    }

    /** 주점마다 하루 평균 주문 수를 오늘 영업시간에 맞춰 바꾸고, 그 가운데 값을 쓴다. */
    private fun estimateFromSimilarTables(daysByWorkspace: List<List<BenchmarkDay>>, hours: OpeningHours?): Int =
        median(
            daysByWorkspace.map { days ->
                val dailyOrders = days.map { it.totalOrders }.average()
                if (hours == null) dailyOrders
                else dailyOrders * OrderTimeShare.between(hours) / OrderTimeShare.between(averageHours(days))
            }
        ).roundToInt()

    private fun averageHours(days: List<BenchmarkDay>): OpeningHours {
        val hours = days.map { OpeningHours.between(it.firstOrderAt, it.lastOrderAt) }
        return OpeningHours(hours.map { it.openMinute }.average(), hours.map { it.closeMinute }.average())
    }

    private fun expectedOrdersOf(
        request: PrepQuantityRequest,
        baseEstimate: Int?,
        similarEstimate: Int?,
        canRaiseLastDay: Boolean
    ): Pair<Int?, ExpectedOrdersBasis?> {
        // 마지막 날은 전날보다 느는 주점이 많아 큰 쪽이 더 잘 맞는다
        val raised = canRaiseLastDay && baseEstimate != null && similarEstimate != null &&
            similarEstimate > baseEstimate

        return when {
            request.expectedOrders != null -> request.expectedOrders to ExpectedOrdersBasis.REQUESTED
            baseEstimate != null && !raised -> baseEstimate to ExpectedOrdersBasis.LAST_BUSINESS_DAY
            similarEstimate != null -> similarEstimate to ExpectedOrdersBasis.SIMILAR_TABLES
            else -> null to null
        }
    }

    private fun menusOf(base: PrepBase, expectedOrders: Int): List<PrepMenuDto> {
        val soldOuts = base.soldOuts.associateBy { it.productId }

        return MenuSalesCalculator.calculate(base.orders).menus.map { menu ->
            val soldOut = soldOuts[menu.productId]
            val shortageQuantity = if (soldOut == null) 0 else soldOut.shortageQuantity
            PrepMenuDto(
                productId = menu.productId,
                name = menu.name,
                soldQuantity = menu.quantity,
                shortageQuantity = shortageQuantity,
                recommendedQuantity = recommend(
                    menu.quantity + (shortageQuantity ?: 0), expectedOrders, base.orders.size
                )
            )
        }.sortedByDescending { it.recommendedQuantity }
    }

    // 모자라지 않게 올린다. 소수로 나누면 딱 떨어지는 값도 하나 더 나올 수 있어 정수로 계산한다
    private fun recommend(wantedQuantity: Int, expectedOrders: Int, baseOrders: Int): Int =
        ((wantedQuantity.toLong() * expectedOrders + baseOrders - 1) / baseOrders).toInt()

    private fun toDto(base: PrepBase) = PrepBaseDto(
        date = base.date,
        closed = base.closed,
        orderCount = base.orders.size,
        firstOrderAt = base.orderTimes.min(),
        lastOrderAt = base.orderTimes.max(),
        openAt = base.openingHours.openAt(base.date),
        closeAt = base.openingHours.closeAt(base.date)
    )

    private fun median(values: List<Double>): Double {
        val sorted = values.sorted()
        return (sorted[(sorted.size - 1) / 2] + sorted[sorted.size / 2]) / 2
    }
}
