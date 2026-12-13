package dev.minkoi.app.ui.mobile

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import dev.minkoi.app.miuix.MinkoiOverlayId
import dev.minkoi.app.miuix.MobileBottomSheet
import dev.minkoi.app.miuix.OverlayCoordinator
import dev.minkoi.app.ui.desktop.EqMenuContent
import dev.minkoi.app.ui.desktop.LyricsMenuContent
import dev.minkoi.app.ui.desktop.MoreMenuContent
import dev.minkoi.app.ui.desktop.PlaylistMenuContent
import dev.minkoi.app.ui.desktop.SleepMenuContent
import dev.minkoi.app.ui.desktop.VisualizerMenuContent
import dev.minkoi.app.ui.shared.MinkoiUiActions
import dev.minkoi.app.ui.shared.MinkoiUiState

/**
 * Dedicated Mobile Overlay Host (`< 861dp`):
 * Mounts all 6 menus EXCLUSIVELY via pure Miuix [MobileBottomSheet] (`OverlayBottomSheet`
 * with swipe handle `—`), reusing the 6 shared content composables from `DesktopPopovers.kt`
 * with zero code duplication.
 *
 * Visualizer sheet enforces compact `maxHeightFraction = 0.56f` so the dancing Avatar artwork
 * remains clearly visible above the sheet (matching MINKOI 5.5 `js/visualizer-menu.js:79`).
 */
@Composable
fun MobileSheetHost(
    state: MinkoiUiState,
    actions: MinkoiUiActions,
    overlayCoordinator: OverlayCoordinator,
    stageBackdrop: Backdrop,
    livePlaybackMs: () -> Long,
) {
    val sheetContentModifier = Modifier
        .fillMaxWidth()
        .padding(bottom = 12.dp)

    // 1. More Options Sheet
    MobileBottomSheet(
        show = overlayCoordinator.isOpen(MinkoiOverlayId.More),
        stageBackdrop = stageBackdrop,
        onDismiss = { overlayCoordinator.close(MinkoiOverlayId.More) },
        maxHeightFraction = 0.72f,
    ) {
        MoreMenuContent(
            state = state,
            actions = actions,
            onDismiss = { overlayCoordinator.close(MinkoiOverlayId.More) },
            showHeader = true,
            modifier = sheetContentModifier,
        )
    }

    // 2. Sleep Timer Sheet
    MobileBottomSheet(
        show = overlayCoordinator.isOpen(MinkoiOverlayId.Sleep),
        stageBackdrop = stageBackdrop,
        onDismiss = { overlayCoordinator.close(MinkoiOverlayId.Sleep) },
        maxHeightFraction = 0.76f,
    ) {
        SleepMenuContent(
            state = state,
            actions = actions,
            onDismiss = { overlayCoordinator.close(MinkoiOverlayId.Sleep) },
            modifier = sheetContentModifier,
        )
    }

    // 3. Studio 5-Band Equalizer & Crossfade Sheet
    MobileBottomSheet(
        show = overlayCoordinator.isOpen(MinkoiOverlayId.Eq),
        stageBackdrop = stageBackdrop,
        onDismiss = { overlayCoordinator.close(MinkoiOverlayId.Eq) },
        maxHeightFraction = 0.86f,
    ) {
        EqMenuContent(
            state = state,
            actions = actions,
            stageBackdrop = stageBackdrop,
            onDismiss = { overlayCoordinator.close(MinkoiOverlayId.Eq) },
            modifier = sheetContentModifier,
        )
    }

    // 4. Playlist & Live Search Sheet — legacy caps `.playlist-items-scroll` at 55dvh
    MobileBottomSheet(
        show = overlayCoordinator.isOpen(MinkoiOverlayId.Playlist),
        stageBackdrop = stageBackdrop,
        onDismiss = { overlayCoordinator.close(MinkoiOverlayId.Playlist) },
        maxHeightFraction = 0.60f,
    ) {
        PlaylistMenuContent(
            state = state,
            actions = actions,
            onDismiss = { overlayCoordinator.close(MinkoiOverlayId.Playlist) },
            modifier = sheetContentModifier,
        )
    }

    // 5. Soundstage Visualizer Sheet — compact 0.56f cap + NO window dim so the live Avatar
    // stays fully lit behind the sheet (matching MINKOI 5.5 visualizer-menu behaviour).
    MobileBottomSheet(
        show = overlayCoordinator.isOpen(MinkoiOverlayId.Visualizer),
        stageBackdrop = stageBackdrop,
        onDismiss = { overlayCoordinator.close(MinkoiOverlayId.Visualizer) },
        maxHeightFraction = 0.56f,
        windowDim = false,
    ) {
        VisualizerMenuContent(
            state = state,
            actions = actions,
            stageBackdrop = stageBackdrop,
            onDismiss = { overlayCoordinator.close(MinkoiOverlayId.Visualizer) },
            modifier = sheetContentModifier,
        )
    }

    // 6. Lyrics V2 + Diagnostics/Import Editor Sheet
    MobileBottomSheet(
        show = overlayCoordinator.isOpen(MinkoiOverlayId.Lyrics),
        stageBackdrop = stageBackdrop,
        onDismiss = { overlayCoordinator.close(MinkoiOverlayId.Lyrics) },
        maxHeightFraction = 0.86f,
    ) {
        LyricsMenuContent(
            state = state,
            actions = actions,
            stageBackdrop = stageBackdrop,
            livePlaybackMs = livePlaybackMs,
            onDismiss = { overlayCoordinator.close(MinkoiOverlayId.Lyrics) },
            modifier = sheetContentModifier,
        )
    }
}
