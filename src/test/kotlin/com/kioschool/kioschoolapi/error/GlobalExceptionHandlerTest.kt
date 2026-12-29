package com.kioschool.kioschoolapi.error

import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.kioschool.kioschoolapi.domain.festival.dto.SettlementItemDto
import com.kioschool.kioschoolapi.domain.festival.dto.UpdateSettlementRequestBody
import com.kioschool.kioschoolapi.domain.festival.enums.SettlementItemKind
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.GlobalExceptionHandler
import com.kioschool.kioschoolapi.global.error.dto.ErrorResponse
import com.kioschool.kioschoolapi.global.error.dto.FieldErrorDetail
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import com.kioschool.kioschoolapi.global.logging.annotation.Masked
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import io.mockk.every
import io.mockk.mockk
import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.ConstraintViolation
import jakarta.validation.ConstraintViolationException
import jakarta.validation.Path
import org.slf4j.LoggerFactory
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.validation.BeanPropertyBindingResult
import org.springframework.validation.BindingResult
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.context.request.ServletWebRequest

data class MaskingDto(@Masked val password: String, val name: String)

class GlobalExceptionHandlerTest : DescribeSpec({
    val sut = GlobalExceptionHandler()

    fun request(uri: String): HttpServletRequest = mockk {
        every { requestURI } returns uri
    }

    describe("handleCustomException") {
        it("errorCode의 status/code/message로 응답한다") {
            val response = sut.handleCustomException(
                CustomException(ErrorCode.WORKSPACE_INACCESSIBLE),
                request("/admin/workspace/1"),
            )
            response.statusCode.value() shouldBe 405
            val body = response.body!!
            body.code shouldBe "WORKSPACE_INACCESSIBLE"
            body.message shouldBe "접근 불가능한 워크스페이스입니다."
            body.status shouldBe 405
            body.path shouldBe "/admin/workspace/1"
            body.errors shouldBe emptyList()
        }

        it("예금주 조회가 막힌 것은 직접 입력으로 이어지는 정상 흐름이라 서버 오류(5xx)로 응답하지 않는다") {
            val response = sut.handleCustomException(
                CustomException(ErrorCode.ACCOUNT_HOLDER_LOOKUP_UNAVAILABLE),
                request("/admin/account"),
            )
            response.statusCode.value() shouldBe 422
            response.body!!.code shouldBe "ACCOUNT_HOLDER_LOOKUP_UNAVAILABLE"
        }

        it("CustomException이 errors를 실어 오면 응답에 그대로 담는다") {
            val detail = FieldErrorDetail("positions[1].position", "(2, 0)", "이미 점유된 칸입니다.")
            val response = sut.handleCustomException(
                CustomException(ErrorCode.TABLE_POSITION_CONFLICT, errors = listOf(detail)),
                request("/admin/workspace/table/positions"),
            )
            response.statusCode.value() shouldBe 409
            response.body!!.errors shouldBe listOf(detail)
        }

        it("CustomException이 details를 실어 오면 응답에 그대로 담는다") {
            val details = mapOf("linkedSets" to listOf(mapOf("id" to 20L, "name" to "족발 막국수 세트")))
            val response = sut.handleCustomException(
                CustomException(ErrorCode.PRODUCT_USED_AS_SET_CONDITION, details = details),
                request("/admin/product"),
            )
            response.statusCode.value() shouldBe 409
            response.body!!.details shouldBe details
        }
    }

    describe("handleConstraintViolation") {
        it("INVALID_INPUT + 필드 errors로 응답한다") {
            // MockK cannot stub toString() on jakarta.validation.Path (it redeclares
            // toString() as an abstract interface method, and MockK still special-cases
            // Object-identity methods when recording `every {}`, throwing
            // "Missing mocked calls inside every { ... } block"). Use a tiny real
            // implementation instead of a mock for this one value.
            val path = object : Path {
                override fun iterator(): MutableIterator<Path.Node> = mutableListOf<Path.Node>().iterator()
                override fun toString(): String = "loginId"
            }
            val violation = mockk<ConstraintViolation<*>> {
                every { propertyPath } returns path
                every { invalidValue } returns ""
                every { message } returns "필수입니다."
                every { rootBeanClass } returns Any::class.java
            }
            val response = sut.handleConstraintViolation(
                ConstraintViolationException(setOf(violation)),
                request("/user/register"),
            )
            response.statusCode.value() shouldBe 400
            val body = response.body!!
            body.code shouldBe "INVALID_INPUT"
            body.errors.first().field shouldBe "loginId"
            body.errors.first().reason shouldBe "필수입니다."
        }
    }

    describe("handleUnexpected") {
        it("예상치 못한 예외는 INTERNAL_ERROR 500") {
            val response = sut.handleUnexpected(
                NoSuchElementException("boom"),
                request("/x"),
            )
            response.statusCode.value() shouldBe 500
            (response.body as ErrorResponse).code shouldBe "INTERNAL_ERROR"
        }
    }

    describe("handleMethodArgumentNotValid") {
        it("@Valid 실패를 INVALID_INPUT + errors[]로 변환한다") {
            val fieldError = org.springframework.validation.FieldError(
                "body", "name", "", false, null, null, "이름은 필수입니다.",
            )
            val bindingResult = mockk<BindingResult> {
                every { fieldErrors } returns listOf(fieldError)
                every { target } returns null
            }
            val ex = mockk<MethodArgumentNotValidException> {
                every { this@mockk.bindingResult } returns bindingResult
            }
            val webRequest = ServletWebRequest(request("/user/register"))

            val response = sut.handleMethodArgumentNotValid(
                ex, HttpHeaders(), HttpStatus.BAD_REQUEST, webRequest,
            )

            response!!.statusCode.value() shouldBe 400
            val body = response.body as ErrorResponse
            body.code shouldBe "INVALID_INPUT"
            body.errors.first().field shouldBe "name"
            body.errors.first().reason shouldBe "이름은 필수입니다."
        }
    }

    describe("handleMethodArgumentNotValid - masking") {
        it("@Masked 필드의 value는 응답에서 제거하고 일반 필드는 유지한다") {
            val passwordFieldError = org.springframework.validation.FieldError(
                "maskingDto", "password", "secret123", false, null, null, "비밀번호는 8자 이상",
            )
            val nameFieldError = org.springframework.validation.FieldError(
                "maskingDto", "name", "", false, null, null, "이름은 필수",
            )
            val bindingResult = mockk<BindingResult> {
                every { fieldErrors } returns listOf(passwordFieldError, nameFieldError)
                every { target } returns MaskingDto("secret123", "")
            }
            val ex = mockk<MethodArgumentNotValidException> {
                every { this@mockk.bindingResult } returns bindingResult
            }
            val webRequest = ServletWebRequest(request("/user/register"))

            val response = sut.handleMethodArgumentNotValid(
                ex, HttpHeaders(), HttpStatus.BAD_REQUEST, webRequest,
            )

            val body = response!!.body as ErrorResponse
            body.errors.first { it.field == "password" }.value shouldBe null
            body.errors.first { it.field == "name" }.value shouldBe ""
        }
    }

    describe("검증 오류 로그") {
        it("@LogMasked 값과 목록은 남기지 않고, 응답에는 그대로 돌려준다") {
            val target = UpdateSettlementRequestBody(
                version = 0, items = listOf(SettlementItemDto(SettlementItemKind.EXPENSE, "홍길동 식대", -1, 1)),
                reserveAmount = -5, memberCount = 1, memo = "비밀 메모"
            )
            val bindingResult = BeanPropertyBindingResult(target, "body")
            listOf("memo", "items", "items[0].name", "items[0].unitPrice", "reserveAmount").forEach {
                bindingResult.rejectValue(it, "invalid", "틀림")
            }
            val ex = mockk<MethodArgumentNotValidException> { every { this@mockk.bindingResult } returns bindingResult }
            val logger = LoggerFactory.getLogger(GlobalExceptionHandler::class.java) as Logger
            val appender = ListAppender<ILoggingEvent>().apply { start() }
            logger.addAppender(appender)

            val response = try {
                sut.handleMethodArgumentNotValid(
                    ex, HttpHeaders(), HttpStatus.BAD_REQUEST, ServletWebRequest(request("/admin/settlement"))
                )
            } finally {
                logger.detachAppender(appender)
            }

            val message = appender.list.single().formattedMessage
            message shouldNotContain "비밀 메모"
            message shouldNotContain "홍길동"
            message shouldContain "field=items[0].unitPrice, value=-1"
            message shouldContain "field=reserveAmount, value=-5"
            (response!!.body as ErrorResponse).errors.first { it.field == "memo" }.value shouldBe "비밀 메모"
        }
    }

    describe("handleExceptionInternal") {
        it("프레임워크 예외는 상태코드를 보존하고 HTTP 상태명을 code로 응답한다") {
            val response = sut.handleExceptionInternal(
                RuntimeException("boom"),
                null,
                HttpHeaders(),
                HttpStatus.INTERNAL_SERVER_ERROR,
                ServletWebRequest(request("/x")),
            )

            response!!.statusCode.value() shouldBe 500
            val body = response.body as ErrorResponse
            body.code shouldBe "INTERNAL_SERVER_ERROR"
            body.status shouldBe 500
        }
    }
})
