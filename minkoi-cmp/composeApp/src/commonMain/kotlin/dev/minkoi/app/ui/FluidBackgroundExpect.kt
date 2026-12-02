package dev.minkoi.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/**
 * Exact Skiko SKSL port of MINKOI 5.5 `js/fluid-bg.js` GPU Audio-Reactive Domain-Warping Fluid Shader.
 * Pauses automatically in Zen Mode (`isZenMode == true`) just like original 5.5.
 */
@Composable
expect fun FluidBackgroundShaderLayer(
    accentColor: Color,
    bassEnergy: Float,
    isDark: Boolean,
    isZenMode: Boolean,
    modifier: Modifier = Modifier,
)
