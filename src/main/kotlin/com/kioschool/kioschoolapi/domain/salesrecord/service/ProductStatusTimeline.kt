package com.kioschool.kioschoolapi.domain.salesrecord.service

import com.kioschool.kioschoolapi.domain.changelog.entity.ChangeLog
import com.kioschool.kioschoolapi.global.common.enums.ProductStatus
import java.time.LocalDateTime

/** 하루 동안 메뉴 하나의 상태가 바뀐 기록. logs는 한 건 이상이고 시각 순이다. */
class ProductStatusTimeline(private val logs: List<ChangeLog>) {
    fun isSellingAt(at: LocalDateTime): Boolean {
        val status = logs.lastOrNull { it.createdAt!! <= at }?.newValue ?: logs.first().oldValue
        return status == ProductStatus.SELLING.name
    }

    /**
     * 그날 누른 품절. 다 떨어져서 숨긴 메뉴도 못 파는 것은 같으므로, 숨겨도 다시 팔 때까지 이어진다.
     * 전날부터 이어진 품절은 그날 누른 것이 아니라서 뺀다.
     */
    fun soldOutPeriods(): List<SoldOutPeriod> {
        val periods = mutableListOf<SoldOutPeriod>()
        var soldOut = logs.first().oldValue == ProductStatus.SOLD_OUT.name
        var soldOutAt: LocalDateTime? = null

        logs.forEach { log ->
            when (log.newValue) {
                ProductStatus.SOLD_OUT.name -> if (!soldOut) {
                    soldOut = true
                    soldOutAt = log.createdAt
                }

                ProductStatus.SELLING.name -> {
                    soldOutAt?.let { periods.add(SoldOutPeriod(it, log.createdAt)) }
                    soldOut = false
                    soldOutAt = null
                }
            }
        }
        soldOutAt?.let { periods.add(SoldOutPeriod(it, null)) }
        return periods
    }
}

/** resumedAt이 null이면 그날 다시 팔지 않았다. */
data class SoldOutPeriod(val soldOutAt: LocalDateTime, val resumedAt: LocalDateTime?) {
    operator fun contains(at: LocalDateTime): Boolean = at >= soldOutAt && (resumedAt == null || at < resumedAt)
}
