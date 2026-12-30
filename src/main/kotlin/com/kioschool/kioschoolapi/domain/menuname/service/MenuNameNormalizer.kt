package com.kioschool.kioschoolapi.domain.menuname.service

import java.text.Normalizer

/** 같은 이름을 한 가지로 적는다. "콩나물라면(2개남음) ❤︎"와 "콩나물 라면"은 모두 "콩나물라면"이다. */
object MenuNameNormalizer {
    private val BRACKETED = Regex("""\([^)]*\)|\[[^\]]*]|\{[^}]*}|<[^>]*>|【[^】]*】""")
    private val LETTER = Regex("[a-z가-힣]")
    private val LEADING_NUMBER = Regex("""^\s*\d+\s*[.)]\s*""")
    // 더하기와 &는 세트를 알아보는 데 쓴다
    private val DECORATION = Regex("[^0-9a-z가-힣+&]")
    private val TAKEOUT = Regex("^포장(?!마차)")

    fun normalize(name: String): String {
        val lowered = Normalizer.normalize(name, Normalizer.Form.NFKC).lowercase()
        val withoutBrackets = clean(lowered.replace(BRACKETED, ""))
        val cleaned = if (LETTER.containsMatchIn(withoutBrackets)) withoutBrackets else clean(lowered)
        if (!LETTER.containsMatchIn(cleaned)) return ""

        return cleaned.replace(TAKEOUT, "").ifEmpty { cleaned }
    }

    private fun clean(name: String): String = name.replace(LEADING_NUMBER, "").replace(DECORATION, "")
}
