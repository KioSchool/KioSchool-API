package com.kioschool.kioschoolapi.domain.menuname.service

import com.kioschool.kioschoolapi.domain.menuname.dto.MenuNameCandidate
import com.kioschool.kioschoolapi.domain.menuname.entity.MenuGroup
import com.kioschool.kioschoolapi.domain.menuname.entity.MenuName
import com.kioschool.kioschoolapi.domain.menuname.enums.MenuKind
import com.kioschool.kioschoolapi.domain.menuname.enums.MenuNameDecidedBy
import com.kioschool.kioschoolapi.domain.menuname.repository.MenuGroupRepository
import com.kioschool.kioschoolapi.domain.menuname.repository.MenuNameRepository
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import org.slf4j.LoggerFactory
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.*

@Service
class MenuNameService(
    private val menuNameRepository: MenuNameRepository,
    private val menuGroupRepository: MenuGroupRepository,
    private val menuNameClassifier: MenuNameClassifier
) {
    private val log = LoggerFactory.getLogger(javaClass)

    /** 그 이름들의 묶음을 찾을 수 있는 사전. */
    fun getDictionary(names: Collection<String>): MenuNameDictionary =
        MenuNameDictionary(
            menuNameRepository.findAllByNormalizedNameIn(names.map(MenuNameNormalizer::normalize).toSet()),
            getGroups()
        )

    /** 적어 둔 이름을 모두 아는 사전. 요청마다 쓰기에는 크다. */
    fun getFullDictionary(): MenuNameDictionary = MenuNameDictionary(menuNameRepository.findAll(), getGroups())

    /** 모르는 이름을 AI에 물어 적어 둔다. 앞에 있는 이름부터 묻고, 하루 몫을 넘은 이름은 다음 날 묻는다. */
    fun decideUnknownNames(candidates: List<MenuNameCandidate>) {
        if (!menuNameClassifier.isEnabled) return

        val menuGroups = getGroups()
        val dictionary = MenuNameDictionary(menuNameRepository.findAll(), menuGroups)
        candidates.filter { dictionary.isUndecided(it.name) }
            .map { it.copy(name = MenuNameNormalizer.normalize(it.name)) }
            .distinctBy { it.name }
            .take(MAX_NAMES_PER_RUN)
            .chunked(NAMES_PER_REQUEST)
            .forEach { decide(it, menuGroups) }
    }

    fun getGroups(): List<MenuGroup> = menuGroupRepository.findAllByOrderById()

    fun getGroup(groupId: Long): MenuGroup =
        menuGroupRepository.findByIdOrNull(groupId) ?: throw CustomException(ErrorCode.MENU_GROUP_NOT_FOUND)

    /** 다른 주점과 가격을 비교하는 음식 묶음을 만든다. */
    @Transactional
    fun addGroup(label: String): MenuGroup {
        val trimmed = usableLabel(label)
        if (menuGroupRepository.existsByLabel(trimmed)) throw CustomException(ErrorCode.MENU_GROUP_ALREADY_EXISTS)

        return menuGroupRepository.save(
            MenuGroup(UUID.randomUUID().toString(), trimmed, MenuKind.FOOD, comparable = true)
        )
    }

    @Transactional
    fun renameGroup(groupId: Long, label: String): MenuGroup {
        val group = getGroup(groupId)
        if (!group.comparable) {
            // AI에 보내는 설명에 이름이 그대로 적혀 있다
            throw CustomException(ErrorCode.INVALID_INPUT, "가격을 비교하지 않는 묶음의 이름은 바꿀 수 없습니다.")
        }
        val trimmed = usableLabel(label)
        if (menuGroupRepository.existsByLabelAndIdNot(trimmed, groupId)) {
            throw CustomException(ErrorCode.MENU_GROUP_ALREADY_EXISTS)
        }

        return group.apply { this.label = trimmed }
    }

    private fun usableLabel(label: String): String = label.trim().also {
        if (it == MenuNameClassifier.UNKNOWN) throw CustomException(ErrorCode.INVALID_INPUT, "쓸 수 없는 묶음 이름입니다.")
    }

    /** 이름들을 그 묶음으로 옮긴다. 그 뒤로는 규칙과 AI가 다르게 골라도 옮긴 묶음을 쓴다. */
    @Transactional
    fun moveNames(names: List<String>, groupId: Long) {
        val group = getGroup(groupId)
        val normalizedNames = names.map(MenuNameNormalizer::normalize).toSet()
        if ("" in normalizedNames) throw CustomException(ErrorCode.INVALID_INPUT, "글자가 없는 메뉴 이름은 옮길 수 없습니다.")

        val saved = menuNameRepository.findAllByNormalizedNameIn(normalizedNames).associateBy { it.normalizedName }
        menuNameRepository.saveAll(
            normalizedNames.map { name ->
                saved[name]?.apply { moveTo(group) } ?: MenuName(name, group.code, MenuNameDecidedBy.MANUAL)
            }
        )
    }

    private fun decide(candidates: List<MenuNameCandidate>, menuGroups: List<MenuGroup>) {
        val groups = try {
            menuNameClassifier.classify(candidates, menuGroups)
        } catch (e: Exception) {
            log.warn("메뉴 이름 ${candidates.size}개를 묶지 못해 다음 실행에서 다시 묻습니다: ${e.message}")
            return
        }
        menuNameRepository.saveAll(groups.map { (name, group) -> MenuName(name, group?.code, MenuNameDecidedBy.AI) })
    }

    companion object {
        private const val NAMES_PER_REQUEST = 100
        private const val MAX_NAMES_PER_RUN = 1_000
    }
}
