package com.fbarcellos.foxlauncher.data.model

import androidx.compose.runtime.Immutable

enum class DrawerMode {
    VERTICAL,
    HORIZONTAL,
}

enum class SearchBarPosition {
    BOTTOM,
    TOP,
}

enum class DrawerSortMode {
    ALPHABETICAL,
    CUSTOM,
}

enum class BadgeStyle {
    OFF,
    DOT,
    COUNT,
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
    AMORZINHO_BLUE,
    CRIMSON_MONO,
}

enum class LeftPageMode {
    NOTES,
    EXTRA_HOME_PAGE,
    OFF,
}

@Immutable
data class LauncherSettings(
    val drawerMode: DrawerMode = DrawerMode.VERTICAL,
    val searchBarPosition: SearchBarPosition = SearchBarPosition.BOTTOM,
    val drawerSortMode: DrawerSortMode = DrawerSortMode.ALPHABETICAL,
    val showAlphabetIndex: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val colorSource: ColorSource = ColorSource.DYNAMIC_MATERIAL_YOU,
    val themedHomeIcons: Boolean = false,
    val iconPackPackage: String = "",
    val badgeStyle: BadgeStyle = BadgeStyle.COUNT,
    val doubleTapToLock: Boolean = true,
    val gridColumns: Int = 4,
    val homeRows: Int = 5,
    val drawerRows: Int = 5,
    val showClock: Boolean = true,
    val enableBlur: Boolean = true,
    val showAppLabelsOnHome: Boolean = true,
    val leftPageMode: LeftPageMode = LeftPageMode.NOTES,
    val homeVideoWallpaperEnabled: Boolean = false,
    val autoCheckUpdates: Boolean = true,
)
