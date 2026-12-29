package com.kioschool.kioschoolapi.global.cache.serializer

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.node.ObjectNode
import com.kioschool.kioschoolapi.domain.order.dto.common.OrderProductDto
import com.kioschool.kioschoolapi.domain.product.dto.common.ProductDto
import com.kioschool.kioschoolapi.domain.statistics.dto.DailyOrderStatisticResponse
import com.kioschool.kioschoolapi.domain.statistics.dto.PopularProducts
import com.kioschool.kioschoolapi.domain.workspace.dto.common.FocalPointDto
import com.kioschool.kioschoolapi.domain.workspace.dto.common.WorkspaceImageDto
import com.kioschool.kioschoolapi.domain.workspace.dto.common.WorkspaceSettingDto
import com.kioschool.kioschoolapi.domain.workspace.entity.WorkspaceSetting
import com.kioschool.kioschoolapi.factory.SampleEntity
import com.kioschool.kioschoolapi.factory.SampleEntity.newProduct
import com.kioschool.kioschoolapi.factory.SampleEntity.newSetProduct
import com.kioschool.kioschoolapi.global.configuration.CacheConfiguration
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import java.time.LocalDate
import java.time.LocalDateTime

class CacheValueSerializerTest : DescribeSpec({
    val serializer = CacheConfiguration.cacheValueSerializer()

    describe("FocalPointDto") {
        it("should survive a cache round trip") {
            val image = WorkspaceImageDto(1L, "https://example.com/a.png", FocalPointDto(30, 12), null, null)

            serializer.deserialize(serializer.serialize(image)) shouldBe image
        }

        it("should not write the range check as a field") {
            String(serializer.serialize(FocalPointDto(30, 12))!!) shouldNotContain "InRange"
        }

        it("should read entries written before the range check was excluded") {
            val legacy = """["${FocalPointDto::class.java.name}",{"x":30,"y":12,"isInRange":true}]"""

            serializer.deserialize(legacy.toByteArray()) shouldBe FocalPointDto(30, 12)
        }
    }

    describe("ProductDto") {
        it("세트 구성품까지 캐시 왕복이 된다") {
            val dto = ProductDto.of(newSetProduct(20, listOf(newProduct(10), null)))

            serializer.deserialize(serializer.serialize(dto)) shouldBe dto
        }
    }

    // 배포 전 캐시 모양은 손으로 쓰지 않고, 지금 DTO를 직렬화한 뒤 새로 생긴 키를 지워 만든다.
    describe("배포 전 캐시 호환") {
        it("discountPrice가 없던 ProductDto 캐시를 읽는다") {
            val legacy = withoutKeys(serializer.serialize(ProductDto.of(newProduct(1))), "discountPrice")

            (serializer.deserialize(legacy) as ProductDto).discountPrice shouldBe null
        }

        it("components가 없던 ProductDto 캐시를 빈 구성품으로 읽는다") {
            val set = newSetProduct(20, listOf(newProduct(10)))
            val legacy = withoutKeys(serializer.serialize(ProductDto.of(set)), "components")

            (serializer.deserialize(legacy) as ProductDto).components shouldBe emptyList()
        }

        it("discountPrice·components가 없던 OrderProductDto 캐시를 읽는다") {
            val legacy = withoutKeys(
                serializer.serialize(OrderProductDto.of(SampleEntity.orderProduct1)), "discountPrice", "components"
            )

            val dto = serializer.deserialize(legacy) as OrderProductDto
            dto.discountPrice shouldBe null
            dto.components shouldBe emptyList()
        }

        it("usePostpaid가 없던 WorkspaceSettingDto 캐시를 후불 꺼짐으로 읽는다") {
            val legacy = withoutKeys(serializer.serialize(WorkspaceSettingDto.of(WorkspaceSetting())), "usePostpaid")

            (serializer.deserialize(legacy) as WorkspaceSettingDto).usePostpaid shouldBe false
        }

        it("firstOrderAt, lastOrderAt이 없던 통계 캐시를 읽는다") {
            val response = DailyOrderStatisticResponse(
                referenceDate = LocalDate.of(2026, 5, 19),
                totalSalesVolume = 0,
                totalRevenue = 0L,
                averageOrderAmount = 0,
                totalOrders = 0,
                averageOrdersPerTable = 0.0,
                tableTurnoverRate = 0.0,
                averageStayTimeMinutes = 0.0,
                previousDayComparison = null,
                salesByHour = emptyList(),
                popularProducts = PopularProducts(emptyList(), emptyList(), emptyList()),
                isRealTime = false,
                lastUpdated = LocalDateTime.of(2026, 5, 20, 9, 5),
                firstOrderAt = LocalDateTime.of(2026, 5, 19, 18, 0),
                lastOrderAt = LocalDateTime.of(2026, 5, 19, 23, 0)
            )
            val legacy = withoutKeys(serializer.serialize(response), "firstOrderAt", "lastOrderAt")

            (serializer.deserialize(legacy) as DailyOrderStatisticResponse).firstOrderAt shouldBe null
        }
    }
})

private fun withoutKeys(bytes: ByteArray?, vararg keys: String): ByteArray {
    val mapper = ObjectMapper()
    val tree = mapper.readTree(bytes)
    (tree[1] as ObjectNode).remove(keys.toList())
    return mapper.writeValueAsBytes(tree)
}
