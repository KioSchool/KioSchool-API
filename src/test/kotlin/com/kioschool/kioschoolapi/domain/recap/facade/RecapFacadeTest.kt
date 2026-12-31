package com.kioschool.kioschoolapi.domain.recap.facade

import com.kioschool.kioschoolapi.domain.festivalpass.facade.FestivalPassGate
import com.kioschool.kioschoolapi.domain.festivalpass.service.FestivalPassService
import com.kioschool.kioschoolapi.domain.recap.dto.RecapDto
import com.kioschool.kioschoolapi.domain.recap.dto.RecapFacts
import com.kioschool.kioschoolapi.domain.recap.dto.RecapPosterDto
import com.kioschool.kioschoolapi.domain.recap.dto.RecapVideo
import com.kioschool.kioschoolapi.domain.recap.dto.SharedPosterDto
import com.kioschool.kioschoolapi.domain.recap.dto.SharedRecapDto
import com.kioschool.kioschoolapi.domain.recap.entity.FestivalRecap
import com.kioschool.kioschoolapi.domain.recap.entity.FestivalRecapPoster
import com.kioschool.kioschoolapi.domain.recap.enums.PosterChoice
import com.kioschool.kioschoolapi.domain.recap.enums.PosterStatus
import com.kioschool.kioschoolapi.domain.recap.enums.RecapStatus
import com.kioschool.kioschoolapi.domain.recap.service.RecapService
import com.kioschool.kioschoolapi.factory.SampleEntity
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.mockk.*
import java.time.LocalDate

class RecapFacadeTest : DescribeSpec({
    val gate = mockk<FestivalPassGate>()
    val passService = mockk<FestivalPassService>()
    val recapService = mockk<RecapService>()
    val registrar = mockk<RecapRegistrar>()
    val sut = RecapFacade(gate, passService, recapService, registrar)

    val date = LocalDate.of(2027, 5, 20)
    val workspace = SampleEntity.newWorkspace(1)
    val facts = RecapFacts(182, 240, 0.6, "두부김치", listOf("두부김치", "해장라면"), listOf("night"), 21)

    fun recap(status: RecapStatus = RecapStatus.READY) =
        FestivalRecap(workspace, date, date.plusDays(2), false, "token").apply {
            this.status = status
            displayName = "공대 주점"
            this.facts = facts
            videoUrl = "https://s3/video.mp4"
            videoSeconds = 40
            nicknameCardUrl = "https://s3/card.jpg"
            redrawCount = 1
            posters += FestivalRecapPoster(this, "포장").apply {
                this.status = PosterStatus.READY
                originalUrl = "https://s3/1.jpg"
                redrawnUrl = "https://s3/2.jpg"
                selected = PosterChoice.REDRAWN
            }
            posters += FestivalRecapPoster(this, "부적").apply { this.status = PosterStatus.EXCLUDED }
        }

    val expected = RecapDto(
        RecapStatus.READY, date, date.plusDays(2), "공대 주점", facts, RecapVideo("https://s3/video.mp4", 40), "https://s3/card.jpg",
        listOf(RecapPosterDto(0, "포장", PosterChoice.REDRAWN, "https://s3/1.jpg", "https://s3/2.jpg", false)),
        redrawsLeft = 1, shareToken = "token"
    )

    beforeEach { every { gate.open("admin", 1, date) } returns workspace }
    afterEach { clearAllMocks() }

    describe("getRecap") {
        it("다 된 포스터만 보여 준다. 뺀 것은 넣지 않는다") {
            every { recapService.find(1, date) } returns recap()

            sut.getRecap("admin", 1, date) shouldBe expected
        }

        it("열리기 전에는 상태만 준다") {
            listOf(RecapStatus.CREATING, RecapStatus.FAILED).forEach {
                every { recapService.find(1, date) } returns recap(it)

                sut.getRecap("admin", 1, date) shouldBe RecapDto(it, date)
            }
        }

        it("만든 적이 없으면 NOT_CREATED다") {
            every { recapService.find(1, date) } returns null

            sut.getRecap("admin", 1, date) shouldBe RecapDto(RecapStatus.NOT_CREATED, date)
        }

        it("패스가 없으면 읽지 않는다") {
            every { gate.open("admin", 1, date) } throws CustomException(ErrorCode.FESTIVAL_PASS_REQUIRED)

            shouldThrow<CustomException> { sut.getRecap("admin", 1, date) }
                .errorCode shouldBe ErrorCode.FESTIVAL_PASS_REQUIRED
            shouldThrow<CustomException> { sut.create("admin", 1, date) }
                .errorCode shouldBe ErrorCode.FESTIVAL_PASS_REQUIRED

            verify { listOf(recapService, registrar) wasNot Called }
        }
    }

    it("만들기를 누르면 등록하고 지금 상태를 준다") {
        every { registrar.register(workspace, date, any()) } returns recap(RecapStatus.CREATING)

        sut.create("admin", 1, date) shouldBe RecapDto(RecapStatus.CREATING, date)
    }

    describe("포스터 바꾸기") {
        it("그 축제의 패스를 확인한 뒤 바꾼다") {
            every { recapService.getStartDateOfPoster(1, 5) } returns date
            every { recapService.redraw(1, 5) } returns recap()
            every { recapService.selectPoster(1, 5, PosterChoice.ORIGINAL) } returns recap()

            sut.redraw("admin", 1, 5) shouldBe expected
            sut.selectPoster("admin", 1, 5, PosterChoice.ORIGINAL) shouldBe expected

            verify(exactly = 2) { gate.open("admin", 1, date) }
        }

        it("패스가 취소됐으면 바꾸지 않는다") {
            every { recapService.getStartDateOfPoster(1, 5) } returns date
            every { gate.open("admin", 1, date) } throws CustomException(ErrorCode.FESTIVAL_PASS_REQUIRED)

            shouldThrow<CustomException> { sut.redraw("admin", 1, 5) }
            shouldThrow<CustomException> { sut.selectPoster("admin", 1, 5, PosterChoice.ORIGINAL) }

            verify(exactly = 0) { recapService.redraw(any(), any()) }
            verify(exactly = 0) { recapService.selectPoster(any(), any(), any()) }
        }
    }

    describe("getShared") {
        it("고른 포스터만 주고 주점 번호와 공유 주소는 주지 않는다") {
            every { recapService.findByShareToken("token") } returns recap()
            every { passService.isUnlocked(workspace, date) } returns true

            sut.getShared("token") shouldBe SharedRecapDto(
                date, date.plusDays(2), "공대 주점", facts, RecapVideo("https://s3/video.mp4", 40), "https://s3/card.jpg",
                listOf(SharedPosterDto("포장", "https://s3/2.jpg"))
            )
        }

        it("없는 주소거나, 아직 안 열렸거나, 발급이 취소됐으면 404다") {
            every { passService.isUnlocked(workspace, date) } returns true
            listOf(null, recap(RecapStatus.CREATING)).forEach {
                every { recapService.findByShareToken("token") } returns it
                shouldThrow<CustomException> { sut.getShared("token") }.errorCode shouldBe ErrorCode.RECAP_NOT_FOUND
            }

            every { recapService.findByShareToken("token") } returns recap()
            every { passService.isUnlocked(workspace, date) } returns false
            shouldThrow<CustomException> { sut.getShared("token") }.errorCode shouldBe ErrorCode.RECAP_NOT_FOUND
        }
    }
})
