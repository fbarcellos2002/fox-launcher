package com.fbarcellos.foxlauncher.data.model

import androidx.compose.runtime.Immutable

@Immutable
data class ReleaseInfo(
    val versionName: String,
    val tagName: String,
    val title: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val apkSizeBytes: Long = -1L,
    val publishedAt: String = "",
)

sealed interface UpdateCheckResult {
    data object Idle : UpdateCheckResult
    data object Checking : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    data class Available(val release: ReleaseInfo) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

@Immutable
sealed interface UpdateDownloadState {
    data object Idle : UpdateDownloadState
    data class Downloading(
        val percent: Int,
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : UpdateDownloadState
    data class ReadyToInstall(val apkFilePath: String, val tagName: String) : UpdateDownloadState
    data class Error(val message: String) : UpdateDownloadState
}
