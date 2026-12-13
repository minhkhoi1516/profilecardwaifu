package dev.minkoi.app.miuix

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * Single-active overlay identifier shared across desktop anchored popovers
 * and mobile bottom sheets.
 */
enum class MinkoiOverlayId {
    None,
    More,
    Sleep,
    Eq,
    Playlist,
    Visualizer,
    Lyrics,
}

/**
 * Trigger or stage bounding box in root overlay coordinates (pixels).
 */
@Immutable
data class AnchorBoundsPx(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = (right - left).coerceAtLeast(0f)
    val height: Float get() = (bottom - top).coerceAtLeast(0f)
    val centerX: Float get() = (left + right) * 0.5f
    val centerY: Float get() = (top + bottom) * 0.5f
}

/**
 * Coordinates overlay visibility and anchor bounds so at most one overlay
 * (`More`, `Sleep`, `Eq`, `Playlist`, `Visualizer`, `Lyrics`) is open at a time.
 */
@Stable
class OverlayCoordinator {
    var active: MinkoiOverlayId by mutableStateOf(MinkoiOverlayId.None)
        private set

    private val anchors = mutableStateMapOf<String, AnchorBoundsPx>()
    private val desktopPopupBounds = mutableMapOf<MinkoiOverlayId, AnchorBoundsPx>()

    fun open(id: MinkoiOverlayId) {
        if (active == id) return
        desktopPopupBounds.remove(active)
        active = id
    }

    fun toggle(id: MinkoiOverlayId) {
        open(if (id == MinkoiOverlayId.None || active == id) {
            MinkoiOverlayId.None
        } else {
            id
        })
    }

    fun closeAll() {
        open(MinkoiOverlayId.None)
    }

    fun close(id: MinkoiOverlayId) {
        if (active == id) closeAll()
    }

    fun isOpen(id: MinkoiOverlayId): Boolean =
        id != MinkoiOverlayId.None && active == id

    fun registerAnchor(key: String, bounds: AnchorBoundsPx) {
        if (anchors[key] != bounds) {
            anchors[key] = bounds
        }
    }

    fun anchor(key: String): AnchorBoundsPx? = anchors[key]

    fun updateDesktopPopupBounds(id: MinkoiOverlayId, bounds: AnchorBoundsPx) {
        if (active == id) desktopPopupBounds[id] = bounds
    }

    fun desktopPopupBounds(id: MinkoiOverlayId): AnchorBoundsPx? = desktopPopupBounds[id]
}

@Composable
fun rememberOverlayCoordinator(): OverlayCoordinator = remember { OverlayCoordinator() }
