package dev.minkoi.app.miuix

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import dev.minkoi.app.coui.CouiMaterialBlurDefaults
import dev.minkoi.app.coui.CouiSquircleShape
import dev.minkoi.app.coui.CouiTheme
import dev.minkoi.app.coui.couiMaterialBlur
import top.yukonga.miuix.kmp.layout.SheetMotion
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet

/**
 * Mobile swipe-to-dismiss bottom sheet built on pure Miuix [OverlayBottomSheet]
 * with COUI [CouiMaterialBlurDefaults.dialog] glass, [CouiSquircleShape] (`28.dp`),
 * Miuix's native top drag handle (`—`), and a viewport `maxHeightFraction` guard.
 *
 * Note: Ensure the root app shell uses Miuix `Scaffold` or mounts `MiuixPopupUtils.MiuixPopupHost()`.
 */
@Composable
fun MobileBottomSheet(
    show: Boolean,
    stageBackdrop: Backdrop,
    onDismiss: () -> Unit,
    maxHeightFraction: Float = 0.88f,
    /** `false` keeps the stage fully lit behind the sheet (Visualizer parity, spec Task 7). */
    windowDim: Boolean = true,
    content: @Composable () -> Unit,
) {
    val latestOnDismiss by rememberUpdatedState(onDismiss)
    val colors = CouiTheme.colors
    val dialogStyle = remember(colors.isDark) { CouiMaterialBlurDefaults.dialog(colors.isDark) }
    val sheetShape = remember { CouiSquircleShape(28.dp) }

    val clampedFraction = if (maxHeightFraction.isFinite()) {
        maxHeightFraction.coerceIn(0.25f, 0.96f)
    } else {
        0.88f
    }
    val windowHeightPx = LocalWindowInfo.current.containerSize.height
    val maxHeightModifier = if (windowHeightPx > 0) {
        val maxHeightDp = with(LocalDensity.current) { (windowHeightPx * clampedFraction).toDp() }
        Modifier.heightIn(max = maxHeightDp)
    } else {
        Modifier
    }

    OverlayBottomSheet(
        show = show,
        modifier = Modifier
            .imePadding()
            .then(maxHeightModifier)
            .couiMaterialBlur(
                backdrop = stageBackdrop,
                style = dialogStyle,
                shape = sheetShape,
            )
            .clip(sheetShape),
        backgroundColor = Color.Transparent,
        enableWindowDim = windowDim,
        cornerRadius = 28.dp,
        onDismissRequest = { latestOnDismiss() },
        outsideMargin = DpSize.Zero,
        insideMargin = DpSize.Zero,
        defaultWindowInsetsPadding = false,
        dragHandleColor = colors.labelTertiary.copy(alpha = 0.45f),
        allowDismiss = true,
        enableNestedScroll = true,
        motion = SheetMotion.Glass,
        content = content,
    )
}
