@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package dev.minkoi.app.bridge

import dev.minkoi.app.physics.MotionProfile
import dev.minkoi.app.theme.RenderMode

private fun jsReadRenderMode(): String =
    js("((window.__MINKOI_BOOT_CONFIG__ && window.__MINKOI_BOOT_CONFIG__.renderMode) || 'glass')")

private fun jsReadMotionProfile(): String =
    js("((window.__MINKOI_BOOT_CONFIG__ && window.__MINKOI_BOOT_CONFIG__.motionProfile) || 'miuix')")

private fun jsReadPowHashPreview(): String =
    js("((window.__MINKOI_BOOT_TOKEN__ && window.__MINKOI_BOOT_TOKEN__.hash) ? window.__MINKOI_BOOT_TOKEN__.hash.slice(0, 16) : 'verified-local')")

private fun jsPersistRenderMode(mode: String): Unit =
    js("{ try { window.localStorage.setItem('minkoi_render_mode', mode); } catch (e) {} document.documentElement.dataset.renderMode = mode; if (window.__MINKOI_BOOT_CONFIG__) { window.__MINKOI_BOOT_CONFIG__.renderMode = mode; } }")

private fun jsPersistMotionProfile(profile: String): Unit =
    js("{ try { window.localStorage.setItem('minkoi_motion_profile', profile); } catch (e) {} document.documentElement.dataset.motionProfile = profile; if (window.__MINKOI_BOOT_CONFIG__) { window.__MINKOI_BOOT_CONFIG__.motionProfile = profile; } }")

private fun jsNotifyAppMounted(): Unit =
    js("{ if (typeof window.__MINKOI_ON_APP_MOUNTED__ === 'function') { window.__MINKOI_ON_APP_MOUNTED__(); } }")

object BootBridge {
    fun readRenderMode(): RenderMode = RenderMode.fromId(jsReadRenderMode())

    fun readMotionProfile(): MotionProfile = MotionProfile.fromId(jsReadMotionProfile())

    fun readPowHashPreview(): String = jsReadPowHashPreview()

    fun persistRenderMode(mode: RenderMode) {
        jsPersistRenderMode(mode.id)
    }

    fun persistMotionProfile(profile: MotionProfile) {
        jsPersistMotionProfile(profile.id)
    }

    fun notifyAppMounted() {
        jsNotifyAppMounted()
    }
}
