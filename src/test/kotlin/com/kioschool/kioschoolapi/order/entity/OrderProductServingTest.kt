package com.kioschool.kioschoolapi.order.entity

import com.kioschool.kioschoolapi.factory.SampleEntity.newSetOrderProduct
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe

class OrderProductServingTest : DescribeSpec({
    describe("세트 주문 항목 서빙 수") {
        it("구성품별 floor(served / quantity)의 최솟값") {
            val op = newSetOrderProduct(1, quantity = 2, componentQuantities = listOf(1, 2))
            op.components[0].servedCount = 2
            op.components[1].servedCount = 3 // floor(3/2) = 1
            op.recalculateServedCountFromComponents()
            op.servedCount shouldBe 1
            op.isServed shouldBe false
        }

        it("세트(B 1개, C 2개)를 2개 주문해 B 2개, C 4개를 내주면 세트 2개 완료") {
            val op = newSetOrderProduct(1, quantity = 2, componentQuantities = listOf(1, 2))
            op.components[0].servedCount = 2
            op.components[1].servedCount = 4
            op.recalculateServedCountFromComponents()
            op.servedCount shouldBe 2
            op.isServed shouldBe true
        }

        it("따로 더 내준 구성품이 없으면 serveAllComponents(n)은 구성품을 세트 1개당 수량 × n으로 맞춤") {
            val op = newSetOrderProduct(1, quantity = 2, componentQuantities = listOf(1, 2))
            op.serveAllComponents(2)
            op.components.map { it.servedCount } shouldBe listOf(2, 4)
            op.servedCount shouldBe 2
            op.isServed shouldBe true

            op.serveAllComponents(0)
            op.components.map { it.servedCount } shouldBe listOf(0, 0)
            op.servedCount shouldBe 0
            op.isServed shouldBe false
        }

        it("세트 완료 수를 늘리면 모자란 구성품만 채우고 이미 더 나간 구성품은 그대로 둠") {
            val op = newSetOrderProduct(1, quantity = 5, componentQuantities = listOf(1, 2))
            op.components[0].servedCount = 5
            op.components[1].servedCount = 3
            op.recalculateServedCountFromComponents()
            op.servedCount shouldBe 1

            op.serveAllComponents(2)
            op.components.map { it.servedCount } shouldBe listOf(5, 4)
            op.servedCount shouldBe 2
            op.isServed shouldBe false

            op.serveAllComponents(5)
            op.components.map { it.servedCount } shouldBe listOf(5, 10)
            op.isServed shouldBe true
        }

        it("세트 완료 수를 줄이면 줄인 세트 수만큼만 구성품에서 뺌") {
            val op = newSetOrderProduct(1, quantity = 5, componentQuantities = listOf(1, 2))
            op.components[0].servedCount = 5
            op.components[1].servedCount = 5
            op.recalculateServedCountFromComponents()
            op.servedCount shouldBe 2

            op.serveAllComponents(1)
            op.components.map { it.servedCount } shouldBe listOf(4, 3)
            op.servedCount shouldBe 1

            op.serveAllComponents(0)
            op.components.map { it.servedCount } shouldBe listOf(3, 1)
            op.servedCount shouldBe 0
            op.isServed shouldBe false
        }

        it("세트 버튼으로 바꾼 뒤 구성품으로 다시 계산해도 세트 완료 수가 같음") {
            for (first in 0..6) for (second in 0..3) for (target in 0..3) {
                val op = newSetOrderProduct(1, quantity = 3, componentQuantities = listOf(2, 1))
                op.components[0].servedCount = first
                op.components[1].servedCount = second
                op.recalculateServedCountFromComponents()

                op.serveAllComponents(target)
                op.components.forEach { (it.servedCount in 0..it.totalQuantity()) shouldBe true }
                op.recalculateServedCountFromComponents()
                op.servedCount shouldBe target
            }
        }

        it("totalQuantity = 구성품 수량 × 세트 주문 수량") {
            newSetOrderProduct(1, quantity = 3, componentQuantities = listOf(2)).components[0].totalQuantity() shouldBe 6
        }

        it("구성품이 있으면 세트 항목") {
            newSetOrderProduct(1, quantity = 1, componentQuantities = listOf(1)).isSet() shouldBe true
            newSetOrderProduct(1, quantity = 1, componentQuantities = emptyList()).isSet() shouldBe false
        }
    }
})
