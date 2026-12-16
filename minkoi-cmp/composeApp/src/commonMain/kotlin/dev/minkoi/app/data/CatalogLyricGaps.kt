package dev.minkoi.app.data

/**
 * Display-only estimates for the bundled recordings. Keys are original cue starts
 * (ms), values are how long to show the cue (ms). Zero marks transcript noise.
 * These are approximate, based on the recording and phrase boundaries, not
 * replacement lyric timestamps. Unlisted phrases can sustain to the next cue.
 */
internal val catalogLyricGaps: Map<Int, Map<Long, Long>> = mapOf(
    3 to mapOf(7_480L to 3_400L, 173_720L to 2_800L),
    4 to mapOf(61_470L to 4_600L),
    12 to mapOf(270_000L to 0L),
    17 to mapOf(122_500L to 4_000L),
    19 to mapOf(174_500L to 4_500L),
    20 to mapOf(78_000L to 5_600L, 133_000L to 7_000L, 187_000L to 5_300L),
    21 to mapOf(130_000L to 8_000L, 202_000L to 5_800L),
    22 to mapOf(192_000L to 0L),
    23 to mapOf(178_000L to 9_500L, 200_000L to 6_200L),
    24 to mapOf(12_000L to 5_800L, 75_000L to 3_500L, 130_000L to 8_400L, 216_000L to 2_300L),
    25 to mapOf(84_000L to 3_500L, 141_000L to 4_000L, 218_000L to 9_500L),
    26 to mapOf(95_000L to 12_500L, 279_000L to 12_600L),
    28 to mapOf(90_000L to 4_600L, 143_000L to 26_000L, 234_000L to 4_000L),
    29 to mapOf(0L to 0L, 108_000L to 3_200L, 225_000L to 8_000L),
    30 to mapOf(189_000L to 7_300L),
    31 to mapOf(16_000L to 4_000L, 78_000L to 3_100L, 197_000L to 4_100L, 203_000L to 0L),
    32 to mapOf(326_800L to 0L),
    33 to mapOf(147_440L to 0L, 150_960L to 0L, 154_560L to 0L, 207_080L to 0L),
    34 to mapOf(303_300L to 0L),
    35 to mapOf(192_630L to 3_300L, 205_720L to 3_800L),
    36 to mapOf(119_980L to 5_700L, 217_170L to 6_200L),
    37 to mapOf(76_860L to 4_600L, 200_070L to 4_600L, 214_330L to 3_100L),
    38 to mapOf(15_100L to 7_000L, 210_540L to 3_900L, 221_680L to 6_800L),
    39 to mapOf(54_550L to 4_500L, 150_700L to 6_800L),
    40 to mapOf(126_340L to 7_000L, 210_340L to 6_300L),
    41 to mapOf(146_020L to 6_100L, 221_220L to 3_000L),
    42 to mapOf(214_600L to 2_900L),
    43 to mapOf(3_050L to 1_400L, 75_860L to 1_400L, 148_440L to 1_400L,
        195_130L to 1_400L, 206_000L to 4_000L),
    46 to mapOf(49_800L to 7_600L),
    47 to mapOf(3_430L to 5_800L, 79_960L to 4_600L, 121_380L to 6_800L, 167_650L to 5_500L),
    50 to mapOf(23_000L to 5_900L, 34_000L to 2_900L, 101_000L to 5_000L),
    51 to mapOf(38_940L to 6_200L, 162_960L to 6_800L, 247_860L to 9_500L),
    52 to mapOf(7_860L to 2_400L, 120_390L to 2_800L, 184_720L to 2_700L),
    53 to mapOf(100_950L to 7_600L, 188_340L to 7_800L),
    54 to mapOf(18_670L to 7_500L, 89_670L to 6_400L, 139_400L to 7_400L, 225_280L to 8_600L),
    55 to mapOf(143_120L to 7_600L, 197_250L to 17_600L),
    57 to mapOf(6_000L to 6_500L, 92_000L to 3_400L, 193_000L to 5_400L),
    58 to mapOf(231_200L to 4_500L, 340_060L to 4_300L),
)
