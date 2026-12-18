package dev.minkoi.app.effects

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import dev.minkoi.app.bridge.AudioReactivityStore

/**
 * Skiko SKSL port of MINKOI 5.5 `js/fluid-bg.js` audio-reactive domain-warping fluid background.
 *
 * The `RuntimeEffect` and offscreen surface cache stay alive in ONE stable composition slot across
 * Zen Mode toggles and `High <-> Smooth` tier switches (no recompile, no dispose); the pass simply
 * stops drawing while Zen Mode is active.
 */
@Composable
expect fun FluidBackgroundShaderLayer(
    accentPrimary: Color,
    accentSecondary: Color,
    isDark: Boolean,
    isZenMode: Boolean,
    reactivityStore: AudioReactivityStore,
    isDocumentHidden: () -> Boolean,
    modifier: Modifier = Modifier,
    maxPixelBudget: Int = 240_000,
    targetFps: Int = 60,
    isReducedMotion: Boolean = false,
    isPlaying: Boolean = false,
)
