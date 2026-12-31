package com.kioschool.kioschoolapi.domain.recap.facade

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.kioschool.kioschoolapi.domain.order.repository.OrderRepository
import com.kioschool.kioschoolapi.domain.product.repository.ProductRepository
import com.kioschool.kioschoolapi.domain.recap.dto.MenuLabelDto
import com.kioschool.kioschoolapi.domain.recap.dto.RecapJobDto
import com.kioschool.kioschoolapi.domain.recap.dto.RecapOrderDto
import com.kioschool.kioschoolapi.domain.recap.dto.RecapOrderMenuDto
import com.kioschool.kioschoolapi.domain.recap.dto.RedrawRequestDto
import com.kioschool.kioschoolapi.domain.recap.entity.FestivalRecap
import com.kioschool.kioschoolapi.domain.recap.entity.FestivalRecapPoster
import com.kioschool.kioschoolapi.domain.recap.enums.RecapFileType
import com.kioschool.kioschoolapi.domain.recap.service.MenuLabelService
import com.kioschool.kioschoolapi.domain.recap.service.RecapDrawingLimit
import com.kioschool.kioschoolapi.domain.recap.service.RecapService
import com.kioschool.kioschoolapi.factory.SampleEntity
import com.kioschool.kioschoolapi.factory.SampleEntity.SalesItem
import com.kioschool.kioschoolapi.factory.SampleEntity.newSalesOrder
import com.kioschool.kioschoolapi.factory.SampleEntity.orderSessionWithId
import com.kioschool.kioschoolapi.global.aws.S3Service
import com.kioschool.kioschoolapi.global.discord.service.DiscordService
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldMatch
import io.mockk.*
import org.springframework.dao.DataIntegrityViolationException
import java.time.LocalDate

class RecapWorkerFacadeTest : DescribeSpec({
    val recapService = mockk<RecapService>()
    val orderRepository = mockk<OrderRepository>()
    val productRepository = mockk<ProductRepository>()
    val s3Service = mockk<S3Service>()
    val menuLabelService = mockk<MenuLabelService>()
    val mapper = jacksonObjectMapper()
    val sut = RecapWorkerFacade(
        recapService, menuLabelService, mockk<RecapDrawingLimit>(), orderRepository, productRepository,
        s3Service, mockk<DiscordService>(), mapper, "dev"
    )
    val date = LocalDate.of(2027, 5, 20)
    val recap = FestivalRecap(SampleEntity.newWorkspace(1), date, date.plusDays(1), true, "token")

    afterEach { clearAllMocks() }

    it("일감에는 주점 이름과 전에 적어 둔 기록, 다시 그릴 포스터를 담는다") {
        recap.progress = """{"상태":"완료"}"""
        recap.posters += FestivalRecapPoster(recap, "포장").apply { redrawing = true; redrawNumber = 2 }
        recap.posters += FestivalRecapPoster(recap, "부적")
        every { recapService.claim(listOf(3), any()) } returns listOf(recap)

        sut.claim(listOf(3)) shouldBe listOf(
            RecapJobDto(
                0, recap.workspace.name, immediate = true, retry = false, progress = mapper.readTree("""{"상태":"완료"}"""),
                redraws = listOf(RedrawRequestDto("포장", 2))
            )
        )
    }

    it("그 축제의 주문을 시각 순으로 준다. 손님 이름은 넣지 않고, 팀과 머문 시간을 모르면 비운다") {
        val session = orderSessionWithId(12).apply {
            createdAt = date.atTime(18, 0)
            endAt = date.atTime(18, 55, 40)
        }
        every { recapService.get(9) } returns recap
        every { orderRepository.findValidOrders(1, date.atTime(9, 0), date.plusDays(2).atTime(9, 0)) } returns listOf(
            newSalesOrder(2, date.atTime(20, 0), SalesItem(12, name = "콜라", price = 2_000), tableNumber = 4),
            newSalesOrder(1, date.atTime(18, 3), SalesItem(11, name = "파전", price = 12_000, quantity = 2), tableNumber = 3, orderSession = session)
        )
        every { productRepository.findAllByWorkspaceIdOrderById(1) } returns
            listOf(SampleEntity.newProduct(11).apply { description = "오징어와 새우" })

        sut.getOrders(9) shouldBe listOf(
            RecapOrderDto(date.atTime(18, 3), 12, 56, 3, listOf(RecapOrderMenuDto("파전", 2, 12_000, "오징어와 새우"))),
            RecapOrderDto(date.atTime(20, 0), null, null, 4, listOf(RecapOrderMenuDto("콜라", 1, 2_000, null)))
        )
    }

    it("같은 메뉴의 답을 둘이 처음으로 같이 저장하면, 늦은 쪽은 앞의 답에 더한다") {
        val labels = listOf(MenuLabelDto("콜라", "", mapper.createObjectNode()))
        every { menuLabelService.save(labels) } throws DataIntegrityViolationException("uk_menu_label") andThenJust Runs

        sut.saveMenuLabels(labels)

        verify(exactly = 2) { menuLabelService.save(labels) }
    }

    it("파일마다 환경별 폴더 아래에 추측할 수 없는 자리를 내준다") {
        val path = slot<String>()
        every { s3Service.createUploadUrl(capture(path), "video/mp4", any()) } returns "https://s3/upload"
        every { s3Service.getPublicUrl(any()) } answers { "https://s3/${firstArg<String>()}" }

        sut.createFile(RecapFileType.MP4).run {
            uploadUrl shouldBe "https://s3/upload"
            url shouldBe "https://s3/${path.captured}"
            contentType shouldBe "video/mp4"
        }
        path.captured shouldMatch Regex("dev/recap/[0-9a-f-]{36}\\.mp4")
    }
})
