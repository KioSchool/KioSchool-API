package com.kioschool.kioschoolapi.domain.festival.service

import com.kioschool.kioschoolapi.domain.festival.entity.WorkspaceOperatingDay
import com.kioschool.kioschoolapi.domain.festival.repository.WorkspaceOperatingDayRepository
import com.kioschool.kioschoolapi.factory.SampleEntity
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.mockk.*
import java.time.LocalDate

class WorkspaceOperatingDayServiceTest : DescribeSpec({
    val repository = mockk<WorkspaceOperatingDayRepository>()
    val sut = WorkspaceOperatingDayService(repository)
    val workspace = SampleEntity.workspaceWithId(1L)
    val today = LocalDate.of(2027, 5, 21)

    val deleted = mutableListOf<LocalDate>()
    val inserted = mutableListOf<LocalDate>()

    fun day(month: Int, dayOfMonth: Int) = LocalDate.of(2027, month, dayOfMonth)

    fun days(from: LocalDate, to: LocalDate) =
        generateSequence(from) { it.plusDays(1) }.takeWhile { it <= to }.toList()

    fun saved(vararg dates: LocalDate) {
        every { repository.findAllByWorkspaceIdOrderByOperatingDate(1L) } returns
            dates.map { WorkspaceOperatingDay(workspace, it) }
    }

    fun replace(vararg dates: LocalDate) = sut.replaceNotStarted(workspace, dates.toList(), today)

    fun shouldFail(errorCode: ErrorCode, vararg dates: LocalDate) {
        shouldThrow<CustomException> { replace(*dates) }.errorCode shouldBe errorCode
        deleted shouldBe emptyList()
        inserted shouldBe emptyList()
    }

    beforeTest {
        deleted.clear()
        inserted.clear()
        every { repository.deleteAllInBatch(any<Iterable<WorkspaceOperatingDay>>()) } answers {
            deleted.addAll(firstArg<Iterable<WorkspaceOperatingDay>>().map { it.operatingDate })
        }
        every { repository.saveAll(any<Iterable<WorkspaceOperatingDay>>()) } answers {
            val entities = firstArg<Iterable<WorkspaceOperatingDay>>().toList()
            inserted.addAll(entities.map { it.operatingDate })
            entities
        }
    }

    afterTest { clearAllMocks() }

    describe("replaceNotStarted") {
        it("떨어진 두 축제를 저장한다") {
            saved()

            replace(day(5, 25), day(5, 26), day(6, 1))

            inserted shouldBe listOf(day(5, 25), day(5, 26), day(6, 1))
            deleted shouldBe emptyList()
        }

        it("바뀐 날만 지우고 넣는다") {
            saved(day(5, 25), day(5, 26))

            replace(day(5, 26), day(5, 27))

            deleted shouldBe listOf(day(5, 25))
            inserted shouldBe listOf(day(5, 27))
        }

        it("같은 날짜를 다시 저장해도 된다") {
            saved(day(5, 25), day(5, 26))

            replace(day(5, 25), day(5, 26))

            verify(exactly = 0) { repository.deleteAllInBatch(any<Iterable<WorkspaceOperatingDay>>()) }
            verify(exactly = 0) { repository.saveAll(any<Iterable<WorkspaceOperatingDay>>()) }
        }

        it("겹친 날짜는 하나로 본다") {
            saved()

            replace(day(5, 25), day(5, 25))

            inserted shouldBe listOf(day(5, 25))
        }

        it("시작한 축제는 안 보내도 남는다") {
            saved(day(5, 20), day(5, 21), day(5, 22), day(6, 1))

            replace(day(6, 2))

            deleted shouldBe listOf(day(6, 1))
            inserted shouldBe listOf(day(6, 2))
        }

        it("빈 목록은 시작 안 한 날만 지운다") {
            saved(day(5, 20), day(5, 21), day(5, 22), day(6, 1))

            replace()

            deleted shouldBe listOf(day(6, 1))
            inserted shouldBe emptyList()
        }

        it("이미 저장된 시작한 날은 보내도 그대로 둔다") {
            saved(day(5, 20), day(5, 21), day(5, 22))

            replace(day(5, 22))

            verify(exactly = 0) { repository.deleteAllInBatch(any<Iterable<WorkspaceOperatingDay>>()) }
            verify(exactly = 0) { repository.saveAll(any<Iterable<WorkspaceOperatingDay>>()) }
        }

        it("시작한 축제와 새 축제를 같이 보내면 새 날만 저장한다") {
            saved(day(5, 20), day(5, 21), day(5, 22))

            replace(day(5, 20), day(5, 21), day(5, 22), day(6, 1))

            inserted shouldBe listOf(day(6, 1))
            deleted shouldBe emptyList()
        }

        it("오늘 시작한 축제도 못 바꾼다") {
            saved(day(5, 21), day(5, 22))

            replace()

            deleted shouldBe emptyList()
            shouldFail(ErrorCode.FESTIVAL_ALREADY_STARTED, day(5, 23))
        }

        it("시작한 축제에 맞닿으면 막는다") {
            saved(day(5, 20), day(5, 21), day(5, 22))

            shouldFail(ErrorCode.FESTIVAL_ALREADY_STARTED, day(5, 23))
            shouldFail(ErrorCode.FESTIVAL_ALREADY_STARTED, day(5, 19))
        }

        it("하루 떨어지면 된다") {
            saved(day(5, 20), day(5, 21), day(5, 22))

            replace(day(5, 24))

            inserted shouldBe listOf(day(5, 24))
            deleted shouldBe emptyList()
        }

        it("오늘부터 시작할 수 있다") {
            saved()

            replace(day(5, 21), day(5, 22))

            inserted shouldBe listOf(day(5, 21), day(5, 22))
        }

        it("지난 날은 막는다") {
            saved()

            shouldFail(ErrorCode.INVALID_OPERATING_DAYS, day(5, 20))
        }

        it("184일까지 된다") {
            saved()

            shouldFail(ErrorCode.INVALID_OPERATING_DAYS, day(11, 22))
            replace(day(11, 21))

            inserted shouldBe listOf(day(11, 21))
        }

        it("이어진 7일까지 된다") {
            saved()

            shouldFail(ErrorCode.INVALID_OPERATING_DAYS, *days(day(5, 25), day(6, 1)).toTypedArray())
            replace(*days(day(5, 25), day(5, 31)).toTypedArray())

            inserted shouldBe days(day(5, 25), day(5, 31))
        }
    }

    describe("toConsecutiveRuns") {
        it("겹친 날은 하나로 보고 이어진 날끼리 오름차순으로 묶는다") {
            listOf(day(6, 1), day(5, 31), day(5, 25), day(5, 31)).toConsecutiveRuns() shouldBe
                listOf(listOf(day(5, 25)), listOf(day(5, 31), day(6, 1)))
        }
    }
})
