package com.kioschool.kioschoolapi.domain.menuname.facade

import com.kioschool.kioschoolapi.domain.benchmark.service.BenchmarkGrouping
import com.kioschool.kioschoolapi.domain.menuname.dto.MenuGroupDto
import com.kioschool.kioschoolapi.domain.menuname.dto.SoldMenuNameDto
import com.kioschool.kioschoolapi.domain.menuname.service.MenuNameService
import com.kioschool.kioschoolapi.domain.menuname.service.SoldMenuNames
import com.kioschool.kioschoolapi.domain.order.repository.OrderProductRepository
import com.kioschool.kioschoolapi.global.common.util.BusinessDay
import org.slf4j.LoggerFactory
import org.springframework.data.domain.Page
import org.springframework.stereotype.Component
import java.time.LocalDateTime

@Component
class SuperAdminMenuNameFacade(
    private val menuNameService: MenuNameService,
    private val orderProductRepository: OrderProductRepository
) {
    private val log = LoggerFactory.getLogger(javaClass)

    /** 직전 두 시즌부터 지금까지 팔린 메뉴 이름. */
    fun getMenuNames(
        needsReview: Boolean,
        menuGroupId: Long?,
        keyword: String?,
        page: Int,
        size: Int,
        now: LocalDateTime = LocalDateTime.now()
    ): Page<SoldMenuNameDto> {
        val menuGroupCode = menuGroupId?.let { menuNameService.getGroup(it).code }
        val start = BusinessDay.startOf(BenchmarkGrouping.recentSeasons(BusinessDay.of(now)).start)

        return SoldMenuNames.find(
            orderProductRepository.findBenchmarkMenuSales(start, now),
            menuNameService.getFullDictionary(),
            needsReview,
            menuGroupCode,
            keyword,
            page,
            size
        )
    }

    fun moveNames(username: String, names: List<String>, menuGroupId: Long) {
        menuNameService.moveNames(names, menuGroupId)
        log.info("[AUDIT] action=MOVE_MENU_NAMES menuGroupId={} nameCount={} by={}", menuGroupId, names.size, username)
    }

    fun getGroups(): List<MenuGroupDto> = menuNameService.getGroups().map(MenuGroupDto::of)

    fun addGroup(username: String, label: String): MenuGroupDto {
        val group = menuNameService.addGroup(label)
        log.info("[AUDIT] action=ADD_MENU_GROUP menuGroupId={} label={} by={}", group.id, group.label, username)
        return MenuGroupDto.of(group)
    }

    fun renameGroup(username: String, menuGroupId: Long, label: String): MenuGroupDto {
        val group = menuNameService.renameGroup(menuGroupId, label)
        log.info("[AUDIT] action=RENAME_MENU_GROUP menuGroupId={} label={} by={}", group.id, group.label, username)
        return MenuGroupDto.of(group)
    }
}
