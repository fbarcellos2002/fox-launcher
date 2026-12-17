package com.fbarcellos.foxlauncher.data.model

import androidx.compose.runtime.Immutable

enum class DrawerMode {
    VERTICAL,
    HORIZONTAL,
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
    AMOLED,
}

enum class ColorSource {
    DYNAMIC_MATERIAL_YOU,
    FOX_ORANGE,
}

@Immutable
data class LauncherSettings(
    val drawerMode: DrawerMode = DrawerMode.VERTICAL,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val colorSource: ColorSource = ColorSource.DYNAMIC_MATERIAL_YOU,
    val gridColumns: Int = 4,
    val drawerRows: Int = 5,
    val showClock: Boolean = true,
    val enableBlur: Boolean = true,
    val showAppLabelsOnHome: Boolean = true,
    val autoCheckUpdates: Boolean = true,
)
