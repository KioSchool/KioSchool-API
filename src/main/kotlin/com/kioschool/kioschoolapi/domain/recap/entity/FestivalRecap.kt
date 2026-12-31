package com.kioschool.kioschoolapi.domain.recap.entity

import com.kioschool.kioschoolapi.domain.recap.dto.RecapFacts
import com.kioschool.kioschoolapi.domain.recap.dto.RecapVideo
import com.kioschool.kioschoolapi.domain.recap.enums.RecapStatus
import com.kioschool.kioschoolapi.domain.workspace.entity.Workspace
import com.kioschool.kioschoolapi.global.common.entity.BaseEntity
import jakarta.persistence.*
import java.time.LocalDate
import java.time.LocalDateTime

/** 축제 하나의 영상과 포스터. 만드는 일은 따로 도는 프로그램이 하고, 여기에는 어디까지 했는지와 결과를 적는다. */
@Entity
@Table(name = "festival_recap")
class FestivalRecap(
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "workspace_id")
    val workspace: Workspace,

    val festivalStartDate: LocalDate,
    val festivalEndDate: LocalDate,

    /** 축제가 끝난 뒤에 산 주점이라 포스터를 모아 맡기지 않고 바로 그린다. */
    val immediate: Boolean,

    @Column(length = 32)
    val shareToken: String
) : BaseEntity() {
    @Enumerated(EnumType.STRING)
    var status: RecapStatus = RecapStatus.CREATING

    @Column(length = 100)
    var displayName: String? = null

    @Convert(converter = RecapFactsConverter::class)
    @Column(columnDefinition = "TEXT")
    var facts: RecapFacts? = null

    @Column(length = 512)
    var videoUrl: String? = null
    var videoSeconds: Int? = null

    /** 영상 마지막 장면의 별명 카드를 따로 저장할 수 있게 뽑은 그림. */
    @Column(length = 512)
    var nicknameCardUrl: String? = null

    /** 프로그램이 이어서 하려고 적어 두는 기록(JSON). 서버는 읽지 않는다. */
    @Column(columnDefinition = "TEXT")
    var progress: String? = null

    /** 프로그램이 잡고 있는 동안에는 다른 곳에 내주지 않는다. 이때까지 소식이 없으면 꺼진 것으로 본다. 일을 마치면 null. */
    var leasedUntil: LocalDateTime? = null

    var retryRequested: Boolean = false
    var openedAt: LocalDateTime? = null
    var redrawCount: Int = 0

    @Column(length = MAX_FAILURE_REASON_LENGTH)
    var failureReason: String? = null

    @OneToMany(mappedBy = "recap", cascade = [CascadeType.ALL], orphanRemoval = true)
    @OrderBy("id")
    val posters: MutableList<FestivalRecapPoster> = mutableListOf()

    val video: RecapVideo? get() = videoUrl?.let { RecapVideo(it, videoSeconds ?: 0) }

    val redrawsLeft: Int get() = MAX_REDRAWS - redrawCount

    fun isLeased(now: LocalDateTime): Boolean = leasedUntil?.let { it >= now } ?: false

    companion object {
        const val MAX_FAILURE_REASON_LENGTH = 500
        private const val MAX_REDRAWS = 2
    }
}
