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

enum class CompatibilityProfile {
    AUTO,
    MAXIMUM_FLUIDITY,
    FULL_VISUAL,
}

@Immutable
data class LauncherSettings(
    val drawerMode: DrawerMode = DrawerMode.VERTICAL,
    val searchBarPosition: SearchBarPosition = SearchBarPosition.BOTTOM,
    val drawerSortMode: DrawerSortMode = DrawerSortMode.ALPHABETICAL,
    val showAlphabetIndex: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val colorSource: ColorSource = ColorSource.DYNAMIC_MATERIAL_YOU,
    val iconPackPackage: String = "",
    val iconScalePercent: Int = 90,
    val badgeStyle: BadgeStyle = BadgeStyle.COUNT,
    val gridColumns: Int = 4,
    val homeRows: Int = 5,
    val drawerRows: Int = 5,
    val enableBlur: Boolean = true,
    val showAppLabelsOnHome: Boolean = true,
    val leftPageMode: LeftPageMode = LeftPageMode.NOTES,
    val compatibilityProfile: CompatibilityProfile = CompatibilityProfile.AUTO,
    val autoCheckUpdates: Boolean = true,
)
