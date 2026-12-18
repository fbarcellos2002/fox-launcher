package com.fbarcellos.foxlauncher.data.model

import androidx.compose.runtime.Immutable

@Immutable
data class AppInfo(
    val label: String,
    val packageName: String,
    val activityName: String,
    val originalLabel: String = label,
) {
    val componentKey: String
        get() = "$packageName/$activityName"
}
