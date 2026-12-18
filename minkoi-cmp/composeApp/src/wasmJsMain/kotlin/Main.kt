import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import dev.minkoi.app.App
import dev.minkoi.app.bridge.WebMediaBridge
import dev.minkoi.app.bridge.startWallpaperWorker

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    if (startWallpaperWorker()) return
    val mediaBridge = WebMediaBridge()
    ComposeViewport("compose-root") {
        App(mediaBridge = mediaBridge)
    }
}
