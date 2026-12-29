package com.kioschool.kioschoolapi.domain.recap.enums

/** NOT_CREATED는 응답에만 쓰고 저장하지 않는다. */
enum class RecapStatus { NOT_CREATED, CREATING, READY, FAILED }

/** EXCLUDED는 여러 번 그려도 이름이 틀려서 뺀 포스터. */
enum class PosterStatus { CREATING, READY, EXCLUDED }

enum class PosterChoice { ORIGINAL, REDRAWN }

enum class RecapFileType(val extension: String, val contentType: String) {
    MP4("mp4", "video/mp4"),
    JPG("jpg", "image/jpeg")
}
