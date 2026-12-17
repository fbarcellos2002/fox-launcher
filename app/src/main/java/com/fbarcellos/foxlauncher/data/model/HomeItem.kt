package com.fbarcellos.foxlauncher.data.model

import androidx.compose.runtime.Immutable

@Immutable
data class FolderItem(
    val id: String,
    val name: String,
    val appKeys: List<String>,
)

@Immutable
data class WidgetEntry(
    val appWidgetId: Int,
    val heightDp: Int = 180,
)

@Immutable
data class HomeLayoutState(
    val dockKeys: List<String> = emptyList(),
    val homeAppKeys: List<String> = emptyList(),
    val folders: List<FolderItem> = emptyList(),
    val widgets: List<WidgetEntry> = emptyList(),
    val hiddenKeys: Set<String> = emptySet(),
    val initialized: Boolean = false,
)
