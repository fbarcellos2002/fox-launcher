package com.fbarcellos.foxlauncher.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.fbarcellos.foxlauncher.data.model.ColorSource
import com.fbarcellos.foxlauncher.data.model.ThemeMode

val FoxOrange = Color(0xFFFF6B2B)
val FoxOrangeLight = Color(0xFFFF925C)
val FoxOrangeDark = Color(0xFFD94A11)
val FoxCream = Color(0xFFFFF5EE)

private val FoxDarkColorScheme = darkColorScheme(
    primary = FoxOrange,
    onPrimary = Color(0xFF1F0C04),
    primaryContainer = Color(0xFF542009),
    onPrimaryContainer = Color(0xFFFFDBCC),
    secondary = Color(0xFFE7BDB0),
    onSecondary = Color(0xFF442A20),
    secondaryContainer = Color(0xFF3A241C),
    onSecondaryContainer = Color(0xFFFFDBCC),
    tertiary = Color(0xFFD8C58D),
    background = Color(0xFF141110),
    onBackground = Color(0xFFF3ECE8),
    surface = Color(0xFF1B1715),
    onSurface = Color(0xFFF3ECE8),
    surfaceVariant = Color(0xFF2B2421),
    onSurfaceVariant = Color(0xFFD6C3BA),
    outline = Color(0xFF6B5B54),
)

private val FoxLightColorScheme = lightColorScheme(
    primary = FoxOrangeDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDBCC),
    onPrimaryContainer = Color(0xFF3A1202),
    secondary = Color(0xFF77574B),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE5D9),
    onSecondaryContainer = Color(0xFF2C160D),
    background = Color(0xFFFFFBF9),
    onBackground = Color(0xFF201A18),
    surface = Color(0xFFFFF7F4),
    onSurface = Color(0xFF201A18),
    surfaceVariant = Color(0xFFF3E2DA),
    onSurfaceVariant = Color(0xFF53443D),
    outline = Color(0xFF85736B),
)

private val FoxTypography = Typography(
    displayLarge = TextStyle(
        fontSize = 56.sp,
        lineHeight = 62.sp,
        fontWeight = FontWeight.Light,
        letterSpacing = (-1.5).sp,
    ),
    headlineMedium = TextStyle(
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Medium,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Normal,
    ),
)

@Composable
fun FoxLauncherTheme(
    themeMode: ThemeMode,
    colorSource: ColorSource,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }

    val baseScheme = when {
        colorSource == ColorSource.DYNAMIC_MATERIAL_YOU && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> FoxDarkColorScheme
        else -> FoxLightColorScheme
    }

    val finalScheme = if (themeMode == ThemeMode.AMOLED) {
        baseScheme.copy(
            background = Color.Black,
            surface = Color(0xFF0A0A0A),
            surfaceVariant = Color(0xFF171717),
        )
    } else {
        baseScheme
    }

    MaterialTheme(
        colorScheme = finalScheme,
        typography = FoxTypography,
        content = content,
    )
}
