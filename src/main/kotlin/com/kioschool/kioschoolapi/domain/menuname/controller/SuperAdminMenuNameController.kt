package com.kioschool.kioschoolapi.domain.menuname.controller

import com.kioschool.kioschoolapi.domain.menuname.dto.MenuGroupDto
import com.kioschool.kioschoolapi.domain.menuname.dto.MenuGroupRequestBody
import com.kioschool.kioschoolapi.domain.menuname.dto.MoveMenuNamesRequestBody
import com.kioschool.kioschoolapi.domain.menuname.dto.SoldMenuNameDto
import com.kioschool.kioschoolapi.domain.menuname.facade.SuperAdminMenuNameFacade
import com.kioschool.kioschoolapi.global.security.annotation.AdminUsername
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.data.domain.Page
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*

@Tag(name = "Super Admin Menu Name Controller")
@RestController
@RequestMapping("/super-admin")
class SuperAdminMenuNameController(
    private val superAdminMenuNameFacade: SuperAdminMenuNameFacade
) {
    @Operation(
        summary = "팔린 메뉴 이름 조회",
        description = "직전 두 시즌부터 지금까지 팔린 메뉴 이름과 그 묶음을 판 주점이 많은 순으로 조회합니다. " +
            "needsReview가 true면 어느 묶음인지 모르거나 그 밖의 음식인 이름만 조회하고, 한 번 옮긴 이름은 뺍니다."
    )
    @GetMapping("/menu-names")
    fun getMenuNames(
        @RequestParam(defaultValue = "false") needsReview: Boolean,
        @RequestParam(required = false) menuGroupId: Long?,
        @RequestParam(required = false) keyword: String?,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int
    ): Page<SoldMenuNameDto> = superAdminMenuNameFacade.getMenuNames(needsReview, menuGroupId, keyword, page, size)

    @Operation(
        summary = "메뉴 이름의 묶음 옮기기",
        description = "옮긴 묶음은 규칙과 AI보다 앞섭니다. 가격 비교에는 다음 날 오전 9시 15분에 다시 계산할 때 반영됩니다."
    )
    @PutMapping("/menu-names")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun moveNames(@AdminUsername username: String, @RequestBody @Valid body: MoveMenuNamesRequestBody) {
        superAdminMenuNameFacade.moveNames(username, body.names, body.menuGroupId)
    }

    @Operation(summary = "메뉴 묶음 조회")
    @GetMapping("/menu-groups")
    fun getGroups(): List<MenuGroupDto> = superAdminMenuNameFacade.getGroups()

    @Operation(summary = "메뉴 묶음 추가", description = "다른 주점과 가격을 비교하는 음식 묶음을 만듭니다. 이미 있는 이름이면 409입니다.")
    @PostMapping("/menu-groups")
    fun addGroup(@AdminUsername username: String, @RequestBody @Valid body: MenuGroupRequestBody): MenuGroupDto =
        superAdminMenuNameFacade.addGroup(username, body.label)

    @Operation(summary = "메뉴 묶음 이름 수정", description = "세트나 그 밖의 음식처럼 가격을 비교하지 않는 묶음의 이름은 바꿀 수 없습니다.")
    @PutMapping("/menu-groups/{menuGroupId}")
    fun renameGroup(
        @AdminUsername username: String,
        @PathVariable menuGroupId: Long,
        @RequestBody @Valid body: MenuGroupRequestBody
    ): MenuGroupDto = superAdminMenuNameFacade.renameGroup(username, menuGroupId, body.label)
}
