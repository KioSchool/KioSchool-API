package com.kioschool.kioschoolapi.domain.recap.entity

import com.kioschool.kioschoolapi.domain.recap.enums.PosterChoice
import com.kioschool.kioschoolapi.domain.recap.enums.PosterStatus
import com.kioschool.kioschoolapi.global.common.entity.BaseEntity
import jakarta.persistence.*

@Entity
@Table(name = "festival_recap_poster")
class FestivalRecapPoster(
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recap_id")
    val recap: FestivalRecap,

    /** 그림체. 프로그램이 정한 이름을 그대로 쓴다. */
    @Column(length = 30)
    val kind: String
) : BaseEntity() {
    @Enumerated(EnumType.STRING)
    var status: PosterStatus = PosterStatus.CREATING

    @Column(length = 512)
    var originalUrl: String? = null

    @Column(length = 512)
    var redrawnUrl: String? = null

    @Enumerated(EnumType.STRING)
    var selected: PosterChoice = PosterChoice.ORIGINAL

    var redrawing: Boolean = false

    /** 몇 번째 다시 그리기인지. 앞서 그린 결과가 늦게 와도 이번 결과로 받지 않으려고 센다. */
    var redrawNumber: Int = 0

    val selectedUrl: String? get() = if (selected == PosterChoice.REDRAWN) redrawnUrl else originalUrl

    /** 지금 고른 그림이 전 그림이 된다. */
    fun startRedraw() {
        originalUrl = selectedUrl
        selected = PosterChoice.ORIGINAL
        redrawnUrl = null
        redrawing = true
        redrawNumber++
    }
}
