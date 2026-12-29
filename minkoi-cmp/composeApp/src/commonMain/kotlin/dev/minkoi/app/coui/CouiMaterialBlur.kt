// Ported from suqi8/coui (coui-blur/MaterialBlur.kt) running natively on io.github.kyant0:backdrop (Skiko)
// Tuned 1-to-1 to MINKOI 5.5 Warm Editorial Alabaster Light & Obsidian Aether Dark glass lighting (`css/materials.css`)
package dev.minkoi.app.coui

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.runtimeShaderEffect
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class CouiMaterialBlendMode {
    Overlay,
    ColorDodge,
    GlowOverlay,
    GlowColorDodge,
}

@Immutable
data class CouiMaterialBlurStyle(
    val blurRadiusPx: Float,
    val mixColor: Color,
    val blendColor: Color,
    val blendMode: CouiMaterialBlendMode,
    val surfaceTint: Color,
    val rimColor: Color,
    val topCrestColor: Color = Color.Transparent,
    val diagonalSheenColor: Color = Color.Transparent,
)

/**
 * COUI glass roles in the MINKOI 5.5 alabaster and obsidian palettes.
 * Broad surfaces use shorter blur so wallpaper detail still reads through the tint.
 */
object CouiMaterialBlurDefaults {
    private const val KAWASE_MAX_PASSES = 4
    private const val KAWASE_PASS_VARIANCE = 0.8f
    private const val BLUR_RADIUS_TO_SIGMA = 0.45f
    private const val MAX_BLUR_DP = 150f

    /** `.is-scrolled` header rim sharpening (+~6%), applied without touching the blur FBO input. */
    private const val SCROLLED_RIM_ALPHA_BOOST = 0.06f

    fun header(isDark: Boolean, isScrolled: Boolean = false): CouiMaterialBlurStyle {
        val base = if (isDark) HeaderDark else HeaderLight
        if (!isScrolled) return base
        return base.copy(rimColor = base.rimColor.copy(alpha = (base.rimColor.alpha + SCROLLED_RIM_ALPHA_BOOST).coerceAtMost(1f)))
    }

    fun card(isDark: Boolean): CouiMaterialBlurStyle = if (isDark) CardDark else CardLight
    fun dialog(isDark: Boolean): CouiMaterialBlurStyle = if (isDark) DialogDark else DialogLight
    fun clock(isDark: Boolean): CouiMaterialBlurStyle = if (isDark) ClockDark else ClockLight

    /** Translucent COUI blur pill used by the Zen top exit hint (Spec §3). */
    fun zenHint(isDark: Boolean): CouiMaterialBlurStyle = if (isDark) ZenHintDark else ZenHintLight

    /** Zen hint label ink: snow on obsidian, deep ink on alabaster. */
    fun zenHintTextColor(isDark: Boolean): Color =
        if (isDark) Color(0xFFF3F5FA) else Color(0xFF1F242C)

    private val HeaderLight = CouiMaterialBlurStyle(
        blurRadiusPx = 9f,
        mixColor = Color(0x3CF5F2EA),
        blendColor = Color(0x14EBE6DA),
        blendMode = CouiMaterialBlendMode.ColorDodge,
        surfaceTint = Color(0x60F5F2EA),
        rimColor = Color(0x2132302B),
        topCrestColor = Color(0x54FFFFFF),
    )

    private val HeaderDark = CouiMaterialBlurStyle(
        blurRadiusPx = 9f,
        mixColor = Color(0x24141822),
        blendColor = Color(0x1410141C),
        blendMode = CouiMaterialBlendMode.Overlay,
        surfaceTint = Color(0x63151922),
        rimColor = Color(0x1FFFFFFF),
        topCrestColor = Color(0x32FFFFFF),
    )

    private val ClockLight = HeaderLight.copy(
        blurRadiusPx = 6f,
        surfaceTint = Color(0xABF5F2EA),
        topCrestColor = Color.Transparent,
    )

    private val ClockDark = HeaderDark.copy(
        blurRadiusPx = 6f,
        surfaceTint = Color(0xA4151922),
        topCrestColor = Color.Transparent,
    )

    private val CardLight = CouiMaterialBlurStyle(
        blurRadiusPx = 16f,
        mixColor = Color(0x40F5F2EA),         // Luminous warm alabaster frosted glass (25%)
        blendColor = Color(0x16EBE6DA),
        blendMode = CouiMaterialBlendMode.ColorDodge,
        surfaceTint = Color(0x8DF5F2EA),
        rimColor = Color(0x2132302B),         // --color-border
        topCrestColor = Color(0x5CFFFFFF),
    )

    private val CardDark = CouiMaterialBlurStyle(
        blurRadiusPx = 16f,
        mixColor = Color(0x24141822),         // Luminous obsidian crystal glass (14%)
        blendColor = Color(0x2A10141C),
        blendMode = CouiMaterialBlendMode.Overlay,
        surfaceTint = Color(0x8E151922),
        rimColor = Color(0x1FFFFFFF),         // --color-border (12%)
        topCrestColor = Color(0x38FFFFFF),
    )

    private val DialogLight = CouiMaterialBlurStyle(
        blurRadiusPx = 116f,
        mixColor = Color(0x52F8F5ED),
        blendColor = Color(0x1EECE8DF),
        blendMode = CouiMaterialBlendMode.ColorDodge,
        surfaceTint = Color(0xA6F8F5ED),
        rimColor = Color(0x2E32302B),
        topCrestColor = Color(0xDEFFFFFF),
        diagonalSheenColor = Color(0x38FFFFFF),
    )

    private val DialogDark = CouiMaterialBlurStyle(
        blurRadiusPx = 116f,
        mixColor = Color(0x34191E28),
        blendColor = Color(0x36121620),
        blendMode = CouiMaterialBlendMode.Overlay,
        surfaceTint = Color(0x8A181C26),
        rimColor = Color(0x2EFFFFFF),
        topCrestColor = Color(0x5EFFFFFF),
        diagonalSheenColor = Color(0x14FFFFFF),
    )

    private val ZenHintDark = CouiMaterialBlurStyle(
        blurRadiusPx = 8f,
        mixColor = Color(0x2010141E),
        blendColor = Color(0x1E0D111A),
        blendMode = CouiMaterialBlendMode.Overlay,
        surfaceTint = Color(0x9D10141E),
        rimColor = Color(0x24FFFFFF),
        topCrestColor = Color(0x38FFFFFF),
    )

    private val ZenHintLight = CouiMaterialBlurStyle(
        blurRadiusPx = 8f,
        mixColor = Color(0x30F5F2EA),
        blendColor = Color(0x12EBE6DA),
        blendMode = CouiMaterialBlendMode.ColorDodge,
        surfaceTint = Color(0x98F5F2EA),
        rimColor = Color(0x2632302B),
        topCrestColor = Color(0x50FFFFFF),
    )

    fun kawaseToBlurRadiusPx(radiusPx: Float, density: Float): Float {
        if (radiusPx <= 0f) return 0f
        val tmpRadius = radiusPx / 2f
        val passes = ceil(tmpRadius).toInt().coerceIn(1, KAWASE_MAX_PASSES)
        val step = tmpRadius / passes
        var offsetSquares = 1f
        for (i in 1 until passes) offsetSquares += (i * i).toFloat()
        val sigma = step * sqrt(KAWASE_PASS_VARIANCE * offsetSquares)
        return (sigma / BLUR_RADIUS_TO_SIGMA).coerceIn(0f, MAX_BLUR_DP * density)
    }
}

internal class CouiGeometryCache<V>(private val maxEntries: Int = 16) {
    class Entry<V>(
        val width: Float,
        val height: Float,
        val radiusPx: Float,
        val smoothing: Float,
        val value: V,
    ) {
        fun matches(w: Float, h: Float, r: Float, s: Float): Boolean =
            width == w && height == h && radiusPx == r && smoothing == s
    }

    private val entries = ArrayList<Entry<V>>(maxEntries)

    inline fun getOrCreate(
        width: Float,
        height: Float,
        radiusPx: Float,
        smoothing: Float,
        build: () -> V,
    ): Entry<V> {
        for (i in entries.lastIndex downTo 0) {
            val candidate = entries[i]
            if (candidate.matches(width, height, radiusPx, smoothing)) {
                if (i != entries.lastIndex) {
                    entries.removeAt(i)
                    entries.add(candidate)
                }
                return candidate
            }
        }
        val created = Entry(
            width = width,
            height = height,
            radiusPx = radiusPx,
            smoothing = smoothing,
            value = build(),
        )
        if (entries.size >= maxEntries) {
            entries.removeAt(0)
        }
        entries.add(created)
        return created
    }
}

private object CouiRimPathCache {
    private val cache = CouiGeometryCache<Path>(maxEntries = 16)

    fun getOrCreate(width: Float, height: Float, radiusPx: Float, smoothing: Float): CouiGeometryCache.Entry<Path> =
        cache.getOrCreate(width, height, radiusPx, smoothing) {
            Path().apply { addCouiSquircleRect(width, height, radiusPx, smoothing) }
        }
}

/** One keyed pair of cached COUI glass gradients (diagonal sheen + top specular crest). */
internal class CouiCachedBrushes(val sheen: Brush, val crest: Brush?)

/**
 * Keyed LRU cache for the diagonal sheen / top crest gradients so the draw phase allocates
 * ZERO `Brush` / `Shader` objects per frame (matching `CouiGeometryCache`).
 */
internal object CouiBrushCache {
    private const val MAX_ENTRIES = 16

    private data class Key(
        val width: Float,
        val height: Float,
        val sheenArgb: Long,
        val crestArgb: Long,
    )

    private val entries = LinkedHashMap<Key, CouiCachedBrushes>(MAX_ENTRIES)

    fun getOrCreate(
        width: Float,
        height: Float,
        sheenColor: Color,
        crestColor: Color,
    ): CouiCachedBrushes {
        val key = Key(
            width = width,
            height = height,
            sheenArgb = sheenColor.value.toLong(),
            crestArgb = crestColor.value.toLong(),
        )
        entries[key]?.let { cached ->
            // Refresh recency.
            entries.remove(key)
            entries[key] = cached
            return cached
        }
        val sheen = Brush.linearGradient(
            colorStops = arrayOf(
                0.0f to sheenColor,
                0.38f to sheenColor.copy(alpha = sheenColor.alpha * 0.25f),
                0.66f to Color.Transparent,
            ),
            start = Offset.Zero,
            end = Offset(width * 0.65f, height),
        )
        val crest = if (crestColor.alpha > 0f && width > 120f) {
            val left = width * 0.14f
            val right = width * 0.86f
            Brush.horizontalGradient(
                colorStops = arrayOf(
                    0.0f to Color.Transparent,
                    0.30f to crestColor.copy(alpha = crestColor.alpha * 0.45f),
                    0.50f to crestColor,
                    0.70f to crestColor.copy(alpha = crestColor.alpha * 0.45f),
                    1.0f to Color.Transparent,
                ),
                startX = left,
                endX = right,
            )
        } else {
            null
        }
        val created = CouiCachedBrushes(sheen = sheen, crest = crest)
        if (entries.size >= MAX_ENTRIES) {
            val oldest = entries.keys.firstOrNull()
            if (oldest != null) entries.remove(oldest)
        }
        entries[key] = created
        return created
    }
}

/**
 * TRUE 0-blur-FBO `Smooth`-tier COUI glass.
 *
 * Draws the pre-baked blurred wallpaper crop (positioned via [GlobalPositionAwareModifierNode] so
 * root coordinates never reset to `Rect.Zero` on recomposition) plus the surface tint, keyed
 * sheen/crest brushes and squircle rim — all clipped to the exact COUI outline so zero rectangular
 * blur bleeds past the corners. No `drawBackdrop` / Kawase pass runs per frame.
 */
private class CouiPreBakedBackdropNode(
    var preBaked: CouiPreBakedBackdrop,
    var style: CouiMaterialBlurStyle,
    var shape: Shape,
    var fallbackTint: Color,
) : Modifier.Node(), GlobalPositionAwareModifierNode, DrawModifierNode {

    private var rootLeft: Float = 0f
    private var rootTop: Float = 0f
    private var rootRight: Float = 0f
    private var rootBottom: Float = 0f
    private var hasRootBounds: Boolean = false
    private var clipShape: Shape? = null
    private var clipSize = androidx.compose.ui.geometry.Size.Zero
    private var clipDensity = 0f
    private var clipDirection: androidx.compose.ui.unit.LayoutDirection? = null
    private val cachedClip = Path()
    private var rimStroke = Stroke()

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        val origin = coordinates.positionInRoot()
        val right = origin.x + coordinates.size.width
        val bottom = origin.y + coordinates.size.height
        val hasBounds = coordinates.size.width > 0 && coordinates.size.height > 0
        if (rootLeft == origin.x && rootTop == origin.y && rootRight == right &&
            rootBottom == bottom && hasRootBounds == hasBounds
        ) return
        rootLeft = origin.x
        rootTop = origin.y
        rootRight = right
        rootBottom = bottom
        hasRootBounds = hasBounds
        invalidateDraw()
    }

    override fun ContentDrawScope.draw() {
        val bitmap = preBaked.blurredBitmap
        val widthPx = size.width
        val heightPx = size.height
        if (bitmap == null || widthPx <= 0f || heightPx <= 0f) {
            drawRect(fallbackTint)
            drawContent()
            return
        }

        if (hasRootBounds && (rootBottom <= 0f || rootTop >= preBaked.viewportHeightPx ||
                rootRight <= 0f || rootLeft >= preBaked.viewportWidthPx)
        ) {
            drawContent()
            return
        }
        if (clipShape != shape || clipSize != size || clipDensity != density || clipDirection != layoutDirection) {
            cachedClip.reset()
            cachedClip.addOutline(shape.createOutline(size, layoutDirection, this))
            rimStroke = Stroke(width = 1.dp.toPx())
            clipShape = shape
            clipSize = size
            clipDensity = density
            clipDirection = layoutDirection
        }

        // Fast path: one GPU pass evaluates the exact COUI squircle superellipse coverage, tint,
        // sheen, crest and rim without Skia's per-frame software A8 path masks.
        if (hasRootBounds && preBaked.isUsable) {
            val geometry = resolveCouiSquircleGlassGeometry(shape, widthPx, heightPx, density)
            if (geometry != null) {
                val crestEnabled = style.topCrestColor.alpha > 0f && widthPx > 120f
                val drawn = drawCouiPreBakedSquircleGlass(
                    canvas = drawContext.canvas,
                    widthPx = widthPx,
                    heightPx = heightPx,
                    radiusPx = geometry.radiusPx,
                    exponent = geometry.exponent,
                    capsuleHalfLongPx = geometry.capsuleHalfLongPx,
                    capsuleHalfShortPx = geometry.capsuleHalfShortPx,
                    capsuleMix = geometry.capsuleMix,
                    capsuleVertical = geometry.capsuleVertical,
                    rimHalfWidthPx = 0.5.dp.toPx(),
                    crestBandTopPx = 0.25.dp.toPx(),
                    crestBandBottomPx = 1.25.dp.toPx(),
                    rootLeft = rootLeft,
                    rootTop = rootTop,
                    viewportWidthPx = preBaked.viewportWidthPx,
                    viewportHeightPx = preBaked.viewportHeightPx,
                    bitmap = bitmap,
                    tint = style.surfaceTint,
                    sheenColor = if (style.diagonalSheenColor.alpha > 0f) style.diagonalSheenColor else Color.Transparent,
                    crestColor = if (crestEnabled) style.topCrestColor else Color.Transparent,
                    rimColor = style.rimColor,
                )
                if (drawn) {
                    drawContent()
                    return
                }
            }
        }

        clipPath(cachedClip) {
            if (hasRootBounds && preBaked.isUsable) {
                val crop = computeCouiBackdropCrop(
                    rootLeft = rootLeft,
                    rootTop = rootTop,
                    rootRight = rootRight,
                    rootBottom = rootBottom,
                    bitmapWidth = bitmap.width,
                    bitmapHeight = bitmap.height,
                    viewportWidthPx = preBaked.viewportWidthPx.toFloat(),
                    viewportHeightPx = preBaked.viewportHeightPx.toFloat(),
                )
                if (!crop.isEmpty) {
                    val visibleLeft = rootLeft.coerceAtLeast(0f)
                    val visibleTop = rootTop.coerceAtLeast(0f)
                    val visibleRight = rootRight.coerceAtMost(preBaked.viewportWidthPx.toFloat())
                    val visibleBottom = rootBottom.coerceAtMost(preBaked.viewportHeightPx.toFloat())
                    drawImage(
                        image = bitmap,
                        srcOffset = IntOffset(crop.offsetX, crop.offsetY),
                        srcSize = IntSize(crop.width, crop.height),
                        dstOffset = IntOffset(
                            (visibleLeft - rootLeft).roundToInt(),
                            (visibleTop - rootTop).roundToInt(),
                        ),
                        dstSize = IntSize(
                            (visibleRight - visibleLeft).roundToInt().coerceAtLeast(1),
                            (visibleBottom - visibleTop).roundToInt().coerceAtLeast(1),
                        ),
                        filterQuality = FilterQuality.Low,
                    )
                } else {
                    drawRect(fallbackTint)
                }
            } else {
                // Root bounds not captured yet: sample the whole baked texture so the glass never
                // flashes a hard rectangle during the first composition.
                drawImage(
                    image = bitmap,
                    srcOffset = IntOffset.Zero,
                    srcSize = IntSize(bitmap.width, bitmap.height),
                    dstOffset = IntOffset.Zero,
                    dstSize = IntSize(
                        widthPx.roundToInt().coerceAtLeast(1),
                        heightPx.roundToInt().coerceAtLeast(1),
                    ),
                    filterQuality = FilterQuality.Low,
                )
            }

            if (style.surfaceTint.alpha > 0f) {
                drawRect(style.surfaceTint)
            }
            val brushes = CouiBrushCache.getOrCreate(
                width = widthPx,
                height = heightPx,
                sheenColor = style.diagonalSheenColor,
                crestColor = style.topCrestColor,
            )
            if (style.diagonalSheenColor.alpha > 0f) {
                drawRect(brush = brushes.sheen)
            }
            val crest = brushes.crest
            if (crest != null) {
                val left = widthPx * 0.14f
                val right = widthPx * 0.86f
                drawLine(
                    brush = crest,
                    start = Offset(left, 0.75.dp.toPx()),
                    end = Offset(right, 0.75.dp.toPx()),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            drawPath(path = cachedClip, color = style.rimColor, style = rimStroke)
        }

        drawContent()
    }
}

private class CouiPreBakedBackdropElement(
    private val preBaked: CouiPreBakedBackdrop,
    private val style: CouiMaterialBlurStyle,
    private val shape: Shape,
    private val fallbackTint: Color,
) : ModifierNodeElement<CouiPreBakedBackdropNode>() {
    override fun create(): CouiPreBakedBackdropNode =
        CouiPreBakedBackdropNode(preBaked, style, shape, fallbackTint)

    override fun update(node: CouiPreBakedBackdropNode) {
        node.preBaked = preBaked
        node.style = style
        node.shape = shape
        node.fallbackTint = fallbackTint
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is CouiPreBakedBackdropElement) return false
        return preBaked == other.preBaked &&
            style == other.style &&
            shape == other.shape &&
            fallbackTint == other.fallbackTint
    }

    override fun hashCode(): Int {
        var result = preBaked.hashCode()
        result = 31 * result + style.hashCode()
        result = 31 * result + shape.hashCode()
        result = 31 * result + fallbackTint.hashCode()
        return result
    }
}

@androidx.compose.runtime.Composable
fun Modifier.couiMaterialBlur(
    backdrop: Backdrop,
    style: CouiMaterialBlurStyle,
    shape: Shape,
    cornerRadius: Dp = (shape as? CouiSquircleShape)?.cornerRadius ?: 26.dp,
    smoothing: Float = (shape as? CouiSquircleShape)?.smoothing ?: CouiSquircleDefaults.Weight,
    fraction: Float = 1f,
    preBaked: CouiPreBakedBackdrop? = null,
    edgeRefraction: Dp = 0.dp,
    elasticStretch: Dp = 0.dp,
): Modifier {
    // A `Smooth`-tier pre-baked wallpaper supplied through the composition local is consumed
    // automatically, so every COUI surface (Card/Header/Popovers/Sheets/Zen pill) costs zero
    // blur FBOs per frame without touching individual call sites.
    val resolvedPreBaked = preBaked ?: LocalCouiPreBakedBackdrop.current
    val material = if (resolvedPreBaked != null && resolvedPreBaked.usePreBakedSmooth && resolvedPreBaked.isUsable) {
        CouiPreBakedBackdropElement(
            preBaked = resolvedPreBaked,
            style = if (edgeRefraction > 0.dp) style.copy(
                diagonalSheenColor = Color.White.copy(alpha = 0.055f),
            ) else style,
            shape = shape,
            fallbackTint = style.surfaceTint,
        )
    } else {
        // Keep shader callbacks and geometry caches across unrelated playback
        // updates. The backdrop itself remains live as the page scrolls.
        remember(backdrop, style, shape, cornerRadius, smoothing, fraction, edgeRefraction) {
            liveCouiMaterial(backdrop, style, shape, cornerRadius, smoothing, fraction, edgeRefraction)
        }
    }
    return couiElasticGlass(elasticStretch, shape, material)
}

private fun liveCouiMaterial(
    backdrop: Backdrop,
    style: CouiMaterialBlurStyle,
    shape: Shape,
    cornerRadius: Dp,
    smoothing: Float,
    fraction: Float,
    edgeRefraction: Dp,
): Modifier {
    var lastRimEntry: CouiGeometryCache.Entry<Path>? = null
    var rimStroke = Stroke()
    var lastBrushes: CouiCachedBrushes? = null
    var brushSize = androidx.compose.ui.geometry.Size.Unspecified
    // Kyant lens can sample a rounded-rectangle SDF, not an arbitrary Outline.Generic.
    // Use the optical shape inside an exact COUI clip, keeping the surface contour intact.
    val useOpticalShape = edgeRefraction > 0.dp && shape is CouiSquircleShape
    val opticalShape = if (useOpticalShape) {
        RoundedCornerShape(cornerRadius.coerceAtLeast(0.dp) * 0.72f)
    } else {
        shape
    }
    val surface = if (useOpticalShape) Modifier.clip(shape) else Modifier
    return surface.drawBackdrop(
        backdrop = backdrop,
        shape = { opticalShape },
        effects = {
            val strength = fraction.coerceIn(0f, 1f)
            val couiRadiusPx = (style.blurRadiusPx * strength).roundToInt().toFloat()
            val radiusPx = CouiMaterialBlurDefaults.kawaseToBlurRadiusPx(couiRadiusPx, density)
            if (radiusPx > 0f) {
                blur(radiusPx)
            }
            runtimeShaderEffect(
                key = "COUIMaterialBlend",
                shaderString = COUI_MATERIAL_BLEND_SHADER,
                uniformShaderName = "child",
            ) {
                val mix = style.mixColor
                val blend = style.blendColor
                setFloatUniform("uMixColor", mix.red, mix.green, mix.blue, mix.alpha * strength)
                setFloatUniform("uBlendColor", blend.red, blend.green, blend.blue, blend.alpha * strength)
                val dodge = style.blendMode == CouiMaterialBlendMode.ColorDodge ||
                    style.blendMode == CouiMaterialBlendMode.GlowColorDodge
                val glow = style.blendMode == CouiMaterialBlendMode.GlowOverlay ||
                    style.blendMode == CouiMaterialBlendMode.GlowColorDodge
                setFloatUniform("uColorDodge", if (dodge) 1f else 0f)
                setFloatUniform("uLuminosity", if (glow) 1f else 0f)
            }
            if (edgeRefraction > 0.dp) {
                val edge = edgeRefraction.toPx()
                lens(refractionHeight = edge, refractionAmount = edge * 0.78f)
            }
        },
        onDrawSurface = {
            if (style.surfaceTint.alpha > 0f) {
                drawRect(style.surfaceTint)
            }
            // The live pass shares the baked material's exact stops. Only size
            // can vary within this modifier; style is captured at construction.
            val brushes = lastBrushes?.takeIf { brushSize == size } ?: CouiBrushCache.getOrCreate(
                size.width, size.height, style.diagonalSheenColor, style.topCrestColor,
            ).also {
                lastBrushes = it
                brushSize = size
            }
            if (style.diagonalSheenColor.alpha > 0f) {
                drawRect(brush = brushes.sheen)
            }
            // Subtle centered top specular crest line
            val crest = brushes.crest
            if (crest != null) {
                val left = size.width * 0.14f
                val right = size.width * 0.86f
                drawLine(
                    brush = crest,
                    start = Offset(left, 0.75.dp.toPx()),
                    end = Offset(right, 0.75.dp.toPx()),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            if (style.rimColor.alpha > 0f && size.width > 0f && size.height > 0f) {
                val resolvedRadiusPx = when {
                    cornerRadius == Dp.Unspecified -> 0f
                    cornerRadius >= CouiSquircleDefaults.FullRadius -> min(size.width, size.height) * 0.5f
                    else -> cornerRadius.toPx().let { if (it.isFinite()) it.coerceAtLeast(0f) else 0f }
                }
                val entry = lastRimEntry?.takeIf {
                    it.matches(size.width, size.height, resolvedRadiusPx, smoothing)
                } ?: CouiRimPathCache.getOrCreate(size.width, size.height, resolvedRadiusPx, smoothing).also {
                    lastRimEntry = it
                }
                if (rimStroke.width != density) rimStroke = Stroke(width = density)
                drawPath(
                    path = entry.value,
                    color = style.rimColor,
                    style = rimStroke,
                )
            }
        },
    )
}

/** Exact ColorOS 17 `libhwui.so` material blend shader from `suqi8/coui/coui-blur/MaterialBlur.kt`. */
private const val COUI_MATERIAL_BLEND_SHADER = """
uniform shader child;
uniform float4 uMixColor;
uniform float4 uBlendColor;
uniform float uColorDodge;
uniform float uLuminosity;

float overlay(float s, float d) {
    return (d < 0.5) ? 2.0 * s * d : 1.0 - 2.0 * (1.0 - s) * (1.0 - d);
}

float3 overlay(float3 s, float3 d) {
    return float3(overlay(s.x, d.x), overlay(s.y, d.y), overlay(s.z, d.z));
}

float colorDodge(float s, float d) {
    return d / max(1.0 - s, 1e-4);
}

float3 colorDodge(float3 s, float3 d) {
    return float3(colorDodge(s.x, d.x), colorDodge(s.y, d.y), colorDodge(s.z, d.z));
}

float3 luminosity(float3 s, float3 d) {
    float dLum = dot(d, float3(0.3, 0.59, 0.11));
    float sLum = dot(s, float3(0.3, 0.59, 0.11));
    float3 c = d + (sLum - dLum);
    float minC = min(min(c.x, c.y), c.z);
    float maxC = max(max(c.x, c.y), c.z);
    if (minC < 0.0) {
        return sLum + ((c - sLum) * sLum) / (sLum - minC);
    } else if (maxC > 1.0) {
        return sLum + ((c - sLum) * (1.0 - sLum)) / (maxC - sLum);
    }
    return c;
}

half4 main(float2 coord) {
    half4 src = child.eval(coord);
    float a = float(src.a);
    if (a <= 0.0) {
        return src;
    }
    float3 inColor = float3(src.rgb) / a;
    float3 mixed = uLuminosity > 0.5 ? luminosity(uMixColor.rgb, inColor) : uMixColor.rgb;
    inColor = mix(inColor, mixed, uMixColor.a);
    float3 blendColor = uColorDodge > 0.5
        ? colorDodge(uBlendColor.rgb, inColor)
        : overlay(uBlendColor.rgb, inColor);
    inColor = mix(inColor, blendColor, uBlendColor.a);
    return half4(half3(clamp(inColor, 0.0, 1.0) * a), half(a));
}
"""
