package dev.minkoi.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import dev.minkoi.app.bridge.MinkoiMediaBridge
import dev.minkoi.app.ui.MinkoiStudioRoot

@Composable
fun MinkoiApp(
    mediaBridge: MinkoiMediaBridge,
    onFirstFrameRendered: () -> Unit,
) {
    LaunchedEffect(Unit) {
        withFrameNanos { }
        onFirstFrameRendered()
    }
    MinkoiStudioRoot(mediaBridge = mediaBridge)
}
