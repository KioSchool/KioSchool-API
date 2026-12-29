package com.kioschool.kioschoolapi.domain.menuname.service

import com.kioschool.kioschoolapi.domain.menuname.dto.MenuNameCandidate
import com.kioschool.kioschoolapi.domain.menuname.entity.MenuName
import com.kioschool.kioschoolapi.domain.menuname.enums.MenuGroup
import com.kioschool.kioschoolapi.domain.menuname.enums.MenuNameDecidedBy
import com.kioschool.kioschoolapi.domain.menuname.repository.MenuNameRepository
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.mockk.*

class MenuNameServiceTest : DescribeSpec({
    val repository = mockk<MenuNameRepository>()
    val classifier = mockk<MenuNameClassifier>()
    val sut = MenuNameService(repository, classifier)

    val saved = mutableListOf<MenuName>()

    beforeEach {
        saved.clear()
        every { classifier.isEnabled } returns true
        every { repository.findAll() } returns emptyList()
        every { repository.saveAll(any<List<MenuName>>()) } answers { firstArg<List<MenuName>>().also { saved += it } }
    }
    afterEach { clearAllMocks() }

    describe("getDictionary") {
        it("다듬은 이름으로 적어 둔 것을 찾는다") {
            every { repository.findAllByNormalizedNameIn(setOf("별밤", "두부김치")) } returns
                listOf(MenuName("별밤", MenuGroup.RAMYEON, MenuNameDecidedBy.AI))

            sut.getDictionary(listOf("별밤 🔥", "별밤", "두부 김치")).find("별밤") shouldBe MenuGroup.RAMYEON
        }
    }

    describe("decideUnknownNames") {
        it("모르는 이름만 다듬어서 한 번씩 묻고 답을 적어 둔다") {
            every { classifier.classify(any()) } returns mapOf("별밤" to null, "교수님의눈물" to MenuGroup.RAMYEON)

            sut.decideUnknownNames(
                listOf(
                    MenuNameCandidate("별밤", 5000),
                    MenuNameCandidate("별밤 ❤︎", 6000),
                    MenuNameCandidate("두부김치", 16000),
                    MenuNameCandidate("교수님의 눈물", 9000)
                )
            )

            verify { classifier.classify(listOf(MenuNameCandidate("별밤", 5000), MenuNameCandidate("교수님의눈물", 9000))) }
            saved.map { Triple(it.normalizedName, it.menuGroup, it.decidedBy) } shouldBe listOf(
                Triple("별밤", null, MenuNameDecidedBy.AI),
                Triple("교수님의눈물", MenuGroup.RAMYEON, MenuNameDecidedBy.AI)
            )
        }

        it("이미 물어본 이름은 다시 묻지 않는다") {
            every { repository.findAll() } returns listOf(MenuName("별밤", null, MenuNameDecidedBy.AI))

            sut.decideUnknownNames(listOf(MenuNameCandidate("별밤", 5000)))

            verify(exactly = 0) { classifier.classify(any()) }
        }

        it("100개씩 나눠 묻고, 하루에 1,000개까지만 묻는다") {
            every { classifier.classify(any()) } returns emptyMap()

            sut.decideUnknownNames((1..1_050).map { MenuNameCandidate("별밤$it", 5000) })

            verify(exactly = 10) { classifier.classify(match { it.size == 100 }) }
        }

        it("한 묶음을 못 물어봤어도 나머지는 계속 묻는다") {
            every { classifier.classify(any()) } throws IllegalStateException("overloaded") andThen
                mapOf("별밤101" to MenuGroup.PUNCH)

            sut.decideUnknownNames((1..101).map { MenuNameCandidate("별밤$it", 5000) })

            saved.map { it.normalizedName } shouldBe listOf("별밤101")
        }

        it("AI를 쓰지 않으면 아무것도 하지 않는다") {
            every { classifier.isEnabled } returns false

            sut.decideUnknownNames(listOf(MenuNameCandidate("별밤", 5000)))

            verify { repository wasNot Called }
        }
    }
})
