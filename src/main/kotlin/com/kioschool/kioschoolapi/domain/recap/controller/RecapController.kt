package com.kioschool.kioschoolapi.domain.recap.controller

import com.kioschool.kioschoolapi.domain.recap.dto.SharedRecapDto
import com.kioschool.kioschoolapi.domain.recap.facade.RecapFacade
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RestController

@Tag(name = "Recap Controller")
@RestController
class RecapController(
    private val recapFacade: RecapFacade
) {
    @Operation(
        summary = "공유한 RECAP 조회",
        description = "로그인 없이 봅니다. 매출과 주점 번호는 없습니다. 아직 열리지 않았거나 패스 발급이 취소됐으면 404입니다."
    )
    @GetMapping("/recaps/{shareToken}")
    fun getShared(@PathVariable shareToken: String): SharedRecapDto = recapFacade.getShared(shareToken)
}
