package com.kioschool.kioschoolapi.global.logging

import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.kioschool.kioschoolapi.global.logging.aop.LoggingAspect
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldMatch
import io.kotest.matchers.string.shouldNotContain
import io.mockk.every
import io.mockk.mockk
import org.aspectj.lang.ProceedingJoinPoint
import org.aspectj.lang.reflect.MethodSignature
import org.slf4j.LoggerFactory
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest
import org.springframework.http.ResponseEntity
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.web.context.request.RequestContextHolder
import org.springframework.web.context.request.ServletRequestAttributes

private data class TableRow(val id: Long, val name: String)

private data class WorkspaceView(val id: Long, val name: String)

class LoggingAspectResponseSummaryTest : DescribeSpec({
    class SampleController

    val appender = ListAppender<ILoggingEvent>().apply { start() }
    (LoggerFactory.getLogger(LoggingAspect::class.java) as Logger).addAppender(appender)
    val sut = LoggingAspect(jacksonObjectMapper())

    fun call(httpMethod: String, result: Any?): String {
        RequestContextHolder.setRequestAttributes(ServletRequestAttributes(MockHttpServletRequest(httpMethod, "/sample")))
        val signature = mockk<MethodSignature>(relaxed = true) {
            every { declaringType } returns SampleController::class.java
            every { name } returns "handle"
            every { parameterNames } returns arrayOf("workspaceId")
        }
        val joinPoint = mockk<ProceedingJoinPoint> {
            every { this@mockk.signature } returns signature
            every { args } returns arrayOf(12L)
            every { proceed() } returns result
        }
        appender.list.clear()
        sut.logExecutionTime(joinPoint)
        return appender.list.single { it.formattedMessage.startsWith("<--") }.formattedMessage
    }

    afterEach { RequestContextHolder.resetRequestAttributes() }

    describe("GET 응답") {
        it("목록은 본문 대신 건수만 남기고, 걸린 시간 표기는 그대로 둔다") {
            val logged = call("GET", listOf(TableRow(1, "창가 1번"), TableRow(2, "창가 2번")))

            logged shouldContain "returned: [GET body omitted] ArrayList(size=2)"
            logged shouldNotContain "창가"
            logged shouldMatch Regex(""".* \(\d+ms\)$""")
        }

        it("객체는 클래스 이름만 남긴다") {
            val logged = call("GET", WorkspaceView(3, "키오 주점"))

            logged shouldContain "returned: [GET body omitted] WorkspaceView"
            logged shouldNotContain "키오 주점"
        }

        it("페이지는 이번 쪽 건수와 전체 건수를 남긴다") {
            val page = PageImpl(listOf(TableRow(1, "a"), TableRow(2, "b")), PageRequest.of(0, 2), 57)

            call("GET", page) shouldContain "returned: [GET body omitted] Page(size=2, total=57)"
        }

        it("ResponseEntity는 상태 코드와 본문 요약을 남긴다") {
            val logged = call("GET", ResponseEntity.ok(listOf(TableRow(1, "창가 1번"))))

            logged shouldContain "returned: [GET body omitted] ResponseEntity(status=200, body=SingletonList(size=1))"
            logged shouldNotContain "창가"
        }

        it("숫자·참거짓처럼 짧은 값은 그대로 남긴다") {
            call("GET", true) shouldContain "returned: [GET body omitted] true"
        }

        it("문자열은 길이만 남긴다") {
            call("GET", "https://kio-school.com/order?workspaceId=3") shouldContain
                "returned: [GET body omitted] String(length=42)"
        }

        it("없는 응답은 null로 남긴다") {
            call("GET", null) shouldContain "returned: [GET body omitted] null"
        }
    }

    describe("GET이 아닌 요청") {
        it("응답 본문을 지금처럼 다 남긴다") {
            val logged = call("POST", TableRow(1, "창가 1번"))

            logged shouldContain """returned: {"id":1,"name":"창가 1번"}"""
        }
    }
})
