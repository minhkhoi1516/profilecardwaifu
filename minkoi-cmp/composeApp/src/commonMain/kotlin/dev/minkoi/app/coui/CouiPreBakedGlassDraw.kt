package dev.minkoi.app.coui

import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import kotlin.math.min

/** Resolved COUI squircle geometry used by the single-pass GPU glass shader. */
internal data class CouiSquircleGlassGeometry(
    val radiusPx: Float,
    val exponent: Float,
)

/**
 * Maps a [CouiSquircleShape] to its superellipse parameters (same corner radius, smoothing and
 * exponent as [CouiSquircleShape.createOutline]). Returns `null` for shapes the shader does not
 * reproduce exactly (non-squircle shapes or the soft-capsule contour), so those keep the original
 * path-based glass drawing.
 */
internal fun resolveCouiSquircleGlassGeometry(
    shape: Shape,
    widthPx: Float,
    heightPx: Float,
    densityPx: Float,
): CouiSquircleGlassGeometry? {
    val squircle = shape as? CouiSquircleShape ?: return null
    if (!(widthPx > 0f) || !(heightPx > 0f)) return null
    val halfMin = min(widthPx, heightPx) * 0.5f
    val rawRadius = when {
        squircle.cornerRadius == Dp.Unspecified -> 0f
        squircle.cornerRadius >= CouiSquircleDefaults.FullRadius -> halfMin
        else -> (squircle.cornerRadius.value * densityPx).let {
            if (it.isFinite()) it.coerceAtLeast(0f) else 0f
        }
    }
    val radiusPx = rawRadius.coerceIn(0f, halfMin)
    val clampedSmoothing = SuperellipseCorner.clampSmoothing(squircle.smoothing)
    val fullyRounded = radiusPx >= halfMin - 0.01f
    if (fullyRounded && clampedSmoothing > 0f &&
        clampedSmoothing <= CouiSquircleDefaults.CapsuleWeight &&
        halfMin >= SoftCapsule.MIN_RADIUS_PX
    ) {
        // `SoftCapsule` uses a different contour; keep the exact path fallback for it.
        return null
    }
    val exponent = SuperellipseCorner.resolveWeight(clampedSmoothing, fullyRounded)
    if (!exponent.isFinite() || exponent < 2f) return null
    return CouiSquircleGlassGeometry(radiusPx = radiusPx, exponent = exponent)
}

/**
 * Single-pass GPU glass for the pre-baked `Smooth` COUI material. Draws the squircle backdrop,
 * surface tint, sheen, top crest and rim stroke directly in one shader from the exact superellipse
 * SDF, so no per-frame software A8 path masks are rasterized or uploaded.
 *
 * Returns `true` when the GPU pass handled the glass; `false` tells the caller to use the original
 * path-based drawing (also used when the shader is unavailable).
 */
internal expect fun drawCouiPreBakedSquircleGlass(
    canvas: Canvas,
    widthPx: Float,
    heightPx: Float,
    radiusPx: Float,
    exponent: Float,
    rimHalfWidthPx: Float,
    crestBandTopPx: Float,
    crestBandBottomPx: Float,
    rootLeft: Float,
    rootTop: Float,
    viewportWidthPx: Int,
    viewportHeightPx: Int,
    bitmap: ImageBitmap,
    tint: Color,
    sheenColor: Color,
    crestColor: Color,
    rimColor: Color,
): Boolean
