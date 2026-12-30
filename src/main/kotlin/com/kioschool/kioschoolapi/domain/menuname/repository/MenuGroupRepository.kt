package com.kioschool.kioschoolapi.domain.menuname.repository

import com.kioschool.kioschoolapi.domain.menuname.entity.MenuGroup
import org.springframework.data.jpa.repository.JpaRepository

interface MenuGroupRepository : JpaRepository<MenuGroup, Long> {
    fun findAllByOrderById(): List<MenuGroup>
    fun existsByLabel(label: String): Boolean
    fun existsByLabelAndIdNot(label: String, id: Long): Boolean
}
