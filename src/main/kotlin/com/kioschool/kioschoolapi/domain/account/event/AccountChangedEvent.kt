package com.kioschool.kioschoolapi.domain.account.event

// 계좌는 사용자에게 붙어 있고 손님 화면에는 주점 주인의 계좌가 뜬다. 그래서 그 사용자가 주인인 주점마다 남긴다.
// null은 계좌가 없는 상태(처음 등록 전, 삭제·탈퇴 후)다.
data class AccountChangedEvent(
    val workspaceIds: List<Long>,
    val before: AccountSnapshot?,
    val after: AccountSnapshot?
)
