import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import dev.minkoi.app.App
import dev.minkoi.app.bridge.WebMediaBridge

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    val mediaBridge = WebMediaBridge()
    ComposeViewport("compose-root") {
        LaunchedEffect(Unit) {
            mediaBridge.notifyAppMounted()
        }
        App(mediaBridge = mediaBridge)
    }
}
