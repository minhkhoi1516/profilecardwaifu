package dev.minkoi.app.coui

import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import kotlin.math.max
import kotlin.math.min

/**
 * Resolved COUI squircle geometry used by the single-pass GPU glass shader.
 *
 * When [capsuleMix] is greater than zero the outline is the `SoftCapsule` contour
 * ([capsuleHalfLongPx] / [capsuleHalfShortPx] / [capsuleMix], long axis vertical when
 * [capsuleVertical]); otherwise it is the superellipse ([radiusPx], [exponent]).
 */
internal data class CouiSquircleGlassGeometry(
    val radiusPx: Float,
    val exponent: Float,
    val capsuleHalfLongPx: Float = 0f,
    val capsuleHalfShortPx: Float = 0f,
    val capsuleMix: Float = 0f,
    val capsuleVertical: Boolean = false,
) {
    val isSoftCapsule: Boolean get() = capsuleMix > 0f
}

/**
 * Maps a [CouiSquircleShape] to its contour parameters (same corner radius, smoothing, exponent
 * and `SoftCapsule` mix as [CouiSquircleShape.createOutline]). Returns `null` for shapes the
 * shader does not reproduce exactly (non-squircle shapes or degenerate sizes), so those keep the
 * original path-based glass drawing.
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
    val exponent = SuperellipseCorner.resolveWeight(clampedSmoothing, fullyRounded)
    if (fullyRounded && clampedSmoothing > 0f &&
        clampedSmoothing <= CouiSquircleDefaults.CapsuleWeight &&
        halfMin >= SoftCapsule.MIN_RADIUS_PX
    ) {
        // Same `SoftCapsule` contour and mix the path outline uses; the shader evaluates its
        // implicit zero-set directly (no A8 path mask).
        val capsuleMix =
            if (clampedSmoothing >= CouiSquircleDefaults.Weight) 1f
            else (clampedSmoothing / CouiSquircleDefaults.Weight).coerceIn(0f, 1f)
        return CouiSquircleGlassGeometry(
            radiusPx = radiusPx,
            exponent = exponent,
            capsuleHalfLongPx = max(widthPx, heightPx) * 0.5f,
            capsuleHalfShortPx = halfMin,
            capsuleMix = capsuleMix,
            capsuleVertical = heightPx > widthPx,
        )
    }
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
    capsuleHalfLongPx: Float,
    capsuleHalfShortPx: Float,
    capsuleMix: Float,
    capsuleVertical: Boolean,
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
