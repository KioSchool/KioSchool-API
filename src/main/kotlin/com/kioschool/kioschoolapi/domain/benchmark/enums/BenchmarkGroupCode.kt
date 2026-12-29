package com.kioschool.kioschoolapi.domain.benchmark.enums

/** 우리 주점을 어느 주점들과 비교하는지. */
enum class BenchmarkGroupCode {
    /** 같은 날 영업한 주점 */
    SAME_DAY,

    /** 직전 두 시즌에 영업했고 테이블 수가 비슷한 주점 */
    SIMILAR_TABLES,

    /** 직전 두 시즌에 영업한 모든 주점. 테이블 수가 비슷한 주점이 모자랄 때 대신 쓴다. */
    RECENT_SEASONS,

    /** 지금까지 영업한 모든 주점 */
    ALL_TIME
}
