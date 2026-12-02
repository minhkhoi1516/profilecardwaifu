import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import dev.minkoi.app.MinkoiApp
import dev.minkoi.app.bridge.BootBridge
import dev.minkoi.app.bridge.WebMediaBridge
import kotlinx.browser.document

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    val rootContainer = document.getElementById("compose-root")
        ?: requireNotNull(document.body) { "Missing #compose-root or document.body" }

    ComposeViewport(rootContainer) {
        MinkoiApp(
            mediaBridge = WebMediaBridge,
            onFirstFrameRendered = { BootBridge.notifyAppMounted() },
        )
    }
}
