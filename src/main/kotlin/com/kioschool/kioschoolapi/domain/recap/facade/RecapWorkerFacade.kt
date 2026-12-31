package com.kioschool.kioschoolapi.domain.recap.facade

import com.fasterxml.jackson.databind.ObjectMapper
import com.kioschool.kioschoolapi.domain.order.repository.OrderRepository
import com.kioschool.kioschoolapi.domain.product.repository.ProductRepository
import com.kioschool.kioschoolapi.domain.recap.dto.DrawingCountDto
import com.kioschool.kioschoolapi.domain.recap.dto.MenuLabelDto
import com.kioschool.kioschoolapi.domain.recap.dto.RecapFileDto
import com.kioschool.kioschoolapi.domain.recap.dto.RecapJobDto
import com.kioschool.kioschoolapi.domain.recap.dto.RecapMenuKey
import com.kioschool.kioschoolapi.domain.recap.dto.RecapOrderDto
import com.kioschool.kioschoolapi.domain.recap.dto.RecapOrderMenuDto
import com.kioschool.kioschoolapi.domain.recap.dto.RecapReportRequestBody
import com.kioschool.kioschoolapi.domain.recap.dto.RedrawRequestDto
import com.kioschool.kioschoolapi.domain.recap.enums.RecapFileType
import com.kioschool.kioschoolapi.domain.recap.service.MenuLabelService
import com.kioschool.kioschoolapi.domain.recap.service.RecapDrawingLimit
import com.kioschool.kioschoolapi.domain.recap.service.RecapService
import com.kioschool.kioschoolapi.global.aws.S3Service
import com.kioschool.kioschoolapi.global.common.util.BusinessDay
import com.kioschool.kioschoolapi.global.discord.service.DiscordService
import org.springframework.beans.factory.annotation.Value
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Component
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID
import kotlin.math.roundToLong

/** 영상과 포스터를 만드는 프로그램이 부른다. 프로그램은 DB와 S3 열쇠를 갖지 않는다. */
@Component
class RecapWorkerFacade(
    private val recapService: RecapService,
    private val menuLabelService: MenuLabelService,
    private val recapDrawingLimit: RecapDrawingLimit,
    private val orderRepository: OrderRepository,
    private val productRepository: ProductRepository,
    private val s3Service: S3Service,
    private val discordService: DiscordService,
    private val objectMapper: ObjectMapper,
    @Value("\${cloud.aws.s3.default-path}")
    private val defaultPath: String
) {
    fun claim(workingIds: List<Long>): List<RecapJobDto> =
        recapService.claim(workingIds, LocalDateTime.now()).map { recap ->
            RecapJobDto(
                id = recap.id,
                name = recap.workspace.name,
                immediate = recap.immediate,
                retry = recap.retryRequested,
                progress = recap.progress?.let { objectMapper.readTree(it) },
                redraws = recap.posters.filter { it.redrawing }.map { RedrawRequestDto(it.kind, it.redrawNumber) }
            )
        }

    fun getOrders(recapId: Long): List<RecapOrderDto> {
        val recap = recapService.get(recapId)
        val workspaceId = recap.workspace.id
        val descriptions = productRepository.findAllByWorkspaceIdOrderById(workspaceId).associate { it.id to it.description }

        return orderRepository.findValidOrders(
            workspaceId, BusinessDay.startOf(recap.festivalStartDate), BusinessDay.endOf(recap.festivalEndDate)
        ).sortedWith(compareBy({ it.createdAt }, { it.id })).map { order ->
            val session = order.orderSession
            val endAt = session?.endAt
            RecapOrderDto(
                orderedAt = order.createdAt!!,
                teamId = session?.id,
                // 종료를 잊은 이용은 프로그램이 거른다. 비교하는 역대 기록도 이렇게 뽑았다
                stayMinutes = endAt?.let { (Duration.between(session.createdAt, it).seconds / 60.0).roundToLong() },
                tableNumber = order.tableNumber,
                menus = order.orderProducts.map {
                    RecapOrderMenuDto(it.productName, it.quantity, it.productPrice, descriptions[it.productId])
                }
            )
        }
    }

    fun report(recapId: Long, body: RecapReportRequestBody) = recapService.report(recapId, body, LocalDateTime.now())

    /** 20MB에 가까운 영상이 API를 거치지 않게 S3에 바로 올릴 주소를 준다. */
    fun createFile(type: RecapFileType): RecapFileDto {
        val path = "$defaultPath/recap/${UUID.randomUUID()}.${type.extension}"
        return RecapFileDto(
            uploadUrl = s3Service.createUploadUrl(path, type.contentType, UPLOAD_URL_LIFETIME),
            contentType = type.contentType,
            url = s3Service.getPublicUrl(path)
        )
    }

    fun findMenuLabels(menus: List<RecapMenuKey>): List<MenuLabelDto> = menuLabelService.find(menus)

    fun saveMenuLabels(labels: List<MenuLabelDto>) = try {
        menuLabelService.save(labels)
    } catch (e: DataIntegrityViolationException) {
        // 여러 주점의 RECAP을 같이 만들어 같은 메뉴를 동시에 저장할 수 있다. 이제는 앞의 답이 보인다
        menuLabelService.save(labels)
    }

    fun addDrawings(count: Int) = DrawingCountDto(recapDrawingLimit.add(count, LocalDate.now()))

    fun alert(message: String) = discordService.sendRecapAlert(message)

    companion object {
        private val UPLOAD_URL_LIFETIME = Duration.ofMinutes(30)
    }
}
