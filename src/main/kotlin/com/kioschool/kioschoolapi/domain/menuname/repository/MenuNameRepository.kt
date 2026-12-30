package com.kioschool.kioschoolapi.domain.menuname.repository

import com.kioschool.kioschoolapi.domain.menuname.entity.MenuName
import org.springframework.data.jpa.repository.JpaRepository

interface MenuNameRepository : JpaRepository<MenuName, Long> {
    fun findAllByNormalizedNameIn(normalizedNames: Collection<String>): List<MenuName>
}
