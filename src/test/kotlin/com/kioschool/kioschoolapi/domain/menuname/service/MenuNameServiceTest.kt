package com.kioschool.kioschoolapi.domain.menuname.service

import com.kioschool.kioschoolapi.domain.menuname.dto.MenuNameCandidate
import com.kioschool.kioschoolapi.domain.menuname.entity.MenuGroup
import com.kioschool.kioschoolapi.domain.menuname.entity.MenuName
import com.kioschool.kioschoolapi.domain.menuname.enums.MenuGroupCode
import com.kioschool.kioschoolapi.domain.menuname.enums.MenuKind
import com.kioschool.kioschoolapi.domain.menuname.enums.MenuNameDecidedBy
import com.kioschool.kioschoolapi.domain.menuname.repository.MenuGroupRepository
import com.kioschool.kioschoolapi.domain.menuname.repository.MenuNameRepository
import com.kioschool.kioschoolapi.factory.menuGroup
import com.kioschool.kioschoolapi.factory.seededMenuGroups
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.types.shouldBeSameInstanceAs
import io.mockk.*
import org.springframework.data.repository.findByIdOrNull

class MenuNameServiceTest : DescribeSpec({
    val repository = mockk<MenuNameRepository>()
    val groupRepository = mockk<MenuGroupRepository>()
    val classifier = mockk<MenuNameClassifier>()
    val sut = MenuNameService(repository, groupRepository, classifier)

    val saved = mutableListOf<MenuName>()

    beforeEach {
        saved.clear()
        every { classifier.isEnabled } returns true
        every { repository.findAll() } returns emptyList()
        every { groupRepository.findAllByOrderById() } returns seededMenuGroups
        every { repository.saveAll(any<List<MenuName>>()) } answers { firstArg<List<MenuName>>().also { saved += it } }
    }
    afterEach { clearAllMocks() }

    describe("getDictionary") {
        it("다듬은 이름으로 적어 둔 것을 찾는다") {
            every { repository.findAllByNormalizedNameIn(setOf("별밤", "두부김치")) } returns
                listOf(MenuName("별밤", MenuGroupCode.RAMYEON.name, MenuNameDecidedBy.AI))

            sut.getDictionary(listOf("별밤 🔥", "별밤", "두부 김치")).find("별밤") shouldBe menuGroup(MenuGroupCode.RAMYEON)
        }
    }

    describe("decideUnknownNames") {
        it("모르는 이름만 다듬어서 한 번씩 묻고 답을 적어 둔다") {
            every { classifier.classify(any(), any()) } returns mapOf("별밤" to null, "교수님의눈물" to menuGroup(MenuGroupCode.RAMYEON))

            sut.decideUnknownNames(
                listOf(
                    MenuNameCandidate("별밤", 5000),
                    MenuNameCandidate("별밤 ❤︎", 6000),
                    MenuNameCandidate("두부김치", 16000),
                    MenuNameCandidate("교수님의 눈물", 9000)
                )
            )

            verify { classifier.classify(listOf(MenuNameCandidate("별밤", 5000), MenuNameCandidate("교수님의눈물", 9000)), seededMenuGroups) }
            saved.map { Triple(it.normalizedName, it.menuGroupCode, it.decidedBy) } shouldBe listOf(
                Triple("별밤", null, MenuNameDecidedBy.AI),
                Triple("교수님의눈물", MenuGroupCode.RAMYEON.name, MenuNameDecidedBy.AI)
            )
        }

        it("이미 물어본 이름은 다시 묻지 않는다") {
            every { repository.findAll() } returns listOf(MenuName("별밤", null, MenuNameDecidedBy.AI))

            sut.decideUnknownNames(listOf(MenuNameCandidate("별밤", 5000)))

            verify(exactly = 0) { classifier.classify(any(), any()) }
        }

        it("100개씩 나눠 묻고, 하루에 1,000개까지만 묻는다") {
            every { classifier.classify(any(), any()) } returns emptyMap()

            sut.decideUnknownNames((1..1_050).map { MenuNameCandidate("별밤$it", 5000) })

            verify(exactly = 10) { classifier.classify(match { it.size == 100 }, any()) }
        }

        it("한 묶음을 못 물어봤어도 나머지는 계속 묻는다") {
            every { classifier.classify(any(), any()) } throws IllegalStateException("overloaded") andThen
                mapOf("별밤101" to menuGroup(MenuGroupCode.PUNCH))

            sut.decideUnknownNames((1..101).map { MenuNameCandidate("별밤$it", 5000) })

            saved.map { it.normalizedName } shouldBe listOf("별밤101")
        }

        it("AI를 쓰지 않으면 아무것도 하지 않는다") {
            every { classifier.isEnabled } returns false

            sut.decideUnknownNames(listOf(MenuNameCandidate("별밤", 5000)))

            verify { repository wasNot Called }
        }
    }

    describe("addGroup") {
        beforeEach { every { groupRepository.save(any<MenuGroup>()) } answers { firstArg() } }

        it("다른 주점과 가격을 비교하는 음식 묶음을 만든다") {
            every { groupRepository.existsByLabel("오믈렛") } returns false

            val group = sut.addGroup(" 오믈렛 ")

            group.label shouldBe "오믈렛"
            group.kind shouldBe MenuKind.FOOD
            group.comparable shouldBe true
        }

        it("이름이 바뀌어도 가리키는 값은 그대로여야 해서 이름과 다른 code를 붙인다") {
            every { groupRepository.existsByLabel(any()) } returns false

            sut.addGroup("오믈렛").code shouldNotBe sut.addGroup("오믈렛").code
        }

        it("이미 있는 이름이면 만들지 않는다") {
            every { groupRepository.existsByLabel("라면") } returns true

            shouldThrow<CustomException> { sut.addGroup("라면") }.errorCode shouldBe ErrorCode.MENU_GROUP_ALREADY_EXISTS
        }

        it("AI가 모른다고 답할 때 쓰는 말은 묶음 이름으로 쓸 수 없다") {
            shouldThrow<CustomException> { sut.addGroup("모름") }.errorCode shouldBe ErrorCode.INVALID_INPUT
        }
    }

    describe("renameGroup") {
        fun given(group: MenuGroup) = group.also { every { groupRepository.findByIdOrNull(7) } returns it }

        it("음식 묶음의 이름을 바꾼다") {
            val group = given(MenuGroup("RAMYEON", "라면", MenuKind.FOOD, comparable = true))
            every { groupRepository.existsByLabelAndIdNot("라면·라볶이", 7) } returns false

            sut.renameGroup(7, " 라면·라볶이").label shouldBe "라면·라볶이"

            group.code shouldBe "RAMYEON"
        }

        it("다른 묶음이 쓰는 이름으로는 바꾸지 않는다") {
            val group = given(MenuGroup("RAMYEON", "라면", MenuKind.FOOD, comparable = true))
            every { groupRepository.existsByLabelAndIdNot("짬뽕", 7) } returns true

            shouldThrow<CustomException> { sut.renameGroup(7, "짬뽕") }.errorCode shouldBe ErrorCode.MENU_GROUP_ALREADY_EXISTS
            group.label shouldBe "라면"
        }

        it("AI에 뜻을 풀어 알려 주는 묶음은 이름을 바꿀 수 없다") {
            given(MenuGroup("OTHER_FOOD", "그 밖의 음식", MenuKind.FOOD, comparable = false))

            shouldThrow<CustomException> { sut.renameGroup(7, "기타") }.errorCode shouldBe ErrorCode.INVALID_INPUT
        }

        it("없는 묶음이면 찾을 수 없다고 한다") {
            every { groupRepository.findByIdOrNull(7) } returns null

            shouldThrow<CustomException> { sut.renameGroup(7, "라면") }.errorCode shouldBe ErrorCode.MENU_GROUP_NOT_FOUND
        }
    }

    describe("moveNames") {
        beforeEach { every { groupRepository.findByIdOrNull(7) } returns menuGroup(MenuGroupCode.TTEOKBOKKI) }

        it("AI가 고른 이름은 고치고 처음 보는 이름은 새로 적는다. 같은 이름은 한 번만 적는다") {
            val byAi = MenuName("교수님의눈물", MenuGroupCode.RAMYEON.name, MenuNameDecidedBy.AI)
            every { repository.findAllByNormalizedNameIn(setOf("교수님의눈물", "별밤")) } returns listOf(byAi)

            sut.moveNames(listOf("교수님의 눈물 😭", "별밤", "별 밤"), 7)

            saved.map { Triple(it.normalizedName, it.menuGroupCode, it.decidedBy) } shouldBe listOf(
                Triple("교수님의눈물", "TTEOKBOKKI", MenuNameDecidedBy.MANUAL),
                Triple("별밤", "TTEOKBOKKI", MenuNameDecidedBy.MANUAL)
            )
            saved.first() shouldBeSameInstanceAs byAi
        }

        it("글자가 없는 이름이 섞여 있으면 아무것도 옮기지 않는다") {
            shouldThrow<CustomException> { sut.moveNames(listOf("별밤", "🔥"), 7) }.errorCode shouldBe
                ErrorCode.INVALID_INPUT

            saved shouldBe emptyList()
        }
    }
})
