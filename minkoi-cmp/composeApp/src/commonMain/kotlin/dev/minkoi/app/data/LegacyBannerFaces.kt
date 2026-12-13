package dev.minkoi.app.data

/** Reviewed face bounds on the baked Wasm wallpapers, in asset order. */
internal val legacyBannerFaces = mapOf(
    "alya/pc" to listOf(
        bounds(33, 19, 59, 67), bounds(37, 29, 70, 85), bounds(10, 37, 37, 92),
        bounds(63, 18, 85, 54), bounds(12, 22, 43, 72), bounds(17, 25, 50, 76),
        bounds(17, 29, 52, 82), bounds(49, 16, 77, 64), bounds(33, 44, 64, 85),
        bounds(10, 12, 34, 51), bounds(11, 29, 46, 81), bounds(60, 5, 82, 47),
        bounds(44, 17, 69, 57), bounds(27, 5, 70, 66), bounds(33, 18, 77, 88),
    ),
    "alya/phone" to listOf(
        bounds(35, 10, 72, 34), bounds(16, 22, 77, 59), bounds(22, 13, 72, 41),
        bounds(17, 6, 63, 30), bounds(35, 7, 78, 35), bounds(29, 12, 71, 39),
        bounds(42, 13, 82, 43), bounds(14, 14, 55, 39), bounds(28, 11, 74, 44),
        bounds(32, 9, 65, 29), bounds(11, 16, 61, 46), bounds(12, 9, 65, 39),
        bounds(12, 13, 60, 42), bounds(33, 11, 75, 40), bounds(27, 10, 71, 38),
        bounds(12, 23, 63, 58), bounds(24, 10, 73, 40), bounds(8, 10, 56, 44),
    ),
    "mahiru/pc" to listOf(
        bounds(49, 36, 65, 63), bounds(31, 40, 68, 94), bounds(43, 30, 74, 83),
        bounds(46, 42, 84, 96), bounds(34, 20, 59, 66), bounds(42, 25, 70, 72),
        bounds(44, 18, 78, 68), bounds(31, 35, 75, 97), bounds(40, 32, 64, 76),
        bounds(4, 26, 52, 79), bounds(37, 20, 54, 50), bounds(24, 11, 61, 68),
    ),
    "mahiru/phone" to listOf(
        bounds(20, 35, 75, 60), bounds(30, 21, 64, 46), bounds(14, 12, 86, 46),
        bounds(13, 27, 76, 62), bounds(9, 25, 76, 64), bounds(19, 19, 73, 51),
        bounds(21, 22, 81, 59), bounds(27, 15, 93, 57), bounds(15, 30, 93, 74),
        bounds(7, 25, 78, 64), bounds(29, 11, 71, 40),
    ),
    "kaoruko/pc" to listOf(
        bounds(30, 28, 75, 94), bounds(34, 32, 82, 96), bounds(25, 25, 68, 85),
        bounds(19, 45, 59, 99), bounds(37, 29, 74, 83), bounds(29, 23, 87, 100),
        bounds(23, 14, 57, 70), bounds(13, 2, 60, 65), bounds(25, 22, 75, 96),
        bounds(39, 34, 60, 72),
    ),
    "kaoruko/phone" to listOf(
        bounds(16, 21, 78, 59), bounds(12, 12, 69, 45), bounds(16, 25, 64, 52),
        bounds(17, 24, 84, 61), bounds(15, 27, 86, 64), bounds(12, 12, 70, 44),
        bounds(20, 22, 84, 54), bounds(31, 19, 83, 52), bounds(5, 34, 90, 79),
        bounds(0, 46, 84, 92),
    ),
    "sakuramiku/pc" to listOf(
        bounds(29, 20, 59, 64), bounds(12, 23, 41, 73), bounds(36, 33, 71, 94),
        bounds(47, 4, 86, 67), bounds(30, 27, 80, 97), bounds(40, 12, 71, 66),
        bounds(26, 27, 64, 83), bounds(35, 18, 67, 63), bounds(37, 31, 64, 75),
    ),
    "sakuramiku/phone" to listOf(
        bounds(28, 14, 70, 46), bounds(25, 23, 81, 56), bounds(15, 22, 78, 60),
        bounds(33, 23, 91, 65), bounds(0, 24, 91, 69), bounds(14, 25, 88, 70),
        bounds(9, 9, 61, 38), bounds(14, 25, 85, 64),
    ),
    "shinobu/pc" to listOf(
        bounds(36, 22, 68, 71), bounds(47, 20, 77, 74), bounds(29, 23, 66, 72),
        bounds(52, 16, 81, 66), bounds(32, 32, 68, 93),
    ),
    "shinobu/phone" to listOf(
        bounds(24, 20, 68, 55), bounds(25, 12, 73, 46), bounds(31, 3, 87, 33),
        bounds(4, 19, 92, 69), bounds(1, 31, 91, 81),
    ),
    "hinako/pc" to listOf(
        bounds(33, 10, 58, 48), bounds(28, 25, 72, 78), bounds(24, 40, 70, 100),
        bounds(30, 31, 71, 94), bounds(31, 33, 74, 88), bounds(33, 36, 66, 86),
        bounds(28, 34, 68, 92), bounds(24, 34, 66, 91), bounds(13, 34, 56, 94),
    ),
    "hinako/phone" to listOf(
        bounds(1, 53, 60, 91), bounds(17, 18, 64, 51), bounds(24, 20, 81, 53),
        bounds(23, 14, 77, 49), bounds(26, 14, 72, 47), bounds(25, 18, 75, 51),
        bounds(18, 20, 75, 55), bounds(3, 24, 78, 61), bounds(22, 19, 73, 51),
        bounds(7, 23, 69, 57),
    ),
    "umi/pc" to listOf(
        bounds(44, 16, 74, 68), bounds(17, 18, 68, 99), bounds(37, 10, 70, 59),
        bounds(17, 7, 61, 77), bounds(19, 24, 66, 86), bounds(45, 13, 83, 69),
        bounds(17, 15, 56, 75), bounds(35, 17, 72, 68), bounds(33, 10, 90, 95),
        bounds(24, 23, 63, 91), bounds(31, 25, 70, 78), bounds(23, 20, 67, 86),
    ),
    "umi/phone" to listOf(
        bounds(19, 11, 68, 47), bounds(36, 9, 83, 40), bounds(16, 9, 69, 44),
        bounds(3, 17, 72, 57), bounds(27, 5, 72, 31), bounds(19, 16, 72, 53),
        bounds(26, 22, 89, 60), bounds(17, 9, 80, 54), bounds(34, 13, 94, 43),
        bounds(19, 11, 75, 45), bounds(17, 15, 76, 47),
    ),
    "nakanomiku/pc" to listOf(
        bounds(12, 19, 67, 100), bounds(24, 11, 88, 91), bounds(33, 23, 73, 82),
        bounds(15, 29, 52, 92), bounds(42, 23, 80, 82), bounds(14, 21, 55, 96),
        bounds(36, 16, 59, 61), bounds(34, 26, 76, 93), bounds(9, 19, 52, 76),
        bounds(31, 28, 69, 82),
    ),
    "nakanomiku/phone" to listOf(
        bounds(22, 4, 84, 31), bounds(17, 16, 71, 45), bounds(31, 29, 73, 55),
        bounds(27, 2, 67, 31), bounds(9, 13, 66, 45), bounds(24, 16, 84, 53),
        bounds(22, 18, 80, 52), bounds(19, 8, 64, 39), bounds(4, 9, 55, 41),
        bounds(2, 24, 84, 71), bounds(23, 17, 78, 52), bounds(24, 19, 77, 52),
        bounds(23, 17, 78, 48), bounds(3, 23, 79, 71), bounds(16, 20, 74, 53),
    ),
)

private fun bounds(left: Int, top: Int, right: Int, bottom: Int): BannerFace =
    BannerFace(left * 10, top * 10, right * 10, bottom * 10)
