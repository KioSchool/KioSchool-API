package com.kioschool.kioschoolapi.domain.menuname.service

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.kioschool.kioschoolapi.domain.menuname.dto.MenuNameCandidate
import com.kioschool.kioschoolapi.domain.menuname.entity.MenuGroup
import com.kioschool.kioschoolapi.domain.menuname.enums.MenuGroupCode
import com.kioschool.kioschoolapi.domain.menuname.enums.MenuKind
import com.kioschool.kioschoolapi.factory.menuGroup
import com.kioschool.kioschoolapi.factory.seededMenuGroups
import com.sun.net.httpserver.HttpServer
import io.kotest.assertions.throwables.shouldThrowAny
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import java.net.InetSocketAddress

/** 라이브러리가 우리 okhttp, Jackson 버전과 맞물려 돌아가는지도 함께 보려고 가짜 서버에 실제로 요청을 보낸다. */
class MenuNameClassifierTest : DescribeSpec({
    val objectMapper = jacksonObjectMapper()
    val requests = mutableListOf<JsonNode>()
    val authorizations = mutableListOf<String?>()
    var stopReason = "end_turn"
    var answer = ""

    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/v1/messages") { exchange ->
            requests.add(objectMapper.readTree(exchange.requestBody))
            authorizations.add(exchange.requestHeaders.getFirst("Authorization"))
            val body = objectMapper.writeValueAsBytes(
                mapOf(
                    "id" to "msg_1", "type" to "message", "role" to "assistant", "model" to "claude-haiku-5-5",
                    "content" to listOf(
                        mapOf("type" to "thinking", "thinking" to "", "signature" to "s"),
                        mapOf("type" to "text", "text" to answer)
                    ),
                    "stop_reason" to stopReason, "stop_sequence" to null,
                    "usage" to mapOf("input_tokens" to 10, "output_tokens" to 10)
                )
            )
            exchange.responseHeaders.add("content-type", "application/json")
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        start()
    }
    val sut = MenuNameClassifier("test-key", "http://127.0.0.1:${server.address.port}", objectMapper)

    beforeEach {
        requests.clear()
        authorizations.clear()
        stopReason = "end_turn"
        answer = """{"answers":[{"number":1,"menu":"라면"},{"number":2,"menu":"모름"}]}"""
    }
    afterSpec { server.stop(0) }

    val candidates = listOf(MenuNameCandidate("교수님의눈물", 9000), MenuNameCandidate("별밤", 12000))

    it("이름마다 고른 묶음을 준다. 모른다고 한 이름은 null이다") {
        sut.classify(candidates, seededMenuGroups) shouldBe mapOf("교수님의눈물" to menuGroup(MenuGroupCode.RAMYEON), "별밤" to null)
    }

    it("메뉴 이름과 가격만 보내고, 답은 테이블에 있는 묶음에서만 고르게 한다") {
        val groups = seededMenuGroups + MenuGroup("added-1", "오믈렛", MenuKind.FOOD, comparable = true)

        sut.classify(candidates, groups)

        val request = requests.single()
        authorizations.single() shouldBe "Bearer test-key"
        request["model"].asText() shouldBe "claude-haiku-5-5"
        request["messages"].single()["content"].asText() shouldBe "1\t교수님의눈물\t9000\n2\t별밤\t12000"
        val choices = request["output_config"]["format"]["schema"]
            .at("/properties/answers/items/properties/menu/enum").map { it.asText() }
        choices shouldBe groups.map { it.label } + "모름"
    }

    it("묻지 않은 번호와 목록에 없는 답은 버린다") {
        answer = """{"answers":[{"number":1,"menu":"탕후루"},{"number":2,"menu":"황도"},{"number":7,"menu":"라면"}]}"""

        sut.classify(candidates, seededMenuGroups) shouldBe mapOf("별밤" to menuGroup(MenuGroupCode.CANNED_PEACH))
    }

    it("끝까지 답하지 못했으면 쓰지 않는다") {
        stopReason = "max_tokens"

        shouldThrowAny { sut.classify(candidates, seededMenuGroups) }.message shouldContain "max_tokens"
    }

    it("키가 없으면 꺼져 있다") {
        sut.isEnabled shouldBe true
        MenuNameClassifier("", "http://127.0.0.1:1", objectMapper).isEnabled shouldBe false
    }
})
