package com.kioschool.kioschoolapi.domain.recap.repository

import com.kioschool.kioschoolapi.domain.recap.entity.MenuLabel
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
interface MenuLabelRepository : JpaRepository<MenuLabel, Long> {
    fun findAllByNameIn(names: Collection<String>): List<MenuLabel>
}
