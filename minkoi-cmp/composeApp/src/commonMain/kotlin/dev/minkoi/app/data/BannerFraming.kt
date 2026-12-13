package dev.minkoi.app.data

import kotlin.math.max
import kotlin.math.min

/** Face bounds in thousandths of the baked image, rounded outward. */
internal data class BannerFace(val left: Int, val top: Int, val right: Int, val bottom: Int)

internal data class BannerFrame(val left: Float, val top: Float, val width: Float, val height: Float)

internal fun bannerFace(url: String): BannerFace? {
    val path = url.removePrefix("assets/banners/")
    val index = path.substringAfterLast('/').removeSuffix(".webp").toIntOrNull() ?: return null
    val group = path.substringBeforeLast('/')
    return (verifiedBannerFaces[group] ?: legacyBannerFaces[group])?.getOrNull(index - 1)
}

// Numbered in the same order as the exports. Keep these bounds with any re-export.
private val verifiedBannerFaces = mapOf(
    "hoshinoruby/pc" to listOf(
        BannerFace(669, 190, 871, 532),
        BannerFace(230, 34, 491, 438),
        BannerFace(190, 24, 600, 629),
        BannerFace(270, 25, 700, 390),
        BannerFace(169, 79, 810, 671),
        BannerFace(210, 24, 510, 470),
    ),
    "hoshinoruby/phone" to listOf(
        BannerFace(190, 100, 902, 511),
        BannerFace(156, 39, 576, 221),
        BannerFace(413, 180, 746, 400),
        BannerFace(299, 49, 760, 310),
        BannerFace(410, 80, 833, 340),
        BannerFace(26, 70, 463, 260),
        BannerFace(254, 120, 794, 350),
        BannerFace(260, 139, 711, 341),
        BannerFace(250, 90, 766, 340),
        BannerFace(131, 80, 547, 271),
        BannerFace(25, 150, 891, 510),
    ),
    "yanamianna/pc" to listOf(
        BannerFace(350, 160, 660, 611),
        BannerFace(359, 139, 641, 621),
        BannerFace(279, 90, 740, 810),
        BannerFace(238, 169, 511, 632),
        BannerFace(390, 250, 670, 861),
        BannerFace(350, 0, 725, 621),
        BannerFace(120, 47, 440, 551),
        BannerFace(399, 109, 611, 562),
    ),
    "yanamianna/phone" to listOf(
        BannerFace(392, 0, 914, 331),
        BannerFace(249, 39, 925, 431),
        BannerFace(182, 50, 862, 430),
        BannerFace(66, 100, 645, 480),
        BannerFace(240, 100, 923, 480),
        BannerFace(52, 79, 704, 490),
        BannerFace(296, 559, 972, 741),
        BannerFace(82, 30, 890, 560),
        BannerFace(90, 60, 692, 451),
        BannerFace(169, 79, 805, 481),
        BannerFace(101, 120, 914, 580),
        BannerFace(142, 100, 906, 620),
        BannerFace(96, 100, 822, 560),
        BannerFace(331, 49, 807, 280),
        BannerFace(25, 150, 890, 560),
        BannerFace(146, 60, 792, 441),
    ),
)

/**
 * Keep the centered composition whenever it works. Shift overflow towards the subject first;
 * if the viewport is too extreme, use the largest safe scale and allow a matte on one axis.
 */
internal fun protectedBannerFrame(
    sourceWidth: Float,
    sourceHeight: Float,
    viewportWidth: Float,
    viewportHeight: Float,
    face: BannerFace,
): BannerFrame {
    val cover = max(viewportWidth / sourceWidth, viewportHeight / sourceHeight)
    val faceWidth = (face.right - face.left) * sourceWidth / 1000f
    val faceHeight = (face.bottom - face.top) * sourceHeight / 1000f
    val scale = minOf(cover, viewportWidth * .94f / faceWidth, viewportHeight * .94f / faceHeight)
    val width = sourceWidth * scale
    val height = sourceHeight * scale

    fun origin(viewport: Float, image: Float, start: Int, end: Int): Float {
        val centered = (viewport - image) * .5f
        if (image <= viewport) return centered
        val margin = viewport * .03f
        val low = (margin - image * start / 1000f).coerceIn(viewport - image, 0f)
        val high = (viewport - margin - image * end / 1000f).coerceIn(viewport - image, 0f)
        return centered.coerceIn(min(low, high), max(low, high))
    }
    return BannerFrame(
        left = origin(viewportWidth, width, face.left, face.right),
        top = origin(viewportHeight, height, face.top, face.bottom),
        width = width,
        height = height,
    )
}
