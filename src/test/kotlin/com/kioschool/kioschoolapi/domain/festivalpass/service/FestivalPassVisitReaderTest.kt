package com.kioschool.kioschoolapi.domain.festivalpass.service

import com.kioschool.kioschoolapi.domain.festivalpass.dto.FestivalPassVisit
import com.kioschool.kioschoolapi.domain.festivalpass.dto.FestivalPassVisits
import com.kioschool.kioschoolapi.global.cache.constant.CacheNames
import com.kioschool.kioschoolapi.global.configuration.CacheConfiguration
import com.kioschool.kioschoolapi.global.googleanalytics.dto.EventRow
import com.kioschool.kioschoolapi.global.googleanalytics.service.GoogleAnalyticsClient
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import io.mockk.*
import org.springframework.cache.annotation.Cacheable
import java.time.LocalDate

class FestivalPassVisitReaderTest : DescribeSpec({
    val client = mockk<GoogleAnalyticsClient>()
    val sut = FestivalPassVisitReader(client)
    val today = LocalDate.of(2027, 5, 20)

    afterEach { clearAllMocks() }

    it("시즌 첫날부터 오늘까지 본 기록을 읽는다. 주점 번호가 없는 줄은 버리고, 화면을 모르면 비운다") {
        every {
            client.readEvents(
                LocalDate.of(2027, 1, 1), today,
                listOf("festival_pass_view", "festival_pass_checkout_open"), listOf("workspace_id", "location")
            )
        } returns listOf(
            EventRow("festival_pass_view", listOf("207", "products_bar")),
            EventRow("festival_pass_checkout_open", listOf("207", "(not set)")),
            EventRow("festival_pass_view", listOf("(not set)", "mail"))
        )

        sut.read(fixtureSeason, today) shouldBe FestivalPassVisits(
            listOf(FestivalPassVisit(207, "products_bar", false), FestivalPassVisit(207, null, true))
        )
    }

    it("지난 시즌은 그 시즌 마지막 날까지만 읽는다") {
        every { client.readEvents(any(), any(), any(), any()) } returns emptyList()

        sut.read(fixtureSeason, LocalDate.of(2027, 9, 1))

        verify { client.readEvents(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 6, 30), any(), any()) }
    }

    it("아직 시작하지 않은 시즌은 묻지 않는다") {
        sut.read(fixtureSeason, LocalDate.of(2026, 12, 30)) shouldBe FestivalPassVisits(emptyList())

        verify { client wasNot Called }
    }

    it("시즌마다 1시간 저장하고, 저장한 값을 그대로 다시 읽을 수 있다") {
        val cacheable = FestivalPassVisitReader::class.java.methods.single { it.name == "read" }
            .getAnnotation(Cacheable::class.java)
        cacheable.cacheNames.toList() shouldBe listOf("${CacheNames.FESTIVAL_PASS_FUNNEL}#1h")
        CacheNames.ALL shouldContain CacheNames.FESTIVAL_PASS_FUNNEL

        val visits = FestivalPassVisits(listOf(FestivalPassVisit(207, null, true)))
        val serializer = CacheConfiguration.cacheValueSerializer()
        serializer.deserialize(serializer.serialize(visits)) shouldBe visits
    }
})
