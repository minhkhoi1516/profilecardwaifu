package dev.minkoi.app.effects

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import dev.minkoi.app.bridge.AudioReactivityStore

/**
 * Skiko SKSL port of MINKOI 5.5 `js/fluid-bg.js` audio-reactive domain-warping fluid background.
 * Renders at 0.28x internal resolution scale and halts completely when Zen Mode is active or the
 * host document is hidden.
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
)
