// Ported from suqi8/coui (Button.kt + IconButton.kt + COUIMaterialEffect) — Apache-2.0
package dev.minkoi.app.coui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.minkoi.app.liquid.InteractiveHighlight
import kotlinx.coroutines.flow.collectLatest

enum class CouiButtonVariant {
    Primary,
    Secondary,
    Ghost,
}

/**
 * Authentic COUI 17 capsule/squircle button:
 * - G2 squircle or soft capsule shape.
 * - Full `couiTouchMotion` (area-resolved press scale + rubber-band drag + Jelly/Candy bounce).
 * - Smooth COUI hover & press tint layers (`stiffness = 438.65f, dampingRatio = 1f`).
 * - Always applies `PointerIcon.Hand` when enabled.
 */
@Composable
fun CouiButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: CouiButtonVariant = CouiButtonVariant.Secondary,
    shape: Shape = CouiSquircleShape(14.dp),
    enabled: Boolean = true,
    borderColor: Color = Color.Unspecified,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
    onHaptic: (() -> Unit)? = null,
    movingHighlight: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = CouiTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val touchMotion = remember { CouiTouchMotionState() }
    val isPressed = interactionSource.collectIsPressedAsState()
    val isHovered = interactionSource.collectIsHoveredAsState()

    val pressAlpha = remember { Animatable(0f) }
    val hoverAlpha = remember { Animatable(0f) }
    val maskSpring = remember { spring<Float>(dampingRatio = 1f, stiffness = 438.65f) }
    val highlight = if (enabled && movingHighlight) {
        val scope = rememberCoroutineScope()
        remember(scope) { InteractiveHighlight(scope) }
    } else {
        null
    }

    LaunchedEffect(enabled, touchMotion, isPressed) {
        snapshotFlow { enabled && (touchMotion.touching || isPressed.value) }.collectLatest { pressed ->
            val target = if (pressed) 1f else 0f
            if (pressAlpha.value != target) pressAlpha.animateTo(target, maskSpring)
        }
    }
    LaunchedEffect(enabled, isHovered) {
        snapshotFlow { enabled && isHovered.value }.collectLatest { hovered ->
            val target = if (hovered) 1f else 0f
            if (hoverAlpha.value != target) hoverAlpha.animateTo(target, maskSpring)
        }
    }

    val bgBrush: Brush? = when (variant) {
        CouiButtonVariant.Primary -> Brush.linearGradient(listOf(colors.primary, colors.primarySecondary))
        else -> null
    }
    val bgColor: Color = when (variant) {
        CouiButtonVariant.Primary -> Color.Transparent
        CouiButtonVariant.Secondary -> colors.secondaryButton
        CouiButtonVariant.Ghost -> Color.Transparent
    }
    val resolvedBorder: Color = if (borderColor != Color.Unspecified) {
        borderColor
    } else {
        when (variant) {
            CouiButtonVariant.Primary -> Color.White.copy(alpha = if (colors.isDark) 0.28f else 0.48f)
            CouiButtonVariant.Secondary -> colors.divider
            CouiButtonVariant.Ghost -> Color.Transparent
        }
    }

    Box(
        modifier = modifier
            .then(if (enabled) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier)
            .then(highlight?.gestureModifier ?: Modifier)
            .semantics { role = Role.Button }
            .couiTouchMotion(
                interactionSource = interactionSource,
                enabled = enabled,
                state = touchMotion,
                sharedPressed = isPressed,
                onHaptic = onHaptic,
            )
            .clip(shape)
            .then(if (bgBrush != null) Modifier.background(bgBrush, shape) else Modifier.background(bgColor, shape))
            .then(if (resolvedBorder.alpha > 0f) Modifier.border(1.dp, resolvedBorder, shape) else Modifier)
            .then(highlight?.drawModifier ?: Modifier)
            .drawBehind {
                val h = hoverAlpha.value
                if (h > 0f) drawRect(colors.hover, alpha = h.coerceIn(0f, 1f))
                val p = pressAlpha.value
                if (p > 0f) drawRect(colors.press, alpha = p.coerceIn(0f, 1f))
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier.padding(contentPadding),
            horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

/**
 * Circular / squircle COUI Icon Button with tactile Jelly press bounce.
 */
@Composable
fun CouiIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    variant: CouiButtonVariant = CouiButtonVariant.Secondary,
    cornerRadius: Dp = CouiSquircleDefaults.FullRadius,
    enabled: Boolean = true,
    borderColor: Color = Color.Unspecified,
    onHaptic: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val isCapsule = cornerRadius >= CouiSquircleDefaults.FullRadius
    val shape = remember(cornerRadius, isCapsule) {
        CouiSquircleShape(
            cornerRadius = cornerRadius,
            smoothing = if (isCapsule) CouiSquircleDefaults.CapsuleWeight else CouiSquircleDefaults.Weight,
        )
    }
    CouiButton(
        onClick = onClick,
        modifier = modifier.size(size),
        variant = variant,
        shape = shape,
        enabled = enabled,
        borderColor = borderColor,
        contentPadding = PaddingValues(0.dp),
        onHaptic = onHaptic,
        content = content,
    )
}
