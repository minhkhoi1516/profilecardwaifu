// Ported from suqi8/coui (Colors.kt + COUITheme.kt) — Smart Light/Dark Adaptive Theme
package dev.minkoi.app.coui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme as miuixDarkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme as miuixLightColorScheme

@Immutable
data class CouiColors(
    val isDark: Boolean,
    val primary: Color,
    val primarySecondary: Color,
    val onPrimary: Color,
    val primaryHalftone: Color,
    val background: Color,
    val surface: Color,
    val cardBorder: Color,
    val cardInnerSurface: Color,
    val secondaryButton: Color,
    val transparentButton: Color,
    val labelPrimary: Color,
    val labelSecondary: Color,
    val labelTertiary: Color,
    val divider: Color,
    val press: Color,
    val hover: Color,
    val scrim: Color,
)

fun couiLightColorScheme(primary: Color, primarySecondary: Color): CouiColors = CouiColors(
    isDark = false,
    primary = primary,
    primarySecondary = primarySecondary,
    onPrimary = Color.White,
    primaryHalftone = primary.copy(alpha = 0.16f),
    background = Color(0xFFF0F1F2),
    surface = Color(0xCCFFFFFF),
    cardBorder = Color(0xD9FFFFFF),
    cardInnerSurface = Color(0x88FFFFFF),
    secondaryButton = Color(0x14000000),
    transparentButton = Color(0x2EFFFFFF),
    labelPrimary = Color(0xE6000000),
    labelSecondary = Color(0x99000000),
    labelTertiary = Color(0x61000000),
    divider = Color(0x1A000000),
    press = Color(0x14000000),
    hover = Color(0x0D000000),
    scrim = Color(0x28F6F4F7),
)

fun couiDarkColorScheme(primary: Color, primarySecondary: Color): CouiColors = CouiColors(
    isDark = true,
    primary = primary,
    primarySecondary = primarySecondary,
    onPrimary = Color.White,
    primaryHalftone = primary.copy(alpha = 0.24f),
    background = Color(0xFF0A0C12),
    surface = Color(0xB81C1E26),
    cardBorder = Color(0x2EFFFFFF),
    cardInnerSurface = Color(0x24FFFFFF),
    secondaryButton = Color(0x22FFFFFF),
    transparentButton = Color(0x1EFFFFFF),
    labelPrimary = Color(0xF2FFFFFF),
    labelSecondary = Color(0xB3FFFFFF),
    labelTertiary = Color(0x73FFFFFF),
    divider = Color(0x22FFFFFF),
    press = Color(0x26FFFFFF),
    hover = Color(0x14FFFFFF),
    scrim = Color(0x66080B14),
)

val LocalCouiColors = staticCompositionLocalOf {
    couiDarkColorScheme(Color(0xFF38BDF8), Color(0xFFF43F5E))
}

object CouiTheme {
    val colors: CouiColors
        @Composable @ReadOnlyComposable
        get() = LocalCouiColors.current
}

/**
 * Unified Hybrid Theme:
 * - Smart Light/Dark automatically follows `isSystemInDarkTheme()` just like upstream COUI 17.
 * - Smoothly animates the Waifu primary accent color across both COUI components and Miuix overlays.
 * - Provides real `MiuixTheme` underneath so `OverlayListPopup` / `DropdownImpl` adapt to Light/Dark seamlessly.
 */
@Composable
fun MinkoiHybridTheme(
    accentPrimary: Color,
    accentSecondary: Color,
    isDark: Boolean = isSystemInDarkTheme(),
    appFontFamily: FontFamily? = null,
    content: @Composable () -> Unit,
) {
    val animatedPrimary by animateColorAsState(
        targetValue = accentPrimary,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "waifuPrimary",
    )
    val animatedSecondary by animateColorAsState(
        targetValue = accentSecondary,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "waifuSecondary",
    )

    val couiColors = if (isDark) {
        couiDarkColorScheme(animatedPrimary, animatedSecondary)
    } else {
        couiLightColorScheme(animatedPrimary, animatedSecondary)
    }

    val miuixColors = if (isDark) {
        miuixDarkColorScheme(primary = animatedPrimary)
    } else {
        miuixLightColorScheme(primary = animatedPrimary)
    }

    val baseTextStyles = MiuixTheme.textStyles
    val themedTextStyles = remember(baseTextStyles, appFontFamily) {
        if (appFontFamily == null) {
            baseTextStyles
        } else {
            baseTextStyles.copy(
                main = baseTextStyles.main.copy(fontFamily = appFontFamily),
                paragraph = baseTextStyles.paragraph.copy(fontFamily = appFontFamily),
                body1 = baseTextStyles.body1.copy(fontFamily = appFontFamily),
                body2 = baseTextStyles.body2.copy(fontFamily = appFontFamily),
                button = baseTextStyles.button.copy(fontFamily = appFontFamily),
                footnote1 = baseTextStyles.footnote1.copy(fontFamily = appFontFamily),
                footnote2 = baseTextStyles.footnote2.copy(fontFamily = appFontFamily),
                headline1 = baseTextStyles.headline1.copy(fontFamily = appFontFamily),
                headline2 = baseTextStyles.headline2.copy(fontFamily = appFontFamily),
                subtitle = baseTextStyles.subtitle.copy(fontFamily = appFontFamily),
                title1 = baseTextStyles.title1.copy(fontFamily = appFontFamily),
                title2 = baseTextStyles.title2.copy(fontFamily = appFontFamily),
                title3 = baseTextStyles.title3.copy(fontFamily = appFontFamily),
                title4 = baseTextStyles.title4.copy(fontFamily = appFontFamily),
            )
        }
    }

    MiuixTheme(colors = miuixColors, textStyles = themedTextStyles) {
        CompositionLocalProvider(LocalCouiColors provides couiColors) {
            content()
        }
    }
}
