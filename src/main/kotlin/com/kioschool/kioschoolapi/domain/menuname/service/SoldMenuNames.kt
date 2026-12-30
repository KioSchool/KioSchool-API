package com.kioschool.kioschoolapi.domain.menuname.service

import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkMenuSale
import com.kioschool.kioschoolapi.domain.menuname.dto.MenuGroupDto
import com.kioschool.kioschoolapi.domain.menuname.dto.SoldMenuNameDto
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest

/** 팔린 메뉴 이름과 그 묶음을 판 주점이 많은 순으로 고른다. */
object SoldMenuNames {
    fun find(
        sales: List<BenchmarkMenuSale>,
        dictionary: MenuNameDictionary,
        needsReview: Boolean,
        menuGroupCode: String?,
        keyword: String?,
        page: Int,
        size: Int
    ): Page<SoldMenuNameDto> {
        val normalizedKeyword = keyword?.takeIf { it.isNotBlank() }?.let(MenuNameNormalizer::normalize)
        val matched = sales
            .filter { !it.isSet && it.price > 0 }
            .groupBy { MenuNameNormalizer.normalize(it.name) }
            .filterKeys { it.isNotEmpty() }
            .filterKeys { !needsReview || dictionary.needsReview(it) }
            .filterKeys { menuGroupCode == null || dictionary.find(it)?.code == menuGroupCode }
            // 글자가 없는 검색어는 다듬으면 비어서 모든 이름에 들어맞는다
            .filterKeys { normalizedKeyword == null || (normalizedKeyword.isNotEmpty() && normalizedKeyword in it) }
            .map { (normalizedName, sameName) -> toDto(normalizedName, sameName, dictionary) }
            .sortedWith(
                compareByDescending<SoldMenuNameDto> { it.workspaceCount }.thenByDescending { it.quantity }.thenBy { it.name }
            )

        val pageable = PageRequest.of(page, size)
        val content = matched.drop(minOf(pageable.offset, matched.size.toLong()).toInt()).take(size)
        return PageImpl(content, pageable, matched.size.toLong())
    }

    private fun toDto(
        normalizedName: String,
        sales: List<BenchmarkMenuSale>,
        dictionary: MenuNameDictionary
    ): SoldMenuNameDto {
        val (name, price) = sales.groupBy { it.name to it.price }
            .maxBy { (_, same) -> same.sumOf { it.quantity } }
            .key

        return SoldMenuNameDto(
            name = name,
            price = price,
            workspaceCount = sales.distinctBy { it.workspaceId }.size,
            quantity = sales.sumOf { it.quantity },
            menuGroup = dictionary.find(normalizedName)?.let(MenuGroupDto::of),
            decidedByAdmin = dictionary.isMovedByAdmin(normalizedName)
        )
    }
}
