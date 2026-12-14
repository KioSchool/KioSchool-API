package com.kioschool.kioschoolapi.global.logging.aop

import com.fasterxml.jackson.databind.ObjectMapper
import com.kioschool.kioschoolapi.global.logging.util.LogMasking
import jakarta.servlet.ServletRequest
import jakarta.servlet.ServletResponse
import org.aspectj.lang.ProceedingJoinPoint
import org.aspectj.lang.annotation.Around
import org.aspectj.lang.annotation.Aspect
import org.aspectj.lang.annotation.Pointcut
import org.aspectj.lang.reflect.MethodSignature
import org.slf4j.LoggerFactory
import org.slf4j.MDC
import org.springframework.data.domain.Page
import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Component
import org.springframework.util.StopWatch
import org.springframework.web.context.request.RequestContextHolder
import org.springframework.web.context.request.ServletRequestAttributes
import org.springframework.web.multipart.MultipartFile
import java.util.UUID
import kotlin.coroutines.Continuation

@Aspect
@Component
class LoggingAspect(private val objectMapper: ObjectMapper) {

    companion object {
        const val OMITTED_GET_BODY = "[GET body omitted]"
    }

    private val log = LoggerFactory.getLogger(this.javaClass)

    // 로그 전용 직렬화. 입금자명·이메일·계좌 같은 개인정보를 가린다(HTTP 응답은 원래 objectMapper를 쓰므로 그대로).
    private val logMapper = LogMasking.loggingMapper(objectMapper)

    @Pointcut("within(@org.springframework.web.bind.annotation.RestController *)")
    fun isApiService() {
    }

    @Around("isApiService()")
    fun logExecutionTime(joinPoint: ProceedingJoinPoint): Any? {
        val signature = joinPoint.signature as MethodSignature
        signature.method
        val args = joinPoint.args

        // 1. 마지막 인자가 Continuation인지 확인 (suspend 함수 여부 체크)
        val isSuspend = args.isNotEmpty() && args.last() is Continuation<*>

        return if (isSuspend) {
            // suspend 함수인 경우 전용 처리 로직 호출
            proceedSuspend(joinPoint)
        } else {
            // 일반 함수인 경우 기존 로직 수행
            proceedNormal(joinPoint)
        }
    }

    // 일반 함수용 처리
    private fun proceedNormal(joinPoint: ProceedingJoinPoint): Any? {
        val requestId = UUID.randomUUID().toString().substring(0, 8)
        MDC.put("requestId", requestId)

        val stopWatch = StopWatch().apply { start() }
        val className = joinPoint.signature.declaringType.simpleName
        val methodName = joinPoint.signature.name
        val filteredArgs = filterWebObjects(maskNamedArgs(joinPoint))

        log.info(
            "--> [{}] {}#{}() called with args: {}",
            requestId,
            className,
            methodName,
            safeSerialize(filteredArgs)
        )

        return try {
            val result = joinPoint.proceed()
            stopWatch.stop()
            log.info(
                "<-- [{}] {}#{}() returned: {} ({}ms)",
                requestId, className, methodName,
                describeResult(result),
                stopWatch.totalTimeMillis
            )
            result
        } catch (e: Exception) {
            val httpInfo = resolveHttpInfo()
            log.error(
                "<-- [{}] {}#{}() threw {}: {} | {} {}\n{}",
                requestId, className, methodName,
                e.javaClass.simpleName, e.message,
                httpInfo.first, httpInfo.second,
                formatStackTrace(e)
            )
            throw e
        } finally {
            MDC.remove("requestId")
        }
    }

    // suspend 함수용 처리
    private fun proceedSuspend(joinPoint: ProceedingJoinPoint): Any? {
        val requestId = UUID.randomUUID().toString().substring(0, 8)
        MDC.put("requestId", requestId)

        val className = joinPoint.signature.declaringType.simpleName
        val methodName = joinPoint.signature.name
        val maskedArgs = maskNamedArgs(joinPoint)
        val filteredArgs = filterWebObjects(maskedArgs.take(maskedArgs.size - 1).toTypedArray())

        log.info(
            "--> [SUSPEND] [{}] {}#{}() called with args: {}",
            requestId,
            className,
            methodName,
            safeSerialize(filteredArgs)
        )

        return try {
            joinPoint.proceed()
        } catch (e: Exception) {
            val httpInfo = resolveHttpInfo()
            log.error(
                "<-- [SUSPEND] [{}] {}#{}() threw {}: {} | {} {}\n{}",
                requestId, className, methodName,
                e.javaClass.simpleName, e.message,
                httpInfo.first, httpInfo.second,
                formatStackTrace(e)
            )
            throw e
        } finally {
            MDC.remove("requestId")
        }
    }

    // GET 응답 본문은 로그 용량의 대부분(2026-11-21 prod 기준 92%가 응답 본문, 테이블·실시간 주문 폴링)이라 형태·건수만 남긴다.
    // 같은 화면을 다시 불러오면 볼 수 있는 내용이고, 무엇을 바꿨는지 남겨야 하는 쓰기 요청은 본문을 그대로 남긴다
    private fun describeResult(result: Any?): String {
        val method = resolveHttpInfo().first
        if (method != "GET" && method != "HEAD") return safeSerialize(filterWebObjects(result))
        return "$OMITTED_GET_BODY ${summarize(result)}"
    }

    private fun summarize(obj: Any?): String = when (obj) {
        null -> "null"
        is Number, is Boolean, is Enum<*> -> obj.toString()
        is CharSequence -> "String(length=${obj.length})"
        is Page<*> -> "Page(size=${obj.numberOfElements}, total=${obj.totalElements})"
        is Collection<*> -> "${obj.javaClass.simpleName}(size=${obj.size})"
        is Map<*, *> -> "${obj.javaClass.simpleName}(size=${obj.size})"
        is Array<*> -> "Array(size=${obj.size})"
        is ResponseEntity<*> -> "ResponseEntity(status=${obj.statusCode.value()}, body=${summarize(obj.body)})"
        else -> obj.javaClass.simpleName
    }

    private fun resolveHttpInfo(): Pair<String, String> {
        val request = (RequestContextHolder.getRequestAttributes() as? ServletRequestAttributes)?.request
        return Pair(request?.method ?: "UNKNOWN", request?.requestURI ?: "UNKNOWN")
    }

    private fun formatStackTrace(e: Exception, maxLines: Int = 10): String {
        val lines = mutableListOf<String>()
        e.stackTrace.take(maxLines).forEach { lines.add("\tat $it") }
        if (e.stackTrace.size > maxLines) lines.add("\t... ${e.stackTrace.size - maxLines} more")
        e.cause?.let { cause ->
            lines.add("Caused by: $cause")
            cause.stackTrace.take(3).forEach { lines.add("\tat $it") }
        }
        return lines.joinToString("\n")
    }

    private fun safeSerialize(obj: Any?): String {
        return try {
            logMapper.writeValueAsString(obj)
        } catch (e: Exception) {
            log.warn("Failed to serialize object: {}", e.message)
            "[SERIALIZATION_ERROR]"
        }
    }

    // 맨 문자열 인자(@RequestParam email 등)는 속성 이름이 없으니 파라미터 이름으로 가린다
    private fun maskNamedArgs(joinPoint: ProceedingJoinPoint): Array<Any?> {
        val names = (joinPoint.signature as? MethodSignature)?.parameterNames
        return joinPoint.args.mapIndexed { i, arg ->
            val name = names?.getOrNull(i)
            if (arg is String && name != null) LogMasking.maskValue(name, arg) else arg
        }.toTypedArray()
    }

    private fun filterWebObjects(obj: Any?): Any? {
        return when (obj) {
            is Array<*> -> obj.filter { it !is Continuation<*> }.map { filterWebObjects(it) }
                .toTypedArray()

            is Collection<*> -> obj.filter { it !is Continuation<*> }.map { filterWebObjects(it) }
            is ServletRequest, is ServletResponse, is MultipartFile, is ByteArray, is Continuation<*> -> "[NON_SERIALIZABLE]"
            else -> obj
        }
    }
}