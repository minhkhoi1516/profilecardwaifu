import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import dev.minkoi.app.MinkoiApp
import dev.minkoi.app.bridge.BootBridge
import kotlinx.browser.document

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    val initialRenderMode = BootBridge.readRenderMode()
    val initialMotionProfile = BootBridge.readMotionProfile()
    val powHashPreview = BootBridge.readPowHashPreview()

    val rootContainer = document.getElementById("compose-root")
        ?: requireNotNull(document.body) { "Missing #compose-root or document.body" }

    ComposeViewport(rootContainer) {
        MinkoiApp(
            initialMotionProfile = initialMotionProfile,
            initialRenderMode = initialRenderMode,
            powHashPreview = powHashPreview,
            onPersistMotionProfile = { BootBridge.persistMotionProfile(it) },
            onPersistRenderMode = { BootBridge.persistRenderMode(it) },
            onFirstFrameRendered = { BootBridge.notifyAppMounted() }
        )
    }
}
