@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package dev.minkoi.app.bridge

private fun jsNotifyAppMounted(): Unit =
    js("{ if (typeof window.__MINKOI_ON_APP_MOUNTED__ === 'function') { window.__MINKOI_ON_APP_MOUNTED__(); } }")

object BootBridge {
    fun notifyAppMounted() {
        jsNotifyAppMounted()
    }
}
