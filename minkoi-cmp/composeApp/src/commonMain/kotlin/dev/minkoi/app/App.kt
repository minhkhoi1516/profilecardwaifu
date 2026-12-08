package dev.minkoi.app

import androidx.compose.runtime.Composable
import dev.minkoi.app.bridge.MinkoiMediaBridge
import dev.minkoi.app.ui.MinkoiStudioRoot

@Composable
fun App(mediaBridge: MinkoiMediaBridge) {
    MinkoiStudioRoot(mediaBridge = mediaBridge)
}
