package com.kioschool.kioschoolapi.global.googleanalytics.service

import com.google.auth.oauth2.GoogleCredentials
import org.springframework.stereotype.Component

/** 로그를 GCP로 보내는 서비스 계정으로 GA도 읽는다. 그 계정을 GA 속성에 뷰어로 넣어야 한다. */
@Component
class GoogleAccessTokenReader {
    private val credentials by lazy { GoogleCredentials.getApplicationDefault().createScoped(SCOPE) }

    fun read(): String {
        credentials.refreshIfExpired()
        return credentials.accessToken.tokenValue
    }

    companion object {
        private const val SCOPE = "https://www.googleapis.com/auth/analytics.readonly"
    }
}
