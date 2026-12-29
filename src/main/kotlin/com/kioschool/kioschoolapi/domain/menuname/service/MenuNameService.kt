package com.kioschool.kioschoolapi.domain.menuname.service

import com.kioschool.kioschoolapi.domain.menuname.dto.MenuNameCandidate
import com.kioschool.kioschoolapi.domain.menuname.entity.MenuName
import com.kioschool.kioschoolapi.domain.menuname.enums.MenuNameDecidedBy
import com.kioschool.kioschoolapi.domain.menuname.repository.MenuNameRepository
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service

@Service
class MenuNameService(
    private val menuNameRepository: MenuNameRepository,
    private val menuNameClassifier: MenuNameClassifier
) {
    private val log = LoggerFactory.getLogger(javaClass)

    /** 그 이름들의 묶음을 찾을 수 있는 사전. */
    fun getDictionary(names: Collection<String>): MenuNameDictionary =
        MenuNameDictionary(
            menuNameRepository.findAllByNormalizedNameIn(names.map(MenuNameNormalizer::normalize).toSet())
        )

    /** 적어 둔 이름을 모두 아는 사전. 요청마다 쓰기에는 크다. */
    fun getFullDictionary(): MenuNameDictionary = MenuNameDictionary(menuNameRepository.findAll())

    /** 모르는 이름을 AI에 물어 적어 둔다. 앞에 있는 이름부터 묻고, 하루 몫을 넘은 이름은 다음 날 묻는다. */
    fun decideUnknownNames(candidates: List<MenuNameCandidate>) {
        if (!menuNameClassifier.isEnabled) return

        val dictionary = getFullDictionary()
        candidates.filter { dictionary.isUndecided(it.name) }
            .map { it.copy(name = MenuNameNormalizer.normalize(it.name)) }
            .distinctBy { it.name }
            .take(MAX_NAMES_PER_RUN)
            .chunked(NAMES_PER_REQUEST)
            .forEach(::decide)
    }

    private fun decide(candidates: List<MenuNameCandidate>) {
        val groups = try {
            menuNameClassifier.classify(candidates)
        } catch (e: Exception) {
            log.warn("메뉴 이름 ${candidates.size}개를 묶지 못해 다음 실행에서 다시 묻습니다: ${e.message}")
            return
        }
        menuNameRepository.saveAll(groups.map { (name, group) -> MenuName(name, group, MenuNameDecidedBy.AI) })
    }

    companion object {
        private const val NAMES_PER_REQUEST = 100
        private const val MAX_NAMES_PER_RUN = 1_000
    }
}
