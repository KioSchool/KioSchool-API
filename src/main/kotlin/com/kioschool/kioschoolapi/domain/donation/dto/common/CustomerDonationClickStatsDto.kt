package com.kioschool.kioschoolapi.domain.donation.dto.common

data class CustomerDonationClickStatsDto(
    val startDate: String,
    val endDate: String,
    val summary: Summary,
    val daily: List<DailyPoint>,
    val byAmount: List<Bucket>,
    val byMethod: List<Bucket>,
    // 창 모양 id. 12/8 아래 창부터 anchor-sheet, 그 전 가운데 창은 anchor.
    val byVariant: List<Bucket>,
    // 가운데 창(anchor)에서만 기록했다. 배포 중인 슈퍼어드민 화면이 읽어서 남겨 둔다.
    val byNoteIndex: List<Bucket>,
    val topWorkspaces: List<WorkspaceItem>
) {
    data class Summary(
        val totalClicks: Long,
        // '한 번 더 응원하기'나 수단을 바꿔 다시 누르면 한 주문에 클릭이 여러 건 쌓인다.
        val uniqueOrders: Long,
        val clickedAmountSum: Long,
        val averageAmount: Long,
        val ordersInRange: Long,
        // 모달은 24시간 스누즈·후원 완료 시 다시 뜨지 않으므로 실제 노출 대비 비율보다 낮게 나온다.
        val clickRatePerOrder: Double,
        val depositedClicks: Long,
        val depositedOrders: Long,
        val depositAmountSum: Long,
        // 입금 확인된 주문 ÷ 클릭한 고유 주문. 슈퍼어드민이 체크하지 않은 입금은 빠진다.
        val depositRatePerOrder: Double
    )

    data class DailyPoint(
        val date: String,
        val clicks: Long,
        val uniqueOrders: Long,
        val amountSum: Long,
        val depositAmountSum: Long
    )

    data class Bucket(
        val key: String?,
        val clicks: Long,
        val ratio: Double,
        val depositedClicks: Long
    )

    data class WorkspaceItem(
        val workspaceId: Long,
        val workspaceName: String?,
        val clicks: Long,
        val uniqueOrders: Long,
        val amountSum: Long,
        val depositAmountSum: Long
    )
}
