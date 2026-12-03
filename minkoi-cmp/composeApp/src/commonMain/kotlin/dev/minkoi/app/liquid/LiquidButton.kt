// Pure port of Kyant0/AndroidLiquidGlass (LiquidButton.kt) — Apache-2.0
// STRICT HYBRID RULE: Uses ONLY AndroidLiquidGlass InteractiveHighlight + tanh glass swell.
// ZERO COUI touch-motion or COUI springs mixed into Liquid Glass components!
package dev.minkoi.app.liquid

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceAtMost
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tanh

enum class LiquidButtonStyle {
    /** Crystal-clear glass directly over vibrant wallpaper (e.g. Zen Mode dock controls). */
    Transparent,

    /** Cohesive frosted liquid glass tuned to MINKOI 5.5 Warm Alabaster Light & Obsidian Dark. */
    Surface,

    /** Accent-tinted jewel glass button (e.g. Play Hero button & active states). */
    Tinted,
}

@Composable
fun LiquidButton(
    onClick: () -> Unit,
    backdrop: Backdrop,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    style: LiquidButtonStyle = LiquidButtonStyle.Surface,
    tint: Color = Color.Unspecified,
    cornerRadius: Dp = Dp.Unspecified,
    minWidth: Dp = 0.dp,
    minHeight: Dp = 40.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
    isInteractive: Boolean = true,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val animationScope = rememberCoroutineScope()
    val interactiveHighlight = remember(animationScope) {
        InteractiveHighlight(animationScope = animationScope)
    }

    val shape: Shape = remember(cornerRadius) {
        if (cornerRadius == Dp.Unspecified) Capsule() else RoundedCornerShape(cornerRadius)
    }

    val resolvedTint: Color = when (style) {
        LiquidButtonStyle.Tinted -> tint
        else -> Color.Unspecified
    }
    val resolvedSurface: Color = when (style) {
        LiquidButtonStyle.Transparent ->
            if (isDark) Color(0x36141822) else Color(0x52FAF7F0)
        LiquidButtonStyle.Surface ->
            if (isDark) Color(0x88181C26) else Color(0xC8F7F4EC) // Warm Alabaster glass in Light Mode
        LiquidButtonStyle.Tinted -> Color.Unspecified
    }

    Row(
        modifier = modifier
            .then(if (enabled) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier)
            .drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                effects = {
                    vibrancy()
                    blur(
                        when (style) {
                            LiquidButtonStyle.Transparent -> 3.5.dp.toPx()
                            LiquidButtonStyle.Surface -> 12.dp.toPx()
                            LiquidButtonStyle.Tinted -> 6.dp.toPx()
                        },
                    )
                    lens(
                        refractionHeight = 10.dp.toPx(),
                        refractionAmount = 18.dp.toPx(),
                    )
                },
                highlight = {
                    Highlight.Default.copy(
                        alpha = when (style) {
                            LiquidButtonStyle.Tinted -> 0.86f
                            LiquidButtonStyle.Transparent -> 0.78f
                            LiquidButtonStyle.Surface -> if (isDark) 0.48f else 0.82f
                        },
                    )
                },
                shadow = {
                    Shadow(
                        radius = if (style == LiquidButtonStyle.Tinted) 12.dp else 6.dp,
                        color = if (style == LiquidButtonStyle.Tinted && resolvedTint.isSpecified) {
                            resolvedTint.copy(alpha = if (isDark) 0.36f else 0.30f)
                        } else {
                            Color.Black.copy(alpha = if (isDark) 0.24f else 0.08f)
                        },
                    )
                },
                layerBlock = if (isInteractive && enabled) {
                    {
                        val width = size.width.coerceAtLeast(1f)
                        val height = size.height.coerceAtLeast(1f)
                        val progress = interactiveHighlight.pressProgress
                        val scale = lerp(1f, 1f + 3.5.dp.toPx() / height, progress)

                        val maxOffset = size.minDimension.coerceAtLeast(1f)
                        val initialDerivative = 0.05f
                        val offset = interactiveHighlight.offset
                        translationX = maxOffset * tanh(initialDerivative * offset.x / maxOffset)
                        translationY = maxOffset * tanh(initialDerivative * offset.y / maxOffset)

                        val maxDragScale = 3.5.dp.toPx() / height
                        val offsetAngle = atan2(offset.y, offset.x)
                        scaleX = scale +
                            maxDragScale * abs(cos(offsetAngle) * offset.x / size.maxDimension.coerceAtLeast(1f)) *
                            (width / height).fastCoerceAtMost(1f)
                        scaleY = scale +
                            maxDragScale * abs(sin(offsetAngle) * offset.y / size.maxDimension.coerceAtLeast(1f)) *
                            (height / width).fastCoerceAtMost(1f)
                    }
                } else null,
                onDrawSurface = {
                    if (resolvedTint.isSpecified) {
                        drawRect(resolvedTint, blendMode = BlendMode.Hue)
                        drawRect(resolvedTint.copy(alpha = 0.82f))
                    }
                    if (resolvedSurface.isSpecified) {
                        drawRect(resolvedSurface)
                    }
                },
            )
            .clickable(
                interactionSource = null,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .then(
                if (isInteractive && enabled) {
                    Modifier
                        .then(interactiveHighlight.modifier)
                        .then(interactiveHighlight.gestureModifier)
                } else Modifier,
            )
            .defaultMinSize(minWidth = minWidth, minHeight = minHeight)
            .padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}
