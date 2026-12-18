@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package dev.minkoi.app.bridge

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorSpace
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skiko.InternalSkikoApi
import org.jetbrains.skiko.wasm.awaitSkiko
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

// The worker reuses the versioned application bundle, but never mounts Compose,
// opens audio, or creates a GL context. Only the compressed request is cloned.
@OptIn(InternalSkikoApi::class)
internal fun startWallpaperWorker(): Boolean {
    if (!isDecoder()) return false
    installDecoder(awaitSkiko) { module, bytes, length, limit ->
        val input = WebMediaBridge.FetchedBuffer(bytes, length)
        val bitmap = if (limit <= WebMediaBridge.CODEC_SCALE_LIMIT) {
            input.decode(module, limit, scaleWebp = true)
        } else {
            // Keep the original full-resolution / Mitchell sampling and pixel order.
            WebMediaBridge.decodeCapped(input.toByteArray(), limit)?.asSkiaBitmap()
        } ?: return@installDecoder null
        try {
            val info = bitmap.imageInfo.colorInfo
            val space = info.colorSpace
            if (info.colorType != ColorType.RGBA_8888 && info.colorType != ColorType.BGRA_8888) return@installDecoder null
            if (info.alphaType != ColorAlphaType.PREMUL && info.alphaType != ColorAlphaType.OPAQUE) return@installDecoder null
            // Fall back to local decoding for images with a custom color profile.
            if (space != null && !space.isSRGB) return@installDecoder null
            val map = bitmap.peekPixels() ?: return@installDecoder null
            try {
                if (map.rowBytes != bitmap.width * 4) return@installDecoder null
                copyRaster(
                    module, map.addr, bitmap.width, bitmap.height, space != null,
                    info.colorType == ColorType.RGBA_8888, info.alphaType == ColorAlphaType.OPAQUE,
                )
            } finally {
                map.close()
            }
        } finally {
            bitmap.close()
        }
    }
    return true
}

private fun isDecoder(): Boolean = js(
    "typeof document === 'undefined' && typeof self !== 'undefined' && self.name === 'minkoi-wallpaper'",
)

private fun installDecoder(
    ready: JsAny,
    decode: (JsAny, JsAny, Int, Int) -> JsAny?,
): Unit = js(
    """(() => {
        ready.then(module => {
            self.onmessage = ({data}) => {
                try {
                    const result = decode(module, data.bytes, data.bytes.length, data.limit);
                    self.postMessage(result, result ? [result.pixels.buffer] : []);
                } catch (_) { self.postMessage(null); }
            };
            self.postMessage('ready');
        }, () => self.postMessage(null));
    })()""",
)

private fun copyRaster(
    module: JsAny, addr: Int, width: Int, height: Int, srgb: Boolean, rgba: Boolean, opaque: Boolean,
): JsAny? = js(
    """(() => {
        const memory = module.wasmExports?.memory?.buffer;
        if (!addr || !memory) return null;
        const pixels = new Uint8Array(memory, addr >>> 0, width * height * 4).slice();
        return {pixels, width, height, srgb, rgba, opaque};
    })()""",
)

private external interface Raster : JsAny {
    val pixels: JsAny
    val width: Int
    val height: Int
    val srgb: Boolean
    val rgba: Boolean
    val opaque: Boolean
}

private external interface DecoderHost : JsAny {
    fun start()
    fun request(bytes: JsAny, limit: Int, done: (Raster?) -> Unit)
}

/** Serialized by the bridge's decode lock, including handoff from hover to click. */
internal class WallpaperWorker {
    private val state = workerState(WebMediaBridge.CODEC_SCALE_LIMIT)

    fun start() = state.start()

    suspend fun decode(module: JsAny, bytes: JsAny, limit: Int): ImageBitmap? {
        // Once dispatched, finish this one raster even if the original caller
        // leaves. A new caller for the same key can then take it from the LRU.
        val result = suspendCoroutine<Raster?> { cont ->
            state.request(bytes, limit) { cont.resume(it) }
        } ?: return null
        val w = result.width
        val h = result.height
        if (w !in 1..limit || h !in 1..limit) return null
        val bitmap = Bitmap()
        var transferred = false
        try {
            val space = if (result.srgb) ColorSpace.sRGB else null
            val format = if (result.rgba) ColorType.RGBA_8888 else ColorType.BGRA_8888
            val alpha = if (result.opaque) ColorAlphaType.OPAQUE else ColorAlphaType.PREMUL
            if (!bitmap.allocPixels(ImageInfo(w, h, format, alpha, space))) return null
            val map = bitmap.peekPixels() ?: return null
            try {
                if (map.rowBytes != w * 4 || !jsCopyToSkiko(module, result.pixels, map.addr, w * h * 4)) return null
            } finally {
                map.close()
            }
            return bitmap.setImmutable().asComposeImageBitmap().also { transferred = true }
        } finally {
            if (!transferred) bitmap.close()
        }
    }
}

private fun workerState(codecScaleLimit: Int): DecoderHost = js(
    """(() => {
        let worker, timer, pending, ready = false, disabled = false, warming = false;
        const stop = () => {
            clearTimeout(timer);
            if (worker) {
                worker.onmessage = worker.onerror = worker.onmessageerror = null;
                worker.terminate();
                worker = null;
            }
            ready = false;
            warming = false;
        };
        const fail = () => {
            stop();
            disabled = true;
            const job = pending;
            pending = null;
            if (job) job.done(null);
        };
        const send = () => {
            clearTimeout(timer);
            const {bytes, limit} = pending;
            // A full source decode plus Mitchell resampling can exceed the
            // codec-only watchdog. Avoid decoding it twice on a busy device.
            timer = setTimeout(fail, limit > codecScaleLimit ? 15000 : 6000);
            try { worker.postMessage({bytes, limit}); } catch (_) { fail(); }
        };
        const start = () => {
            if (disabled || worker) return;
            const url = document.getElementById('app-bundle')?.href;
            if (!url || typeof Worker !== 'function') return fail();
            try {
                worker = new Worker(url, {name: 'minkoi-wallpaper'});
                // A slow cold boot need not disable background decoding for the
                // whole visit. Release the current job before resuming Kotlin:
                // the decode lock may immediately hand us another request.
                timer = setTimeout(() => {
                    warming = true;
                    timer = setTimeout(fail, 7000);
                    const job = pending;
                    pending = null;
                    if (job) job.done(null);
                }, 3000);
                worker.onerror = worker.onmessageerror = fail;
                worker.onmessage = ({data}) => {
                    if (!data) return fail();
                    clearTimeout(timer);
                    if (data === 'ready') {
                        ready = true;
                        warming = false;
                        if (pending) return send();
                        timer = setTimeout(stop, 30000);
                        return;
                    }
                    const job = pending;
                    pending = null;
                    timer = setTimeout(stop, 30000);
                    job.done(data);
                };
            } catch (_) { fail(); }
        };
        return {start, request(bytes, limit, done) {
            start();
            if (disabled || warming) return done(null);
            pending = {bytes, limit, done};
            if (ready) send();
        }};
    })()""",
)
