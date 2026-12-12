package com.looker.droidify.data.model

data class Authentication(
    val username: String,
    val password: String,
)

data class VersionInfo(
    val timestamp: Long,
    val etag: String?,
)
