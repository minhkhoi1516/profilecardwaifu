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
    "chinatsu/pc" to listOf(
        BannerFace(185, 355, 420, 872),
        BannerFace(288, 146, 750, 947),
        BannerFace(390, 390, 756, 1000),
        BannerFace(260, 99, 783, 900),
        BannerFace(240, 256, 612, 1000),
        BannerFace(435, 245, 530, 516),
        BannerFace(235, 0, 385, 340),
        BannerFace(300, 78, 780, 879),
        BannerFace(218, 107, 358, 371),
        BannerFace(230, 99, 851, 900),
        BannerFace(560, 121, 694, 360),
        BannerFace(279, 86, 824, 887),
        BannerFace(300, 80, 680, 760),
        BannerFace(207, 99, 774, 900),
        BannerFace(440, 80, 860, 700),
        BannerFace(430, 360, 670, 760),
        BannerFace(310, 150, 600, 570),
        BannerFace(355, 170, 475, 330),
        BannerFace(627, 105, 914, 600),
        BannerFace(578, 35, 663, 225),
        BannerFace(275, 320, 510, 771),
        BannerFace(262, 99, 883, 900),
        BannerFace(360, 0, 620, 484),
        BannerFace(280, 367, 640, 953),
        BannerFace(164, 99, 785, 900),
        BannerFace(154, 41, 734, 842),
        BannerFace(340, 0, 530, 350),
        BannerFace(220, 0, 680, 340),
        BannerFace(515, 189, 740, 579),
        BannerFace(310, 43, 640, 548),
        BannerFace(280, 0, 740, 782),
        BannerFace(167, 207, 379, 573),
        BannerFace(275, 0, 749, 782),
        BannerFace(250, 0, 530, 528),
        BannerFace(314, 28, 722, 730),
        BannerFace(160, 0, 554, 672),
        BannerFace(75, 18, 619, 819),
        BannerFace(266, 96, 887, 897),
        BannerFace(261, 55, 882, 856),
        BannerFace(241, 99, 862, 900),
        BannerFace(448, 104, 687, 515),
        BannerFace(388, 224, 649, 674),
        BannerFace(242, 0, 706, 728),
        BannerFace(197, 99, 818, 900),
        BannerFace(290, 239, 710, 1000),
        BannerFace(520, 165, 685, 569),
        BannerFace(188, 99, 809, 900),
        BannerFace(291, 0, 739, 747),
        BannerFace(186, 0, 783, 752),
        BannerFace(443, 44, 742, 558),
        BannerFace(297, 29, 865, 830),
        BannerFace(185, 99, 806, 900),
        BannerFace(184, 99, 805, 900),
        BannerFace(243, 99, 864, 900),
        BannerFace(310, 0, 690, 651),
        BannerFace(175, 99, 796, 900),
        BannerFace(154, 18, 689, 819),
        BannerFace(92, 99, 713, 900),
        BannerFace(228, 17, 765, 818),
        BannerFace(200, 178, 750, 946),
        BannerFace(170, 13, 670, 814),
    ),
    "chinatsu/phone" to listOf(
        BannerFace(10, 188, 492, 464),
        BannerFace(565, 215, 858, 422),
        BannerFace(282, 138, 805, 444),
        BannerFace(96, 352, 638, 603),
        BannerFace(272, 44, 819, 357),
        BannerFace(283, 245, 904, 778),
        BannerFace(400, 105, 544, 213),
        BannerFace(395, 95, 732, 293),
        BannerFace(209, 141, 830, 851),
        BannerFace(108, 40, 729, 841),
        BannerFace(162, 113, 586, 309),
        BannerFace(201, 97, 822, 500),
        BannerFace(190, 80, 810, 760),
        BannerFace(190, 100, 810, 660),
        BannerFace(190, 80, 811, 700),
        BannerFace(138, 360, 759, 760),
        BannerFace(248, 150, 869, 570),
        BannerFace(268, 170, 730, 330),
        BannerFace(187, 76, 808, 435),
        BannerFace(261, 35, 590, 225),
        BannerFace(207, 270, 828, 650),
        BannerFace(190, 104, 810, 619),
        BannerFace(211, 50, 598, 270),
        BannerFace(273, 239, 743, 495),
        BannerFace(190, 188, 810, 885),
        BannerFace(190, 0, 810, 545),
        BannerFace(255, 150, 546, 350),
        BannerFace(136, 100, 757, 421),
        BannerFace(500, 115, 846, 270),
        BannerFace(144, 220, 765, 560),
        BannerFace(154, 130, 775, 510),
        BannerFace(256, 245, 581, 391),
        BannerFace(240, 47, 787, 292),
        BannerFace(269, 130, 699, 360),
        BannerFace(187, 77, 808, 472),
        BannerFace(0, 117, 593, 423),
        BannerFace(193, 100, 814, 473),
        BannerFace(190, 85, 810, 571),
        BannerFace(190, 82, 810, 583),
        BannerFace(190, 138, 810, 700),
        BannerFace(432, 199, 745, 340),
        BannerFace(196, 148, 817, 444),
        BannerFace(149, 112, 770, 431),
        BannerFace(190, 79, 810, 880),
        BannerFace(190, 210, 810, 680),
        BannerFace(556, 45, 730, 156),
        BannerFace(190, 99, 810, 881),
        BannerFace(208, 81, 829, 379),
        BannerFace(169, 71, 790, 419),
        BannerFace(192, 36, 813, 459),
        BannerFace(202, 58, 823, 448),
        BannerFace(190, 42, 810, 757),
        BannerFace(190, 35, 810, 796),
        BannerFace(190, 43, 810, 600),
        BannerFace(208, 100, 792, 400),
        BannerFace(190, 35, 810, 672),
        BannerFace(183, 40, 804, 397),
        BannerFace(190, 80, 810, 679),
        BannerFace(193, 54, 814, 423),
    ),
    "kubo/pc" to listOf(
        BannerFace(268, 97, 589, 629),
        BannerFace(205, 293, 717, 909),
        BannerFace(167, 221, 645, 885),
        BannerFace(450, 251, 763, 603),
        BannerFace(481, 561, 738, 1000),
        BannerFace(450, 0, 770, 585),
        BannerFace(200, 20, 660, 800),
        BannerFace(200, 49, 821, 851),
        BannerFace(180, 49, 800, 851),
        BannerFace(20, 59, 600, 860),
        BannerFace(215, 39, 835, 841),
        BannerFace(590, 30, 890, 550),
        BannerFace(70, 49, 691, 851),
        BannerFace(330, 20, 871, 821),
        BannerFace(350, 49, 920, 851),
        BannerFace(250, 49, 870, 851),
        BannerFace(210, 30, 831, 831),
        BannerFace(240, 49, 860, 851),
        BannerFace(0, 59, 420, 860),
        BannerFace(240, 0, 800, 800),
        BannerFace(100, 99, 500, 900),
        BannerFace(120, 49, 740, 851),
        BannerFace(480, 39, 1000, 841),
        BannerFace(160, 30, 520, 650),
        BannerFace(180, 0, 680, 680),
        BannerFace(70, 49, 691, 851),
        BannerFace(650, 240, 970, 700),
    ),
    "kubo/phone" to listOf(
        BannerFace(204, 30, 825, 354),
        BannerFace(150, 275, 771, 525),
        BannerFace(251, 280, 872, 550),
        BannerFace(187, 320, 774, 492),
        BannerFace(230, 300, 716, 523),
        BannerFace(190, 30, 810, 550),
        BannerFace(190, 59, 810, 860),
        BannerFace(190, 99, 810, 900),
        BannerFace(190, 30, 810, 650),
        BannerFace(233, 240, 854, 700),
        BannerFace(190, 20, 810, 821),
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
