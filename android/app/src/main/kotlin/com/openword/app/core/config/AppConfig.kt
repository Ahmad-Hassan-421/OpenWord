package com.openword.app.core.config

import com.openword.app.BuildConfig

object AppConfig {
    const val APP_NAME: String = "OpenWord"
    val apiBaseUrl: String = BuildConfig.API_BASE_URL
    val versionName: String = BuildConfig.VERSION_NAME
    val versionCode: Int = BuildConfig.VERSION_CODE
}
