package com.Obenkyo.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.Obenkyo.R
import com.Obenkyo.data.model.ThemeMode
import com.Obenkyo.data.settings.AppLanguage
import java.io.File

@Immutable
data class ObenkyoColors(
    val canvasBg: Color,
    val surfaceCard: Color,
    val surfaceSubtle: Color,
    val obsidianCard: Color,
    val obsidianBorder: Color,
    val brandOrange: Color,
    val brandOrangeSoft: Color,
    val brandOrangeBorder: Color,
    val brandOrangeInk: Color,
    val warmSandSoft: Color,
    val warmSandBorder: Color,
    val warmSandInk: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val onDarkPrimary: Color,
    val onDarkSecondary: Color,
    val semanticSuccess: Color,
    val semanticSuccessInk: Color,
    val semanticWarning: Color,
    val semanticWarningInk: Color,
    val semanticError: Color,
    val semanticErrorInk: Color,
    val hairlineBorder: Color,
    val isDark: Boolean
)

val LightObenkyoColors = ObenkyoColors(
    canvasBg = Color(0xFFF7F6F4),
    surfaceCard = Color(0xFFFFFFFF),
    surfaceSubtle = Color(0xFFF2F1EE),
    obsidianCard = Color(0xFF16161A),
    obsidianBorder = Color(0xFF282830),
    brandOrange = Color(0xFFFF6F1F),
    brandOrangeSoft = Color(0xFFFFF0E5),
    brandOrangeBorder = Color(0xFFFFCCA8),
    brandOrangeInk = Color(0xFFB34000),
    warmSandSoft = Color(0xFFEFECE6),
    warmSandBorder = Color(0xFFDCD7CE),
    warmSandInk = Color(0xFF46433D),
    textPrimary = Color(0xFF141418),
    textSecondary = Color(0xFF5D606B),
    onDarkPrimary = Color(0xFFF5F5F7),
    onDarkSecondary = Color(0xFFA7AAB8),
    semanticSuccess = Color(0xFF22C55E),
    semanticSuccessInk = Color(0xFF137338),
    semanticWarning = Color(0xFFF59E0B),
    semanticWarningInk = Color(0xFF92400E),
    semanticError = Color(0xFFEF4444),
    semanticErrorInk = Color(0xFFB91C1C),
    hairlineBorder = Color(0xFFE6E4DE),
    isDark = false
)

val DarkObenkyoColors = ObenkyoColors(
    canvasBg = Color(0xFF0E0E11),
    surfaceCard = Color(0xFF19191F),
    surfaceSubtle = Color(0xFF23232B),
    obsidianCard = Color(0xFF262630),
    obsidianBorder = Color(0xFF343442),
    brandOrange = Color(0xFFFF7A2F),
    brandOrangeSoft = Color(0xFF2B1A11),
    brandOrangeBorder = Color(0xFF6E3518),
    brandOrangeInk = Color(0xFFFF9E66),
    warmSandSoft = Color(0xFF222229),
    warmSandBorder = Color(0xFF34343F),
    warmSandInk = Color(0xFFD8D6CF),
    textPrimary = Color(0xFFF5F5F7),
    textSecondary = Color(0xFF9A9DAA),
    onDarkPrimary = Color(0xFFF5F5F7),
    onDarkSecondary = Color(0xFFA4A7B4),
    semanticSuccess = Color(0xFF22C55E),
    semanticSuccessInk = Color(0xFF4ADE80),
    semanticWarning = Color(0xFFF59E0B),
    semanticWarningInk = Color(0xFFFBBF24),
    semanticError = Color(0xFFEF4444),
    semanticErrorInk = Color(0xFFF87171),
    hairlineBorder = Color(0xFF2D2D38),
    isDark = true
)

val LocalObenkyoColors = staticCompositionLocalOf { LightObenkyoColors }
val LocalJapaneseFontFamily = staticCompositionLocalOf<FontFamily> { FontFamily.SansSerif }
val LocalHapticsEnabled = staticCompositionLocalOf { true }

val PlusJakartaSansFamily = FontFamily(
    Font(R.font.plus_jakarta_sans_regular, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans_medium, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans_semibold, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans_bold, FontWeight.Bold),
    Font(R.font.plus_jakarta_sans_extrabold, FontWeight.ExtraBold)
)

private val ObenkyoTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.8).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp
    ),
    titleLarge = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 1.0.sp
    )
)

private val ObenkyoShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

fun loadJapaneseFontFamily(customFontPath: String): FontFamily {
    if (customFontPath.isBlank()) return FontFamily.SansSerif
    return runCatching {
        val f = File(customFontPath)
        if (f.exists() && f.canRead() && f.length() > 1024L) {
            FontFamily(Font(file = f))
        } else {
            FontFamily.SansSerif
        }
    }.getOrElse { FontFamily.SansSerif }
}

@Composable
fun ObenkyoTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    languageCode: String = "",
    customFontPath: String = "",
    hapticsEnabled: Boolean = true,
    motionEnabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> systemDark
    }

    val tokens = if (useDark) DarkObenkyoColors else LightObenkyoColors
    val jpFont = remember(customFontPath) { loadJapaneseFontFamily(customFontPath) }
    val baseContext = LocalContext.current
    val localizedRes = remember(baseContext, languageCode) {
        AppLanguage.localizedResources(baseContext, languageCode)
    }

    val colorScheme = if (useDark) {
        darkColorScheme(
            primary = tokens.brandOrange,
            onPrimary = Color(0xFF141418),
            primaryContainer = tokens.brandOrangeSoft,
            onPrimaryContainer = tokens.brandOrangeInk,
            secondary = tokens.warmSandInk,
            onSecondary = Color(0xFF141418),
            secondaryContainer = tokens.warmSandSoft,
            onSecondaryContainer = tokens.warmSandInk,
            background = tokens.canvasBg,
            onBackground = tokens.textPrimary,
            surface = tokens.surfaceCard,
            onSurface = tokens.textPrimary,
            surfaceVariant = tokens.surfaceSubtle,
            onSurfaceVariant = tokens.textSecondary,
            outline = tokens.obsidianBorder,
            outlineVariant = tokens.hairlineBorder,
            error = tokens.semanticError,
            onError = Color(0xFF141418)
        )
    } else {
        lightColorScheme(
            primary = tokens.brandOrange,
            onPrimary = Color(0xFF141418),
            primaryContainer = tokens.brandOrangeSoft,
            onPrimaryContainer = tokens.brandOrangeInk,
            secondary = tokens.obsidianCard,
            onSecondary = tokens.onDarkPrimary,
            secondaryContainer = tokens.warmSandSoft,
            onSecondaryContainer = tokens.warmSandInk,
            background = tokens.canvasBg,
            onBackground = tokens.textPrimary,
            surface = tokens.surfaceCard,
            onSurface = tokens.textPrimary,
            surfaceVariant = tokens.surfaceSubtle,
            onSurfaceVariant = tokens.textSecondary,
            outline = tokens.brandOrangeBorder,
            outlineVariant = tokens.hairlineBorder,
            error = tokens.semanticError,
            onError = Color(0xFF141418)
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !useDark
                    isAppearanceLightNavigationBars = !useDark
                }
                @Suppress("DEPRECATION")
                window.statusBarColor = Color.Transparent.toArgb()
                @Suppress("DEPRECATION")
                window.navigationBarColor = Color.Transparent.toArgb()
            }
        }
    }

    CompositionLocalProvider(
        LocalObenkyoColors provides tokens,
        LocalJapaneseFontFamily provides jpFont,
        LocalHapticsEnabled provides hapticsEnabled,
        LocalAppResources provides localizedRes,
        com.Obenkyo.ui.motion.LocalMotionEnabled provides motionEnabled
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ObenkyoTypography,
            shapes = ObenkyoShapes,
            content = content
        )
    }
}

object ObenkyoTheme {
    val colors: ObenkyoColors
        @Composable get() = LocalObenkyoColors.current
}
