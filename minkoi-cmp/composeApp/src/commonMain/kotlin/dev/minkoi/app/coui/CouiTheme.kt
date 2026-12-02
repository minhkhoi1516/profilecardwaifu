// Ported from suqi8/coui (Colors.kt + COUITheme.kt) tuned 1-to-1 to MINKOI 5.5 Warm Alabaster Light & Obsidian Aether Dark tokens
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
import androidx.compose.ui.graphics.lerp
import dev.minkoi.app.bridge.MinkoiFontPack
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme as miuixDarkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme as miuixLightColorScheme

@Immutable
data class CouiColors(
    val isDark: Boolean,
    val primary: Color,
    val primarySecondary: Color,
    /** Exact MINKOI 5.5 `--ui-accent-ink`: deepened on Warm Alabaster light surfaces, luminous on Obsidian dark glass. */
    val accentInk: Color,
    val positiveInk: Color,
    val positiveBg: Color,
    val positiveBorder: Color,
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

/** Exact MINKOI 5.5 Warm Editorial Alabaster Light Mode (`css/materials.css:101-136`). */
fun couiLightColorScheme(primary: Color, primarySecondary: Color): CouiColors {
    val accentInk = lerp(primary, Color(0xFF101826), 0.52f)
    return CouiColors(
        isDark = false,
        primary = primary,
        primarySecondary = primarySecondary,
        accentInk = accentInk,
        positiveInk = Color(0xFF205A46),
        positiveBg = Color(0x1410B981),
        positiveBorder = Color(0x3D10B981),
        onPrimary = Color.White,
        primaryHalftone = primary.copy(alpha = 0.14f),
        background = Color(0xFFEAE7DF),           // --surface-0: warm alabaster
        surface = Color(0xBDF5F2EA),              // --surface-base: rgba(245, 242, 234, 0.74)
        cardBorder = Color(0x2132302B),           // --color-border: rgba(50, 48, 43, 0.13)
        cardInnerSurface = Color(0xBAFAF7F0),     // --surface-2: rgba(250, 247, 240, 0.73)
        secondaryButton = Color(0x0E464137),      // --surface-pill: rgba(70, 65, 55, 0.055)
        transparentButton = Color(0x18464137),    // --surface-hover: rgba(70, 65, 55, 0.095)
        labelPrimary = Color(0xFF262B33),         // --color-text
        labelSecondary = Color(0xFF454E5C),       // --color-text-secondary
        labelTertiary = Color(0xFF5D6876),        // --color-text-muted
        divider = Color(0x1F32302B),              // warm alabaster divider
        press = Color(0x142A241C),
        hover = Color(0x0D2A241C),
        scrim = Color(0x2E1F1D19),                // --surface-scrim
    )
}

/** Exact MINKOI 5.5 Obsidian Aether Dark Mode (`css/materials.css:16-86`). */
fun couiDarkColorScheme(primary: Color, primarySecondary: Color): CouiColors {
    val accentInk = lerp(primary, Color.White, 0.22f)
    return CouiColors(
        isDark = true,
        primary = primary,
        primarySecondary = primarySecondary,
        accentInk = accentInk,
        positiveInk = Color(0xFF34D399),
        positiveBg = Color(0x1410B981),
        positiveBorder = Color(0x3D10B981),
        onPrimary = Color.White,
        primaryHalftone = primary.copy(alpha = 0.18f),
        background = Color(0xFF101217),           // --surface-0: obsidian
        surface = Color(0xAD191C23),              // --surface-base: rgba(25, 28, 35, 0.68)
        cardBorder = Color(0x1FFFFFFF),           // --color-border: rgba(255, 255, 255, 0.12)
        cardInnerSurface = Color(0x9E232730),     // --surface-2: rgba(35, 39, 48, 0.62)
        secondaryButton = Color(0x12FFFFFF),      // --surface-pill: rgba(255, 255, 255, 0.07)
        transparentButton = Color(0x1CFFFFFF),    // --surface-hover: rgba(255, 255, 255, 0.11)
        labelPrimary = Color(0xFFF1F2F5),         // --color-text
        labelSecondary = Color(0xFFC9CDD5),       // --color-text-secondary
        labelTertiary = Color(0xFFA3AAB7),        // --color-text-muted
        divider = Color(0x17FFFFFF),              // --aether-divider: rgba(255, 255, 255, 0.09)
        press = Color(0x22FFFFFF),
        hover = Color(0x12FFFFFF),
        scrim = Color(0x5205070C),
    )
}

val LocalCouiColors = staticCompositionLocalOf {
    couiDarkColorScheme(Color(0xFF38BDF8), Color(0xFFF43F5E))
}

val LocalMinkoiFonts = staticCompositionLocalOf { MinkoiFontPack() }

object CouiTheme {
    val colors: CouiColors
        @Composable @ReadOnlyComposable
        get() = LocalCouiColors.current

    val fonts: MinkoiFontPack
        @Composable @ReadOnlyComposable
        get() = LocalMinkoiFonts.current
}

/**
 * Unified Hybrid Theme:
 * - Warm Editorial Alabaster Light Mode & Obsidian Aether Dark Mode mirroring MINKOI 5.5 1-to-1.
 * - Provides all 3 Google Fonts (`Space Grotesk`, `Plus Jakarta Sans`, `Fira Code`), Japanese geometric sans (`M PLUS 1p`),
 *   and Font Awesome 6.5.1 Free via [LocalMinkoiFonts].
 */
@Composable
fun MinkoiHybridTheme(
    accentPrimary: Color,
    accentSecondary: Color,
    isDark: Boolean = isSystemInDarkTheme(),
    fontPack: MinkoiFontPack = MinkoiFontPack(),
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

    val defaultUiFont = fontPack.body ?: fontPack.jp
    val baseTextStyles = MiuixTheme.textStyles
    val themedTextStyles = remember(baseTextStyles, defaultUiFont) {
        if (defaultUiFont == null) {
            baseTextStyles
        } else {
            baseTextStyles.copy(
                main = baseTextStyles.main.copy(fontFamily = defaultUiFont),
                paragraph = baseTextStyles.paragraph.copy(fontFamily = defaultUiFont),
                body1 = baseTextStyles.body1.copy(fontFamily = defaultUiFont),
                body2 = baseTextStyles.body2.copy(fontFamily = defaultUiFont),
                button = baseTextStyles.button.copy(fontFamily = defaultUiFont),
                footnote1 = baseTextStyles.footnote1.copy(fontFamily = defaultUiFont),
                footnote2 = baseTextStyles.footnote2.copy(fontFamily = defaultUiFont),
                headline1 = baseTextStyles.headline1.copy(fontFamily = defaultUiFont),
                headline2 = baseTextStyles.headline2.copy(fontFamily = defaultUiFont),
                subtitle = baseTextStyles.subtitle.copy(fontFamily = defaultUiFont),
                title1 = baseTextStyles.title1.copy(fontFamily = defaultUiFont),
                title2 = baseTextStyles.title2.copy(fontFamily = defaultUiFont),
                title3 = baseTextStyles.title3.copy(fontFamily = defaultUiFont),
                title4 = baseTextStyles.title4.copy(fontFamily = defaultUiFont),
            )
        }
    }

    MiuixTheme(colors = miuixColors, textStyles = themedTextStyles) {
        CompositionLocalProvider(
            LocalCouiColors provides couiColors,
            LocalMinkoiFonts provides fontPack,
        ) {
            content()
        }
    }
}
