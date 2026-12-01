package dev.minkoi.app.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.minkoi.app.physics.MotionProfile
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme

enum class RenderMode(val id: String, val label: String, val description: String) {
    GLASS(
        id = "glass",
        label = "Glass Mode",
        description = "Bật shader khúc xạ Liquid Glass vật lý (Backdrop / SkSL)"
    ),
    BLUR(
        id = "blur",
        label = "Blur Mode",
        description = "Chế độ fallback nhẹ, làm mờ phẳng tối ưu tài nguyên"
    );

    companion object {
        fun fromId(raw: String): RenderMode {
            return if (raw.equals("blur", ignoreCase = true)) BLUR else GLASS
        }
    }
}

@Immutable
data class MinkoiColorTokens(
    val backgroundTop: Color,
    val backgroundBottom: Color,
    val surfaceCard: Color,
    val surfaceElevated: Color,
    val accentPrimary: Color,
    val accentSecondary: Color,
    val borderSubtle: Color,
    val borderSpecular: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val success: Color,
    val cardCornerRadius: Dp,
    val pillCornerRadius: Dp
)

val MiuixHyperOsTokens = MinkoiColorTokens(
    backgroundTop = Color(0xFF060A16),
    backgroundBottom = Color(0xFF0E162B),
    surfaceCard = Color(0xCC11192E),
    surfaceElevated = Color(0xE01A2440),
    accentPrimary = Color(0xFF38BDF8),
    accentSecondary = Color(0xFF818CF8),
    borderSubtle = Color(0x2894C5FF),
    borderSpecular = Color(0x4DFFFFFF),
    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Color(0xFFCBD5E1),
    textMuted = Color(0xFF94A3B8),
    success = Color(0xFF34D399),
    cardCornerRadius = 22.dp,
    pillCornerRadius = 14.dp
)

val CouiColorOsTokens = MinkoiColorTokens(
    backgroundTop = Color(0xFF090714),
    backgroundBottom = Color(0xFF1A102B),
    surfaceCard = Color(0xCC191429),
    surfaceElevated = Color(0xE0261D3E),
    accentPrimary = Color(0xFFF472B6),
    accentSecondary = Color(0xFF38BDF8),
    borderSubtle = Color(0x30F9A8D4),
    borderSpecular = Color(0x55FFFFFF),
    textPrimary = Color(0xFFFAF5FF),
    textSecondary = Color(0xFFE2D9F3),
    textMuted = Color(0xFFA79BBC),
    success = Color(0xFF34D399),
    cardCornerRadius = 28.dp,
    pillCornerRadius = 999.dp
)

data class MinkoiSettingsActions(
    val onSelectMotionProfile: (MotionProfile) -> Unit,
    val onSelectRenderMode: (RenderMode) -> Unit
)

val LocalMinkoiColors = staticCompositionLocalOf { MiuixHyperOsTokens }
val LocalMotionProfile = compositionLocalOf { MotionProfile.MIUIX }
val LocalRenderMode = compositionLocalOf { RenderMode.GLASS }
val LocalMinkoiSettings = staticCompositionLocalOf {
    MinkoiSettingsActions(
        onSelectMotionProfile = {},
        onSelectRenderMode = {}
    )
}

@Composable
fun MinkoiRootTheme(
    motionProfile: MotionProfile,
    renderMode: RenderMode,
    onSelectMotionProfile: (MotionProfile) -> Unit,
    onSelectRenderMode: (RenderMode) -> Unit,
    content: @Composable () -> Unit
) {
    val tokens = when (motionProfile) {
        MotionProfile.MIUIX -> MiuixHyperOsTokens
        MotionProfile.COUI -> CouiColorOsTokens
    }
    val actions = MinkoiSettingsActions(
        onSelectMotionProfile = onSelectMotionProfile,
        onSelectRenderMode = onSelectRenderMode
    )

    MiuixTheme(colors = darkColorScheme()) {
        CompositionLocalProvider(
            LocalMinkoiColors provides tokens,
            LocalMotionProfile provides motionProfile,
            LocalRenderMode provides renderMode,
            LocalMinkoiSettings provides actions,
            content = content
        )
    }
}
