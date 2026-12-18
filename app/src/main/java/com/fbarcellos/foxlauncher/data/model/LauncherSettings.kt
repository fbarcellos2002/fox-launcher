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

enum class HomeSwipeDownAction {
    NOTIFICATIONS,
    SEARCH_DRAWER,
    OPEN_NOTES,
}

enum class FolderStyle {
    TRANSLUCENT,
    ACCENT_TINT,
    DARK_GLASS,
    SOLID_SURFACE,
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
    val lockHomeLayout: Boolean = false,
    val homeSwipeDownAction: HomeSwipeDownAction = HomeSwipeDownAction.NOTIFICATIONS,
    val folderStyle: FolderStyle = FolderStyle.TRANSLUCENT,
    val showRecentAppsInDrawer: Boolean = true,
    val lockHiddenApps: Boolean = false,
    val autoCheckUpdates: Boolean = true,
)
