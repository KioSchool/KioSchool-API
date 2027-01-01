package com.kioschool.kioschoolapi.domain.statistics.entity

import com.kioschool.kioschoolapi.domain.statistics.dto.DailyActivity
import com.kioschool.kioschoolapi.domain.statistics.dto.OrdersByHalfHour
import com.kioschool.kioschoolapi.domain.statistics.dto.PopularProducts
import com.kioschool.kioschoolapi.domain.statistics.dto.PreviousDayComparison
import com.kioschool.kioschoolapi.domain.statistics.dto.SalesByHour
import com.kioschool.kioschoolapi.domain.statistics.entity.converter.OrdersByHalfHourListConverter
import com.kioschool.kioschoolapi.domain.statistics.entity.converter.PopularProductsConverter
import com.kioschool.kioschoolapi.domain.statistics.entity.converter.PreviousDayComparisonConverter
import com.kioschool.kioschoolapi.domain.statistics.entity.converter.SalesByHourListConverter
import com.kioschool.kioschoolapi.domain.workspace.entity.Workspace
import com.kioschool.kioschoolapi.global.common.entity.BaseEntity
import jakarta.persistence.*
import java.time.LocalDate
import java.time.LocalDateTime

@Entity
@Table(name = "daily_order_statistic")
class DailyOrderStatistic(
    @ManyToOne(fetch = FetchType.LAZY)
    val workspace: Workspace,

    val referenceDate: LocalDate,
    val totalSalesVolume: Int,
    val totalRevenue: Long,
    val averageOrderAmount: Int,
    val totalOrders: Int,
    val averageOrdersPerTable: Double,
    val tableTurnoverRate: Double,
    val averageStayTimeMinutes: Double,

    @Convert(converter = PreviousDayComparisonConverter::class)
    @Column(columnDefinition = "TEXT")
    val previousDayComparison: PreviousDayComparison?,

    @Convert(converter = SalesByHourListConverter::class)
    @Column(columnDefinition = "TEXT")
    val salesByHour: List<SalesByHour>,

    @Convert(converter = PopularProductsConverter::class)
    @Column(columnDefinition = "TEXT")
    val popularProducts: PopularProducts,

    @Column(columnDefinition = "boolean default false")
    var excludedFromCalendar: Boolean = false,

    var firstOrderAt: LocalDateTime? = null,
    var lastOrderAt: LocalDateTime? = null,
    var usedTableCount: Int? = null,
    var soldMenuCount: Int? = null,
    var stayMinutesMedian: Int? = null,
    var servingMinutesMedian: Int? = null,

    @Convert(converter = OrdersByHalfHourListConverter::class)
    @Column(columnDefinition = "TEXT")
    var ordersByHalfHour: List<OrdersByHalfHour> = emptyList()
) : BaseEntity() {
    fun applyActivity(activity: DailyActivity) {
        firstOrderAt = activity.firstOrderAt
        lastOrderAt = activity.lastOrderAt
        usedTableCount = activity.usedTableCount
        soldMenuCount = activity.soldMenuCount
        stayMinutesMedian = activity.stayMinutesMedian
        servingMinutesMedian = activity.servingMinutesMedian
        ordersByHalfHour = activity.ordersByHalfHour
    }

    // 당일·전일 모두 주문이 없어 기본값뿐인 통계. 배치에서 만들지 않는다 (조회 시에는 HistoryStatisticsStrategy가 생성)
    fun isIdleDay(): Boolean =
        totalOrders == 0 && (previousDayComparison?.orderCountDifference ?: 0) == 0

    companion object {
        // 배치가 달력에서 자동으로 숨기는 기준. 이 이상인데 숨겨진 날은 사람이 숨긴 것이라, 축제 판정 기준과는 따로 둔다
        const val MIN_ORDERS_FOR_CALENDAR = 15
    }
}
