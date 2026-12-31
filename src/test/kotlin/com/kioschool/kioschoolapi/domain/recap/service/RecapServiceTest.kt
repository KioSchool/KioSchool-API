package com.kioschool.kioschoolapi.domain.recap.service

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.kioschool.kioschoolapi.domain.recap.dto.PosterReport
import com.kioschool.kioschoolapi.domain.recap.dto.RecapFacts
import com.kioschool.kioschoolapi.domain.recap.dto.RecapReportRequestBody
import com.kioschool.kioschoolapi.domain.recap.dto.RecapVideo
import com.kioschool.kioschoolapi.domain.recap.dto.RedrawReport
import com.kioschool.kioschoolapi.domain.recap.entity.FestivalRecap
import com.kioschool.kioschoolapi.domain.recap.enums.PosterChoice
import com.kioschool.kioschoolapi.domain.recap.enums.PosterStatus
import com.kioschool.kioschoolapi.domain.recap.enums.RecapStatus
import com.kioschool.kioschoolapi.domain.recap.repository.FestivalRecapRepository
import com.kioschool.kioschoolapi.domain.user.entity.User
import com.kioschool.kioschoolapi.domain.workspace.entity.Workspace
import com.kioschool.kioschoolapi.domain.workspace.entity.WorkspaceSetting
import com.kioschool.kioschoolapi.factory.newH2EntityManagerFactory
import com.kioschool.kioschoolapi.global.common.enums.UserRole
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory
import java.time.LocalDate
import java.time.LocalDateTime

/** 일감을 한 번만 내주는 것은 쿼리에 달려 있어 메모리 DB(H2)에 실제로 저장한다. */
class RecapServiceTest : DescribeSpec({
    val factoryBean = newH2EntityManagerFactory("recap-service")
    val entityManager = factoryBean.`object`!!.createEntityManager()
    val repository = JpaRepositoryFactory(entityManager).getRepository(FestivalRecapRepository::class.java)
    val sut = RecapService(repository)

    beforeEach { entityManager.transaction.begin() }
    afterEach {
        entityManager.transaction.rollback()
        entityManager.clear()
    }
    afterSpec {
        entityManager.close()
        factoryBean.destroy()
    }

    val mapper = jacksonObjectMapper()
    val date = LocalDate.of(2027, 5, 20)
    val now = LocalDateTime.of(2027, 5, 23, 9, 20)
    val facts = RecapFacts(182, 240, 0.6, "두부김치", listOf("두부김치", "해장라면"), listOf("night"), 21)
    val video = RecapVideo("https://s3/video.mp4", 40)
    val nicknameCardUrl = "https://s3/card.jpg"

    fun newRecap(startDate: LocalDate = date): FestivalRecap {
        val owner = User("owner", "test", "owner", null, UserRole.ADMIN, members = mutableListOf())
        entityManager.persist(owner)
        val workspace = Workspace(name = "공대 주점", owner = owner, workspaceSetting = WorkspaceSetting())
        entityManager.persist(workspace)
        return sut.register(workspace, startDate, startDate.plusDays(2), immediate = false)
    }

    fun reload(recap: FestivalRecap): FestivalRecap {
        entityManager.flush()
        entityManager.clear()
        return repository.findById(recap.id).get()
    }

    fun report(
        status: RecapStatus = RecapStatus.READY,
        posters: List<PosterReport> = listOf(PosterReport("포장", PosterStatus.READY, "https://s3/1.jpg")),
        finished: Boolean = true
    ) = RecapReportRequestBody(
        mapper.readTree("""{"상태":"완료"}"""), finished, status, "공대 주점", facts, video, nicknameCardUrl, posters
    )

    fun opened(): FestivalRecap = newRecap().also {
        sut.report(it.id, report(), now)
        reload(it)
    }

    fun redrawReport(number: Int, status: PosterStatus, url: String?) =
        report(posters = listOf(PosterReport("포장", PosterStatus.READY, "https://s3/1.jpg", RedrawReport(number, status, url))))

    describe("register") {
        it("같은 축제는 한 번만 등록하고, 있으면 있는 것을 준다") {
            val recap = newRecap()

            sut.register(recap.workspace, date, date.plusDays(2), immediate = true).id shouldBe recap.id

            repository.count() shouldBe 1
            recap.shareToken.length shouldBe 32
        }
    }

    describe("claim") {
        it("만들 것을 내주고, 10분 동안은 다시 내주지 않는다") {
            val recap = newRecap()

            sut.claim(emptyList(), now).map { it.id } shouldBe listOf(recap.id)
            sut.claim(emptyList(), now.plusMinutes(9)) shouldBe emptyList()
            sut.claim(emptyList(), now.plusMinutes(11)).map { it.id } shouldBe listOf(recap.id)
        }

        it("아직 만드는 중이라고 알린 것은 10분이 지나도 내주지 않는다. 구글을 한 시간 기다리는 포스터가 있다") {
            val recap = newRecap()
            sut.claim(emptyList(), now)
            sut.claim(listOf(recap.id), now.plusMinutes(8))

            sut.claim(emptyList(), now.plusMinutes(17)) shouldBe emptyList()
        }

        it("다 만든 것은 내주지 않고, 포스터를 다시 그려 달라고 하면 바로 내준다") {
            val recap = opened()
            sut.claim(emptyList(), now.plusHours(1)) shouldBe emptyList()

            sut.redraw(recap.workspace.id, reload(recap).posters.single().id)
            reload(recap)

            sut.claim(emptyList(), now.plusHours(1)).map { it.id } shouldBe listOf(recap.id)
        }
    }

    describe("report") {
        it("다 되면 열고, 프로그램이 적은 기록을 그대로 돌려준다") {
            val recap = opened()

            reload(recap).run {
                status shouldBe RecapStatus.READY
                openedAt shouldBe now
                displayName shouldBe "공대 주점"
                this.facts shouldBe facts
                videoUrl shouldBe video.url
                videoSeconds shouldBe 40
                this.nicknameCardUrl shouldBe nicknameCardUrl
                mapper.readTree(progress)["상태"].asText() shouldBe "완료"
                posters.map { it.kind to it.originalUrl } shouldBe listOf("포장" to "https://s3/1.jpg")
            }
        }

        it("이름이나 숫자나 영상이 없으면 열지 않는다") {
            val recap = newRecap()

            listOf(report().copy(video = null), report().copy(facts = null), report().copy(displayName = null)).forEach {
                shouldThrow<CustomException> { sut.report(recap.id, it, now) }.errorCode shouldBe ErrorCode.INVALID_INPUT
            }
        }

        it("별명 카드가 없어도 열고, 연 뒤에 오면 채운다. 그다음에 빠뜨리고 보내도 지우지 않는다") {
            val recap = newRecap()

            sut.report(recap.id, report().copy(nicknameCardUrl = null), now)
            reload(recap).run {
                status shouldBe RecapStatus.READY
                this.nicknameCardUrl shouldBe null
            }

            sut.report(recap.id, report(), now)
            reload(recap)
            sut.report(recap.id, report().copy(nicknameCardUrl = null), now)
            reload(recap).nicknameCardUrl shouldBe nicknameCardUrl
        }

        it("한 번 연 것은 다시 돌리는 중에도 닫지 않는다") {
            val recap = opened()

            sut.report(recap.id, report(status = RecapStatus.CREATING, finished = false), now)

            reload(recap).status shouldBe RecapStatus.READY
        }

        it("다 그린 포스터의 주소는 다시 보내도 바꾸지 않는다") {
            val recap = opened()

            sut.report(recap.id, report(posters = listOf(PosterReport("포장", PosterStatus.READY, "https://s3/other.jpg"))), now)

            reload(recap).posters.single().originalUrl shouldBe "https://s3/1.jpg"
        }

        it("실패한 까닭이 길어도 앞부분만 남기고 나머지 기록을 받는다") {
            val recap = newRecap()

            sut.report(recap.id, report(status = RecapStatus.FAILED).copy(failureReason = "가".repeat(2_000)), now)

            reload(recap).failureReason shouldBe "가".repeat(500)
        }

        it("없는 RECAP이면 404다") {
            shouldThrow<CustomException> { sut.report(0, report(), now) }.errorCode shouldBe ErrorCode.RECAP_NOT_FOUND
        }
    }

    describe("redraw") {
        it("다시 그린 그림이 오면 전 그림과 같이 두고, 고르기 전에는 전 그림이다") {
            val recap = opened()
            val posterId = reload(recap).posters.single().id
            sut.redraw(recap.workspace.id, posterId)

            sut.report(recap.id, redrawReport(1, PosterStatus.READY, "https://s3/2.jpg"), now)

            reload(recap).posters.single().run {
                redrawing shouldBe false
                originalUrl shouldBe "https://s3/1.jpg"
                redrawnUrl shouldBe "https://s3/2.jpg"
                selectedUrl shouldBe "https://s3/1.jpg"
            }
        }

        it("그리는 중에 또 누르거나, 합쳐 두 번을 넘으면 거절한다") {
            val recap = opened()
            val posterId = reload(recap).posters.single().id
            sut.redraw(recap.workspace.id, posterId)
            shouldThrow<CustomException> { sut.redraw(recap.workspace.id, posterId) }
                .errorCode shouldBe ErrorCode.RECAP_POSTER_REDRAWING

            sut.report(recap.id, redrawReport(1, PosterStatus.READY, "https://s3/2.jpg"), now)
            sut.redraw(recap.workspace.id, posterId)
            sut.report(recap.id, redrawReport(2, PosterStatus.READY, "https://s3/3.jpg"), now)

            shouldThrow<CustomException> { sut.redraw(recap.workspace.id, posterId) }
                .errorCode shouldBe ErrorCode.RECAP_REDRAW_LIMIT_EXCEEDED
            reload(recap).posters.single().redrawnUrl shouldBe "https://s3/3.jpg"
        }

        it("새 그림을 고른 뒤에 또 그리면 고른 그림이 전 그림이 된다") {
            val recap = opened()
            val posterId = reload(recap).posters.single().id
            sut.redraw(recap.workspace.id, posterId)
            sut.report(recap.id, redrawReport(1, PosterStatus.READY, "https://s3/2.jpg"), now)
            sut.selectPoster(recap.workspace.id, posterId, PosterChoice.REDRAWN)

            sut.redraw(recap.workspace.id, posterId)

            reload(recap).posters.single().run {
                selectedUrl shouldBe "https://s3/2.jpg"
                redrawnUrl shouldBe null
            }
        }

        it("앞서 다시 그린 결과가 늦게 또 와도 이번 결과로 받지 않는다") {
            val recap = opened()
            val posterId = reload(recap).posters.single().id
            sut.redraw(recap.workspace.id, posterId)
            sut.report(recap.id, redrawReport(1, PosterStatus.READY, "https://s3/2.jpg"), now)
            sut.redraw(recap.workspace.id, posterId)

            sut.report(recap.id, redrawReport(1, PosterStatus.READY, "https://s3/2.jpg"), now)

            reload(recap).posters.single().redrawing shouldBe true
        }

        it("끝내 못 그렸으면 횟수를 돌려준다") {
            val recap = opened()
            sut.redraw(recap.workspace.id, reload(recap).posters.single().id)

            sut.report(recap.id, redrawReport(1, PosterStatus.EXCLUDED, null), now)

            reload(recap).run {
                redrawsLeft shouldBe 2
                posters.single().redrawing shouldBe false
            }
        }

        it("다른 주점의 포스터거나 뺀 포스터면 404다") {
            val recap = opened()
            val posterId = reload(recap).posters.single().id
            shouldThrow<CustomException> { sut.redraw(recap.workspace.id + 1, posterId) }
                .errorCode shouldBe ErrorCode.RECAP_POSTER_NOT_FOUND

            val excluded = newRecap()
            sut.report(excluded.id, report(posters = listOf(PosterReport("부적", PosterStatus.EXCLUDED))), now)
            shouldThrow<CustomException> { sut.redraw(excluded.workspace.id, reload(excluded).posters.single().id) }
                .errorCode shouldBe ErrorCode.RECAP_POSTER_NOT_FOUND
        }
    }

    describe("selectPoster") {
        it("새 그림이 없으면 고를 수 없다") {
            val recap = opened()

            shouldThrow<CustomException> {
                sut.selectPoster(recap.workspace.id, reload(recap).posters.single().id, PosterChoice.REDRAWN)
            }.errorCode shouldBe ErrorCode.INVALID_INPUT
        }
    }

    describe("retry") {
        it("실패한 것을 다시 내주고, 프로그램이 이어받으면 표시를 지운다") {
            val recap = newRecap()
            sut.report(recap.id, report(status = RecapStatus.FAILED).copy(failureReason = "영상이 안 됨"), now)
            reload(recap).failureReason shouldBe "영상이 안 됨"
            sut.claim(emptyList(), now) shouldBe emptyList()

            sut.retry(recap.id, now)
            reload(recap)

            sut.claim(emptyList(), now).single().run {
                status shouldBe RecapStatus.CREATING
                retryRequested shouldBe true
            }
            sut.report(recap.id, report(), now)
            reload(recap).retryRequested shouldBe false
        }

        it("열려 있는 것도 뺀 포스터가 있으면 닫지 않고 다시 돌린다") {
            val recap = newRecap()
            sut.report(recap.id, report(posters = listOf(PosterReport("부적", PosterStatus.EXCLUDED))), now)
            reload(recap)

            sut.retry(recap.id, now)
            reload(recap).status shouldBe RecapStatus.READY
            sut.claim(emptyList(), now).size shouldBe 1

            sut.report(recap.id, report(posters = listOf(PosterReport("부적", PosterStatus.READY, "https://s3/9.jpg"))), now)
            reload(recap).posters.single().originalUrl shouldBe "https://s3/9.jpg"
        }

        it("열려 있는데 별명 카드만 없어도 다시 돌린다") {
            val recap = newRecap()
            sut.report(recap.id, report().copy(nicknameCardUrl = null), now)
            reload(recap)

            sut.retry(recap.id, now)
            reload(recap).status shouldBe RecapStatus.READY
            sut.claim(emptyList(), now).single().retryRequested shouldBe true
        }

        it("다시 돌리다가 프로그램이 꺼지면, 열려 있는 것도 10분 뒤에 다시 내준다") {
            val recap = newRecap()
            sut.report(recap.id, report(posters = listOf(PosterReport("부적", PosterStatus.EXCLUDED))), now)
            reload(recap)
            sut.retry(recap.id, now)
            reload(recap)
            sut.claim(emptyList(), now)
            sut.report(recap.id, report(posters = listOf(PosterReport("부적", PosterStatus.CREATING)), finished = false), now)
            reload(recap).retryRequested shouldBe false

            sut.claim(emptyList(), now.plusMinutes(9)) shouldBe emptyList()
            sut.claim(emptyList(), now.plusMinutes(11)).single().id shouldBe recap.id
        }

        it("만드는 중이거나 실패한 것이 없으면 거절한다") {
            val working = newRecap()
            sut.claim(emptyList(), now)
            reload(working)
            shouldThrow<CustomException> { sut.retry(working.id, now) }.errorCode shouldBe ErrorCode.RECAP_NOT_RETRYABLE

            shouldThrow<CustomException> { sut.retry(opened().id, now) }.errorCode shouldBe ErrorCode.RECAP_NOT_RETRYABLE
        }
    }
})
