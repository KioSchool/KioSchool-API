package com.kioschool.kioschoolapi.global.common.util

import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe

class QuantileTest : DescribeSpec({
    it("가운데 값은 순서와 상관없이 한가운데 값이다") {
        listOf(30.0, 10.0, 20.0).median() shouldBe 20.0
        listOf(40.0, 10.0, 20.0, 30.0).median() shouldBe 25.0
        listOf(7.0).median() shouldBe 7.0
    }

    it("두 값 사이의 지점은 거리만큼 섞는다") {
        val values = listOf(10.0, 20.0, 30.0, 40.0)

        values.quantile(0.25) shouldBe 17.5
        values.quantile(0.75) shouldBe 32.5
        values.quantile(0.0) shouldBe 10.0
        values.quantile(1.0) shouldBe 40.0
    }
})
