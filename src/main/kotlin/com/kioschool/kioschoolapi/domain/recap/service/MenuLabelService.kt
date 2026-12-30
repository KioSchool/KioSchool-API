package com.kioschool.kioschoolapi.domain.recap.service

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.node.ObjectNode
import com.kioschool.kioschoolapi.domain.recap.dto.MenuLabelDto
import com.kioschool.kioschoolapi.domain.recap.dto.RecapMenuKey
import com.kioschool.kioschoolapi.domain.recap.entity.MenuLabel
import com.kioschool.kioschoolapi.domain.recap.repository.MenuLabelRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class MenuLabelService(
    private val menuLabelRepository: MenuLabelRepository,
    private val objectMapper: ObjectMapper
) {
    fun find(menus: List<RecapMenuKey>): List<MenuLabelDto> =
        findSaved(menus.toSet()).values.map { MenuLabelDto(it.name, it.description, objectMapper.readTree(it.label)) }

    /** 영상에 쓸 답과 포스터에 쓸 답을 따로 물으므로, 나중에 온 답을 앞의 답에 더한다. */
    @Transactional
    fun save(labels: List<MenuLabelDto>) {
        val saved = findSaved(labels.map { RecapMenuKey(it.name, it.description) }.toSet())
        labels.forEach {
            val existing = saved[RecapMenuKey(it.name, it.description)]
            if (existing == null) menuLabelRepository.save(MenuLabel(it.name, it.description, it.label.toString()))
            else existing.label = (objectMapper.readTree(existing.label) as ObjectNode)
                .setAll<ObjectNode>(it.label as ObjectNode).toString()
        }
    }

    private fun findSaved(menus: Set<RecapMenuKey>): Map<RecapMenuKey, MenuLabel> {
        if (menus.isEmpty()) return emptyMap()
        return menuLabelRepository.findAllByNameIn(menus.map { it.name }.toSet())
            .associateBy { RecapMenuKey(it.name, it.description) }
            .filterKeys { it in menus }
    }
}
