@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package dev.minkoi.app.effects

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableIntStateOf

private object SharedDocumentVisibilityEpoch {
    private val epochState = mutableIntStateOf(0)
    private var subscriberCount = 0
    private var listenerHandle: JsAny? = null

    val epoch: Int
        get() = epochState.intValue

    fun subscribe() {
        if (subscriberCount == 0) {
            listenerHandle = jsRegisterVisibilityEpochListener {
                epochState.intValue += 1
            }
        }
        subscriberCount += 1
    }

    fun unsubscribe() {
        if (subscriberCount <= 0) return
        subscriberCount -= 1
        if (subscriberCount == 0) {
            jsUnregisterVisibilityEpochListener(listenerHandle)
            listenerHandle = null
        }
    }
}

@Composable
actual fun rememberDocumentVisibilityEpoch(): Int {
    DisposableEffect(Unit) {
        SharedDocumentVisibilityEpoch.subscribe()
        onDispose { SharedDocumentVisibilityEpoch.unsubscribe() }
    }
    return SharedDocumentVisibilityEpoch.epoch
}

private fun jsRegisterVisibilityEpochListener(onChange: () -> Unit): JsAny? = js(
    """(() => {
        try {
            if (typeof document === 'undefined' || !document.addEventListener) return null;
            const fn = () => { onChange(); };
            document.addEventListener('visibilitychange', fn);
            return fn;
        } catch (_) { return null; }
    })()""",
)

private fun jsUnregisterVisibilityEpochListener(listener: JsAny?): Unit = js(
    """(() => {
        try {
            if (listener && typeof document !== 'undefined' && document.removeEventListener) {
                document.removeEventListener('visibilitychange', listener);
            }
        } catch (_) {}
    })()""",
)
