package com.kioschool.kioschoolapi.domain.recap.controller

import com.kioschool.kioschoolapi.domain.recap.facade.RecapWorkerFacade
import com.kioschool.kioschoolapi.global.error.GlobalExceptionHandler
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.collections.shouldHaveAtLeastSize
import io.kotest.matchers.shouldBe
import io.mockk.*
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping

/** 이 주소는 로그인 없이 열려 있어 열쇠 하나로 지킨다. */
class RecapWorkerControllerTest : DescribeSpec({
    val facade = mockk<RecapWorkerFacade>()

    fun mvc(workerToken: String): MockMvc =
        MockMvcBuilders.standaloneSetup(RecapWorkerController(facade, workerToken))
            .setControllerAdvice(GlobalExceptionHandler())
            .build()

    fun MockMvc.call(method: HttpMethod, path: String, token: String?): Int {
        val builder = request(method, path).contentType(MediaType.APPLICATION_JSON).content("{}")
        token?.let { builder.header("X-Recap-Worker-Token", it) }
        return perform(builder).andReturn().response.status
    }

    // 새 주소를 더해도 빠지지 않게 컨트롤러에서 읽는다
    val endpoints = RecapWorkerController::class.java.declaredMethods.flatMap { method ->
        listOfNotNull(
            method.getAnnotation(GetMapping::class.java)?.let { HttpMethod.GET to it.value.first() },
            method.getAnnotation(PostMapping::class.java)?.let { HttpMethod.POST to it.value.first() },
            method.getAnnotation(PutMapping::class.java)?.let { HttpMethod.PUT to it.value.first() }
        )
    }.map { (method, path) -> method to "/recap-worker" + path.replace("{recapId}", "1") }

    afterEach { clearAllMocks() }

    it("열쇠가 없거나 틀리면 모든 주소가 401이고 아무 일도 하지 않는다") {
        endpoints shouldHaveAtLeastSize 8

        endpoints.forEach { (method, path) ->
            listOf(null, "", "wrong").forEach { mvc("secret").call(method, path, it) shouldBe 401 }
        }
        verify { facade wasNot Called }
    }

    it("서버에 열쇠를 정하지 않았으면 빈 열쇠로도 들어올 수 없다") {
        listOf(null, "").forEach { mvc("").call(HttpMethod.GET, "/recap-worker/recaps/1/orders", it) shouldBe 401 }
        verify { facade wasNot Called }
    }

    it("열쇠가 맞으면 들어온다") {
        every { facade.getOrders(1) } returns emptyList()

        mvc("secret").call(HttpMethod.GET, "/recap-worker/recaps/1/orders", "secret") shouldBe 200
    }
})
