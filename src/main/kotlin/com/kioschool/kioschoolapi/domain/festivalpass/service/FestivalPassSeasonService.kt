package com.kioschool.kioschoolapi.domain.festivalpass.service

import com.kioschool.kioschoolapi.domain.festivalpass.dto.FestivalPassSeasonDto
import com.kioschool.kioschoolapi.domain.festivalpass.dto.SaveFestivalPassSeasonRequestBody
import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPassSeason
import com.kioschool.kioschoolapi.domain.festivalpass.repository.FestivalPassRepository
import com.kioschool.kioschoolapi.domain.festivalpass.repository.FestivalPassRequestRepository
import com.kioschool.kioschoolapi.domain.festivalpass.repository.FestivalPassSeasonRepository
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class FestivalPassSeasonService(
    private val seasonRepository: FestivalPassSeasonRepository,
    private val requestRepository: FestivalPassRequestRepository,
    private val passRepository: FestivalPassRepository
) {
    @Transactional(readOnly = true)
    fun getSeasons(): List<FestivalPassSeasonDto> =
        seasonRepository.findAllByOrderByStartsOnDesc().map { FestivalPassSeasonDto.of(it, isInUse(it)) }

    @Transactional
    fun create(body: SaveFestivalPassSeasonRequestBody): FestivalPassSeasonDto {
        validate(body, seasonId = null)

        val season = seasonRepository.saveAndFlush(
            FestivalPassSeason(
                code = body.code.trim(),
                startsOn = body.startsOn,
                endsOn = body.endsOn,
                onSaleFrom = body.onSaleFrom,
                price = body.price,
                regularPrice = body.regularPrice,
                refundPolicyVersion = body.refundPolicyVersion.trim()
            )
        )
        return FestivalPassSeasonDto.of(season, inUse = false)
    }

    /** 이미 들어온 요청은 요청할 때의 금액과 환불 규정을 따로 적어 두어 바뀌지 않는다. */
    @Transactional
    fun update(seasonId: Long, body: SaveFestivalPassSeasonRequestBody): FestivalPassSeasonDto {
        val season = seasonRepository.findByIdOrNull(seasonId)
            ?: throw CustomException(ErrorCode.FESTIVAL_PASS_SEASON_NOT_FOUND)
        validate(body, seasonId)

        val inUse = isInUse(season)
        val narrowed = body.startsOn > season.startsOn || body.endsOn < season.endsOn ||
            body.onSaleFrom > season.onSaleFrom
        if (inUse && narrowed) throw CustomException(ErrorCode.FESTIVAL_PASS_SEASON_IN_USE)

        season.code = body.code.trim()
        season.startsOn = body.startsOn
        season.endsOn = body.endsOn
        season.onSaleFrom = body.onSaleFrom
        season.price = body.price
        season.regularPrice = body.regularPrice
        season.refundPolicyVersion = body.refundPolicyVersion.trim()
        return FestivalPassSeasonDto.of(seasonRepository.saveAndFlush(season), inUse)
    }

    private fun isInUse(season: FestivalPassSeason): Boolean =
        requestRepository.existsBySeasonId(season.id) || passRepository.existsBySeasonId(season.id)

    private fun validate(body: SaveFestivalPassSeasonRequestBody, seasonId: Long?) {
        if (body.startsOn > body.endsOn) {
            throw CustomException(ErrorCode.INVALID_INPUT, "종료일은 시작일보다 빠를 수 없습니다.")
        }
        // 시즌이 시작돼야 살 수 있어, 더 이른 날을 적으면 그날부터 팔리는 줄 알게 된다
        if (body.onSaleFrom !in body.startsOn..body.endsOn) {
            throw CustomException(ErrorCode.INVALID_INPUT, "판매 시작일은 시즌 기간 안이어야 합니다.")
        }
        if (body.regularPrice < body.price) {
            throw CustomException(ErrorCode.INVALID_INPUT, "정가는 가격보다 낮을 수 없습니다.")
        }

        val others = seasonRepository.findAll().filter { it.id != seasonId }
        if (others.any { it.code == body.code.trim() }) {
            throw CustomException(ErrorCode.FESTIVAL_PASS_SEASON_ALREADY_EXISTS)
        }
        // 겹치는 날에는 어느 시즌을 팔지 정할 수 없다
        if (others.any { it.startsOn <= body.endsOn && body.startsOn <= it.endsOn }) {
            throw CustomException(ErrorCode.FESTIVAL_PASS_SEASON_OVERLAPPED)
        }
    }
}
