package com.kioschool.kioschoolapi.domain.salesrecord.controller

import com.kioschool.kioschoolapi.domain.salesrecord.dto.PrepQuantityRequest
import com.kioschool.kioschoolapi.domain.salesrecord.facade.PrepQuantityFacade
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import java.time.LocalDate

class AdminPrepQuantityControllerTest : DescribeSpec({
    val facade = mockk<PrepQuantityFacade>()
    val mockMvc: MockMvc = MockMvcBuilders.standaloneSetup(AdminPrepQuantityController(facade)).build()
    val request = slot<PrepQuantityRequest>()

    beforeTest { every { facade.getPrepQuantities("admin", 1L, capture(request)) } returns mockk(relaxed = true) }
    afterTest { clearAllMocks() }

    fun statusOf(openAt: String): Int = mockMvc.get("/admin/prep-quantities") {
        param("username", "admin")
        param("workspaceId", "1")
        param("date", "2027-05-21")
        param("openAt", openAt)
    }.andReturn().response.status

    it("여는 시각을 한국 시각 그대로 읽는다") {
        listOf("2027-05-21T18:30:00", "2027-05-21T18:30").forEach { openAt ->
            request.clear()
            statusOf(openAt)

            request.captured.openAt shouldBe LocalDate.of(2027, 5, 21).atTime(18, 30)
        }
    }

    it("시간대가 붙은 시각은 9시간 어긋나게 읽지 않고 거절한다") {
        listOf("2027-05-21T09:30:00Z", "2027-05-21T09:30:00.000Z", "2027-05-21T18:30:00+09:00").forEach { openAt ->
            statusOf(openAt) shouldBe 400
        }
    }
})
