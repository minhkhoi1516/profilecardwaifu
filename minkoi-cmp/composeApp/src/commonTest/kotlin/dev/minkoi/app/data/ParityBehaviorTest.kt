package dev.minkoi.app.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ParityBehaviorTest {

    @Test
    fun lyrics_source_routes_old_and_new_tracks_without_resolving_missing_lyrics() {
        assertEquals(63, MinkoiCatalog.lyricsSourceTrackIds.size)
        val excluded = setOf(7, 8, 9, 10, 11, 14, 15)
        for (id in excluded) {
            assertFalse(id in MinkoiCatalog.lyricsSourceTrackIds, "Track $id must not be in lyricsSourceTrackIds")
        }
        val expected = setOf(
            1, 2, 3, 4, 5, 6,
            12, 13,
            16, 17, 18, 19, 20, 21, 22, 23,
            24, 25, 26, 27, 28, 29, 30, 31,
            32, 33, 34,
        )
        assertEquals(expected + (35..67) + setOf(86, 87, 91), MinkoiCatalog.lyricsSourceTrackIds)
        assertEquals("js/lyrics/data/track-34.json", MinkoiCatalog.lyricsSourcePath(34))
        assertEquals("lyrics/track-35.json", MinkoiCatalog.lyricsSourcePath(35))
        assertEquals("lyrics/track-66.json", MinkoiCatalog.lyricsSourcePath(66))
        assertEquals("lyrics/track-67.json", MinkoiCatalog.lyricsSourcePath(67))
        assertEquals("lyrics/track-86.json", MinkoiCatalog.lyricsSourcePath(86))
        assertEquals("lyrics/track-87.json", MinkoiCatalog.lyricsSourcePath(87))
        assertEquals("lyrics/track-91.json", MinkoiCatalog.lyricsSourcePath(91))
        assertNull(MinkoiCatalog.lyricsSourcePath(14))
        assertNull(MinkoiCatalog.lyricsSourcePath(68))
        assertNull(MinkoiCatalog.lyricsSourcePath(88))
        assertNull(MinkoiCatalog.lyricsSourcePath(92))
    }

    @Test
    fun spotify_url_helper_preserves_known_catalog_links_and_omits_unknown_links() {
        val withSpotify = MinkoiCatalog.tracks.filter { MinkoiCatalog.spotifyUrlFor(it) != null }
        val withoutSpotify = MinkoiCatalog.tracks.filter { MinkoiCatalog.spotifyUrlFor(it) == null }

        assertEquals(86, withSpotify.size)
        assertEquals(setOf(9, 10, 11, 32, 33, 34) + (35..59), withoutSpotify.map { it.id }.toSet())

        val track1 = MinkoiCatalog.tracks.first { it.id == 1 }
        assertEquals("https://open.spotify.com/track/65ryGOIrCmHQeA2PicsaG1", MinkoiCatalog.spotifyUrlFor(track1))

        val blankSpotifyTrack = track1.copy(spotifyTrackId = "   ")
        assertNull(MinkoiCatalog.spotifyUrlFor(blankSpotifyTrack))
    }

    @Test
    fun navigation_list_for_filter_matches_legacy_music_js_semantics() {
        val alyaTrack = MinkoiCatalog.tracks.first { it.personaKey == "alya" }
        val mahiruTrack = MinkoiCatalog.tracks.first { it.personaKey == "mahiru" }

        // Persona filter containing currentTrack -> uses that persona's filtered list
        val mahiruNav = MinkoiCatalog.navigationListForFilter("mahiru", mahiruTrack, emptySet())
        assertEquals(10, mahiruNav.size)
        assertTrue(mahiruNav.all { it.personaKey == "mahiru" })

        // Persona filter NOT containing currentTrack -> falls back to full displayPlaylist (no jump back to 0!)
        val crossPersonaNav = MinkoiCatalog.navigationListForFilter("mahiru", alyaTrack, emptySet())
        assertEquals(MinkoiCatalog.displayPlaylist, crossPersonaNav)

        // Favorites filter with matching favorites -> uses favorites list even if currentTrack isn't favorited
        val favNav = MinkoiCatalog.navigationListForFilter("favorites", alyaTrack, setOf(mahiruTrack.id))
        assertEquals(listOf(mahiruTrack), favNav)

        // Empty favorites filter -> falls back to displayPlaylist
        val emptyFavNav = MinkoiCatalog.navigationListForFilter("favorites", alyaTrack, emptySet())
        assertEquals(MinkoiCatalog.displayPlaylist, emptyFavNav)

        // "all" filter -> displayPlaylist
        assertEquals(MinkoiCatalog.displayPlaylist, MinkoiCatalog.navigationListForFilter("all", alyaTrack, emptySet()))
    }

    @Test
    fun chibi_optical_metrics_match_55_per_persona_calibration() {
        assertEquals(ChibiOpticalMetrics(182f, -8f), MinkoiCatalog.chibiOpticalMetrics("sakuramiku"))
        assertEquals(ChibiOpticalMetrics(167f, -6f), MinkoiCatalog.chibiOpticalMetrics("nakanomiku"))
        assertEquals(ChibiOpticalMetrics(150f, 0f), MinkoiCatalog.chibiOpticalMetrics("hinako"))
        assertEquals(ChibiOpticalMetrics(150f, 0f), MinkoiCatalog.chibiOpticalMetrics("kaoruko"))
        assertEquals(ChibiOpticalMetrics(148f, 2f), MinkoiCatalog.chibiOpticalMetrics("alya"))
        assertEquals(ChibiOpticalMetrics(148f, 2f), MinkoiCatalog.chibiOpticalMetrics("mahiru"))
        assertEquals(ChibiOpticalMetrics(148f, 2f), MinkoiCatalog.chibiOpticalMetrics("shinobu"))
        assertEquals(ChibiOpticalMetrics(148f, 2f), MinkoiCatalog.chibiOpticalMetrics("umi"))
    }

    @Test
    fun long_gaps_are_ui_only_skip_native_interludes_and_map_presentation_rows_accurately() {
        val track = MinkoiCatalog.tracks.first()
        val lines = listOf(
            // Native interlude line (like track-32.json:23) followed by 18s gap -> must NOT emit duplicate gap!
            LyricLine(0L, 4_000L, "♪~", "", "", isInterlude = true, hasExplicitEnd = true),
            LyricLine(22_000L, 26_000L, "一番目の歌詞", "ichibanme", "Câu một", hasExplicitEnd = true),
            // Gap 26_000 -> 39_500 = 13_500ms (< 14s) -> must NOT emit
            LyricLine(39_500L, 43_000L, "二番目の歌詞", "nibanme", "Câu hai", hasExplicitEnd = true),
            // Gap 43_000 -> 61_000 = 18_000ms (>= 14s) -> MUST emit afterLineIndex = 2
            LyricLine(61_000L, 65_000L, "三番目の歌詞", "sanbanme", "Câu ba", hasExplicitEnd = true),
            // Gap 65_000 -> 85_000 = 20_000ms but next line is native interlude -> must NOT emit!
            LyricLine(85_000L, 90_000L, "♪", "", "", isInterlude = true, hasExplicitEnd = true),
            // Next normal pair with 15s gap -> MUST emit afterLineIndex = 5
            LyricLine(92_000L, 95_000L, "四番目の歌詞", "yonbanme", "Câu bốn", hasExplicitEnd = true),
            LyricLine(110_000L, 114_000L, "五番目の歌詞", "gobanme", "Câu năm", hasExplicitEnd = true),
        )
        val doc = LyricsDocument(
            trackId = track.id,
            title = track.name,
            artist = track.artist,
            syncLevel = LyricsSyncLevel.Line,
            source = "test",
            confidence = "verified",
            lines = lines,
        )

        val diag = LyricsEngine.analyzeDiagnostics(doc, track, 215.0)
        // doc.lines is NEVER mutated
        assertEquals(7, doc.lines.size)
        assertEquals(2, diag.longGaps.size)
        assertEquals(LyricsInterludeGap(afterLineIndex = 2, startMs = 43_000L, endMs = 61_000L, durationMs = 18_000L), diag.longGaps[0])
        assertEquals(LyricsInterludeGap(afterLineIndex = 5, startMs = 95_000L, endMs = 110_000L, durationMs = 15_000L), diag.longGaps[1])

        val rows = LyricsEngine.buildPresentationRows(doc, diag.longGaps)
        assertEquals(9, rows.size)
        assertTrue(rows[3] is LyricsPresentationRow.InterludeRow)
        assertEquals(diag.longGaps[0], (rows[3] as LyricsPresentationRow.InterludeRow).gap)
        assertTrue(rows[7] is LyricsPresentationRow.InterludeRow)
        assertEquals(diag.longGaps[1], (rows[7] as LyricsPresentationRow.InterludeRow).gap)

        // Active line indices map accurately around inserted interlude rows
        assertEquals(0, LyricsEngine.lineIndexToPresentationRow(rows, 0))
        assertEquals(2, LyricsEngine.lineIndexToPresentationRow(rows, 2))
        assertEquals(4, LyricsEngine.lineIndexToPresentationRow(rows, 3))
        assertEquals(6, LyricsEngine.lineIndexToPresentationRow(rows, 5))
        assertEquals(8, LyricsEngine.lineIndexToPresentationRow(rows, 6))
        assertEquals(-1, LyricsEngine.lineIndexToPresentationRow(rows, -1))
        assertEquals(-1, LyricsEngine.lineIndexToPresentationRow(rows, 99))
    }

    @Test
    fun find_active_interlude_tracks_gaps_6s_or_more_with_clamped_progress() {
        val track = MinkoiCatalog.tracks.first()
        val doc = LyricsDocument(
            trackId = track.id,
            title = track.name,
            artist = track.artist,
            syncLevel = LyricsSyncLevel.Line,
            source = "test",
            confidence = "verified",
            lines = listOf(
                LyricLine(5_000L, 10_000L, "A", "", "", hasExplicitEnd = true),
                // 4s gap (< 6s) -> no active interlude
                LyricLine(14_000L, 18_000L, "B", "", "", hasExplicitEnd = true),
                // 10s gap (18_000 -> 28_000) -> active interlude
                LyricLine(28_000L, 32_000L, "C", "", "", hasExplicitEnd = true),
            ),
        )

        // During sung line -> null
        assertNull(LyricsEngine.findActiveInterlude(doc, 7_000L))
        // During < 6s gap -> null
        assertNull(LyricsEngine.findActiveInterlude(doc, 12_000L))
        // Within 500ms tail after line end -> findActiveLineIndex is still 1, so null
        assertNull(LyricsEngine.findActiveInterlude(doc, 18_300L))
        // Midpoint of 18_000..28_000 gap -> active interlude at progress 0.5f
        val active = assertNotNull(LyricsEngine.findActiveInterlude(doc, 23_000L))
        assertEquals(1, active.afterLineIndex)
        assertEquals(18_000L, active.startMs)
        assertEquals(28_000L, active.endMs)
        assertEquals(0.5f, active.progress, 0.001f)
        // Exact boundary at next line start -> null
        assertNull(LyricsEngine.findActiveInterlude(doc, 28_000L))
    }

    @Test
    fun overlapping_duet_lines_and_export_extension_match_55() {
        val track = MinkoiCatalog.tracks.first()
        val duetDoc = LyricsDocument(
            trackId = track.id,
            title = track.name,
            artist = track.artist,
            syncLevel = LyricsSyncLevel.Word,
            source = "test",
            confidence = "explicit-elrc",
            lines = listOf(
                LyricLine(10_000L, 16_000L, "Lead", "", "", hasExplicitEnd = true),
                LyricLine(12_000L, 17_000L, "Harmony", "", "", hasExplicitEnd = true),
                LyricLine(18_000L, 21_000L, "Next", "", "", hasExplicitEnd = true),
            ),
        )

        // At 14_000ms, activeLineIndex = 1, line 0 also spans 10_000..16_000 -> overlapping = {0}
        assertEquals(setOf(0), LyricsEngine.findOverlappingLineIndices(duetDoc, 14_000L, activeLineIndex = 1))
        assertEquals(emptySet(), LyricsEngine.findOverlappingLineIndices(duetDoc, 19_000L, activeLineIndex = 2))

        assertEquals("elrc", LyricsEngine.exportExtensionFor(duetDoc))
        assertEquals("elrc", LyricsEngine.exportExtensionFor(duetDoc.copy(syncLevel = LyricsSyncLevel.Syllable)))
        assertEquals("lrc", LyricsEngine.exportExtensionFor(duetDoc.copy(syncLevel = LyricsSyncLevel.Line)))
        assertEquals("lrc", LyricsEngine.exportExtensionFor(duetDoc.copy(syncLevel = LyricsSyncLevel.Plain)))
    }

    @Test
    fun legacy_v2_offset_and_custom_parsers_extract_composite_keys_fallback_to_id_and_never_throw() {
        val track1 = MinkoiCatalog.tracks.first { it.id == 1 }
        val key1 = LyricsEngine.legacyV2TrackKey(track1)
        assertEquals("v2::1::cover::music/alya_01_Kawaikute_Gomen.mp3", key1)

        // Composite key wins over legacy ID-only key (including explicit 0f reset!)
        val offsetsJson = """
            {
              "1": 3.5,
              "$key1": 0.0
            }
        """.trimIndent()
        assertEquals(0.0f, LyricsEngine.parseLegacyV2Offset(offsetsJson, track1))

        // Clamp out-of-range offsets strictly to [-15f, +15f]
        val clampedOffsetsJson = """{ "$key1": 24.5 }"""
        assertEquals(15.0f, LyricsEngine.parseLegacyV2Offset(clampedOffsetsJson, track1))
        val clampedNegJson = """{ "1": -28.0 }"""
        assertEquals(-15.0f, LyricsEngine.parseLegacyV2Offset(clampedNegJson, track1))

        // Composite key custom object { rawText } wins over ID-only string
        val customObjJson = """
            {
              "1": "[00:01.00] Old fallback",
              "$key1": {
                "schemaVersion": 2,
                "trackId": 1,
                "rawText": "[00:03.11] 可愛くてごめん",
                "format": "lrc",
                "updatedAt": 1700000000000
              }
            }
        """.trimIndent()
        assertEquals("[00:03.11] 可愛くてごめん", LyricsEngine.parseLegacyV2Custom(customObjJson, track1))

        // ID-only raw string fallback works when composite key is absent
        val customLegacyStrJson = """{ "1": "[00:01.00] Legacy raw string" }"""
        assertEquals("[00:01.00] Legacy raw string", LyricsEngine.parseLegacyV2Custom(customLegacyStrJson, track1))

        // Blank rawText returns null cleanly
        val blankCustomJson = """{ "$key1": { "rawText": "   " } }"""
        assertNull(LyricsEngine.parseLegacyV2Custom(blankCustomJson, track1))

        // Missing or malformed JSON returns null without throwing
        assertNull(LyricsEngine.parseLegacyV2Offset(null, track1))
        assertNull(LyricsEngine.parseLegacyV2Offset("{broken-json", track1))
        assertNull(LyricsEngine.parseLegacyV2Offset("[1, 2, 3]", track1))
        assertNull(LyricsEngine.parseLegacyV2Custom(null, track1))
        assertNull(LyricsEngine.parseLegacyV2Custom("{broken-json", track1))
        assertNull(LyricsEngine.parseLegacyV2Custom("[]", track1))
    }
}
