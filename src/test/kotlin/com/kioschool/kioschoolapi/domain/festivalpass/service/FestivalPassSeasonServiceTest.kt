package com.kioschool.kioschoolapi.domain.festivalpass.service

import com.kioschool.kioschoolapi.domain.festivalpass.dto.SaveFestivalPassSeasonRequestBody
import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPassSeason
import com.kioschool.kioschoolapi.domain.festivalpass.repository.FestivalPassRepository
import com.kioschool.kioschoolapi.domain.festivalpass.repository.FestivalPassRequestRepository
import com.kioschool.kioschoolapi.domain.festivalpass.repository.FestivalPassSeasonRepository
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.time.LocalDate
import java.util.Optional

class FestivalPassSeasonServiceTest : DescribeSpec({
    val seasonRepository = mockk<FestivalPassSeasonRepository>()
    val requestRepository = mockk<FestivalPassRequestRepository>()
    val passRepository = mockk<FestivalPassRepository>()
    val sut = FestivalPassSeasonService(seasonRepository, requestRepository, passRepository)

    fun newSpring() = FestivalPassSeason(
        "2027 봄", LocalDate.of(2027, 1, 1), LocalDate.of(2027, 6, 30), LocalDate.of(2027, 5, 1), 4900, 9900, "2027-01"
    ).apply { fixtureId(3L) }

    val fallBody = SaveFestivalPassSeasonRequestBody(
        "2027 가을", LocalDate.of(2027, 7, 1), LocalDate.of(2027, 12, 31), LocalDate.of(2027, 9, 1), 5900, 9900, "2027-07"
    )
    val springBody = SaveFestivalPassSeasonRequestBody(
        "2027 봄", LocalDate.of(2027, 1, 1), LocalDate.of(2027, 6, 30), LocalDate.of(2027, 5, 1), 4900, 9900, "2027-01"
    )

    lateinit var spring: FestivalPassSeason

    fun given(requested: Boolean = false, issued: Boolean = false) {
        every { requestRepository.existsBySeasonId(3L) } returns requested
        every { passRepository.existsBySeasonId(3L) } returns issued
    }

    beforeTest {
        clearAllMocks()
        spring = newSpring()
        every { seasonRepository.findAll() } returns listOf(spring)
        every { seasonRepository.findById(3L) } returns Optional.of(spring)
        every { seasonRepository.saveAndFlush(any<FestivalPassSeason>()) } answers { firstArg() }
        given()
    }

    fun failsToCreate(body: SaveFestivalPassSeasonRequestBody, errorCode: ErrorCode) {
        shouldThrow<CustomException> { sut.create(body) }.errorCode shouldBe errorCode
        verify(exactly = 0) { seasonRepository.saveAndFlush(any<FestivalPassSeason>()) }
    }

    describe("create") {
        it("앞 시즌이 끝난 다음 날부터 시작하는 시즌을 등록한다") {
            val result = sut.create(fallBody.copy(code = " 2027 가을 "))

            result.code shouldBe "2027 가을"
            result.startsOn shouldBe LocalDate.of(2027, 7, 1)
            result.endsOn shouldBe LocalDate.of(2027, 12, 31)
            result.onSaleFrom shouldBe LocalDate.of(2027, 9, 1)
            result.price shouldBe 5900
            result.regularPrice shouldBe 9900
            result.refundPolicyVersion shouldBe "2027-07"
            result.inUse shouldBe false
        }

        it("하루라도 겹치면 등록하지 않는다") {
            failsToCreate(fallBody.copy(startsOn = LocalDate.of(2027, 6, 30)), ErrorCode.FESTIVAL_PASS_SEASON_OVERLAPPED)
        }

        it("다른 시즌 안에 드는 기간도 겹친 것이다") {
            val inside = fallBody.copy(
                startsOn = LocalDate.of(2027, 3, 1), endsOn = LocalDate.of(2027, 3, 31), onSaleFrom = LocalDate.of(2027, 3, 1)
            )
            failsToCreate(inside, ErrorCode.FESTIVAL_PASS_SEASON_OVERLAPPED)
        }

        it("같은 이름이면 등록하지 않는다") {
            failsToCreate(fallBody.copy(code = "2027 봄 "), ErrorCode.FESTIVAL_PASS_SEASON_ALREADY_EXISTS)
        }

        it("종료일이 시작일보다 빠르면 등록하지 않는다") {
            failsToCreate(fallBody.copy(endsOn = LocalDate.of(2027, 6, 30)), ErrorCode.INVALID_INPUT)
        }

        it("판매 시작일이 시즌 밖이면 등록하지 않는다") {
            failsToCreate(fallBody.copy(onSaleFrom = LocalDate.of(2027, 6, 30)), ErrorCode.INVALID_INPUT)
            failsToCreate(fallBody.copy(onSaleFrom = LocalDate.of(2028, 1, 1)), ErrorCode.INVALID_INPUT)
        }

        it("정가가 가격보다 낮으면 등록하지 않는다") {
            failsToCreate(fallBody.copy(regularPrice = 5000), ErrorCode.INVALID_INPUT)
        }
    }

    describe("update") {
        fun failsAsInUse(body: SaveFestivalPassSeasonRequestBody) {
            shouldThrow<CustomException> { sut.update(3L, body) }
                .errorCode shouldBe ErrorCode.FESTIVAL_PASS_SEASON_IN_USE
            spring.endsOn shouldBe LocalDate.of(2027, 6, 30)
        }

        it("아무도 사지 않았으면 기간을 줄이고 판매를 미룬다") {
            val result = sut.update(
                3L, springBody.copy(endsOn = LocalDate.of(2027, 6, 15), onSaleFrom = LocalDate.of(2027, 5, 8))
            )

            result.endsOn shouldBe LocalDate.of(2027, 6, 15)
            result.onSaleFrom shouldBe LocalDate.of(2027, 5, 8)
        }

        it("산 주점이 있어도 가격을 바꾸고 기간을 늘린다") {
            given(requested = true)

            val result = sut.update(3L, springBody.copy(price = 5900, endsOn = LocalDate.of(2027, 7, 5)))

            result.price shouldBe 5900
            result.endsOn shouldBe LocalDate.of(2027, 7, 5)
            result.inUse shouldBe true
        }

        it("요청한 주점이 있으면 기간을 줄이거나 판매를 미루지 못한다") {
            given(requested = true)

            failsAsInUse(springBody.copy(endsOn = LocalDate.of(2027, 6, 29)))
            failsAsInUse(springBody.copy(startsOn = LocalDate.of(2027, 1, 2)))
            failsAsInUse(springBody.copy(onSaleFrom = LocalDate.of(2027, 5, 2)))
        }

        it("무료로 발급만 했어도 기간을 줄이지 못한다") {
            given(issued = true)

            failsAsInUse(springBody.copy(endsOn = LocalDate.of(2027, 6, 29)))
        }

        it("다른 시즌과 겹치게 늘리지 못한다") {
            val fall = FestivalPassSeason(
                "2027 가을", fallBody.startsOn, fallBody.endsOn, fallBody.onSaleFrom, 4900, 9900, "2027-07"
            ).apply { fixtureId(4L) }
            every { seasonRepository.findAll() } returns listOf(spring, fall)

            shouldThrow<CustomException> { sut.update(3L, springBody.copy(endsOn = LocalDate.of(2027, 7, 1))) }
                .errorCode shouldBe ErrorCode.FESTIVAL_PASS_SEASON_OVERLAPPED
        }

        it("없는 시즌이면 404다") {
            every { seasonRepository.findById(9L) } returns Optional.empty()

            shouldThrow<CustomException> { sut.update(9L, springBody) }
                .errorCode shouldBe ErrorCode.FESTIVAL_PASS_SEASON_NOT_FOUND
        }
    }

    describe("getSeasons") {
        it("산 주점이 있는 시즌을 알린다") {
            every { seasonRepository.findAllByOrderByStartsOnDesc() } returns listOf(spring)
            given(issued = true)

            sut.getSeasons().map { it.code to it.inUse } shouldBe listOf("2027 봄" to true)
        }
    }
})
