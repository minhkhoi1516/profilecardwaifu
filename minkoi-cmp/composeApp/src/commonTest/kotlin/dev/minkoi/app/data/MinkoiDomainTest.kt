package dev.minkoi.app.data

import kotlin.test.*

class MinkoiDomainTest {
    @Test fun catalog_has_exact_8_personas_34_tracks_and_mahiru_vocals_first() {
        assertEquals(8, MinkoiCatalog.personas.size)
        assertEquals(34, MinkoiCatalog.tracks.size)
        assertEquals(listOf(15, 18), MinkoiCatalog.personaByKey("alya").let { listOf(it.pcBanners.size, it.phoneBanners.size) })
        assertEquals(listOf(10, 15), MinkoiCatalog.personaByKey("nakanomiku").let { listOf(it.pcBanners.size, it.phoneBanners.size) })
        val mahiruIds = MinkoiCatalog.filteredTracks("mahiru", emptySet()).map { it.id }
        assertEquals(listOf(5, 6, 32, 33, 34, 7, 8, 9, 10, 11), mahiruIds)
        assertEquals(listOf(60, 250, 1000, 4000, 12000), MinkoiCatalog.eqBandFreqsHz.toList())
        assertEquals(6, MinkoiCatalog.eqPresets.size)
        assertEquals(7, MinkoiCatalog.speedPresets.size)
        assertEquals("track", MinkoiCatalog.sleepOptions.last().id)
    }

    @Test fun removing_last_favorite_falls_back_from_favorites_filter_to_all() {
        assertEquals("all", MinkoiCatalog.resolveActiveFilterAfterFavoriteRemoval("favorites", 0))
        assertEquals("favorites", MinkoiCatalog.resolveActiveFilterAfterFavoriteRemoval("favorites", 1))
        assertEquals("alya", MinkoiCatalog.resolveActiveFilterAfterFavoriteRemoval("alya", 0))
    }

    @Test fun banner_shuffle_bag_avoids_immediate_repeats_and_cross_orientation_masters() {
        val pool = listOf("assets/banners/alya/pc/02.webp", "assets/banners/alya/pc/03.webp", "assets/banners/alya/pc/04.webp")
        val bag = BannerShuffleBag(pool, MinkoiBannerMasters::masterOf) { 0.0 }
        val first = assertNotNull(bag.peek(recentMasters = listOf("alya/pc/02")))
        assertNotEquals("assets/banners/alya/pc/02.webp", first.src)
        assertTrue(bag.commit(first))
        val second = assertNotNull(bag.peek(recentMasters = listOf(MinkoiBannerMasters.masterOf(first.src))))
        assertNotEquals(first.src, second.src)
    }

    @Test fun lyrics_parser_roundtrips_lrc_elrc_ttml_and_trilingual_json() {
        val track = MinkoiCatalog.tracks.first()
        val lrc = "[00:03.11] 私が私の事を愛して || Em yêu chính bản thân mình"
        val docLrc = LyricsEngine.parseAuto(lrc, track, "custom-lrc")
        assertEquals(LyricsSyncLevel.Line, docLrc.syncLevel)
        assertEquals(3110L, docLrc.lines.single().startMs)
        assertEquals("Em yêu chính bản thân mình", docLrc.lines.single().vi)

        val elrc = "[00:12.50]<00:12.50>君<00:12.90>の<00:13.30>こと<00:13.90>"
        val docElrc = LyricsEngine.parseAuto(elrc, track, "custom-elrc")
        assertTrue(docElrc.syncLevel == LyricsSyncLevel.Word || docElrc.syncLevel == LyricsSyncLevel.Syllable)
        assertEquals(3, docElrc.lines.single().tokens.count { !it.isWhitespace })

        val ttml = """<tt xmlns="http://www.w3.org/ns/ttml"><body begin="00:00.00"><div><p begin="00:05.00" end="00:08.00"><span begin="00:05.00" end="00:06.50">星</span><span begin="00:06.50" end="00:08.00">空</span></p></div></body></tt>"""
        val docTtml = LyricsEngine.parseAuto(ttml, track, "custom-ttml")
        assertEquals(5000L, docTtml.lines.single().startMs)
        assertEquals("星空", docTtml.lines.single().jp)

        val exportedJson = LyricsEngine.exportJson(docLrc)
        val reparsed = LyricsEngine.parseAuto(exportedJson, track, "custom-json")
        assertEquals(docLrc.lines.single().jp, reparsed.lines.single().jp)
        assertEquals(docLrc.lines.single().vi, reparsed.lines.single().vi)
    }

    @Test fun track_14_policy_guard_enforces_instrumental_in_playback_even_with_draft_lines() {
        val track14 = MinkoiCatalog.tracks.first { it.id == 14 }
        val draftDoc = LyricsDocument(
            trackId = 14, title = track14.name, artist = track14.artist,
            syncLevel = LyricsSyncLevel.Line, source = "user-supplied", confidence = "draft",
            lines = listOf(LyricLine(27000L, 38000L, "花がおる季節", "hana gaoru kisetsu", "Mùa hoa nở")),
        )
        val guarded = LyricsEngine.applyTrack14PolicyGuard(track14, draftDoc)
        assertEquals(LyricsSyncLevel.Instrumental, guarded.syncLevel)
        assertTrue(guarded.isInstrumental)
        assertTrue(guarded.lines.isEmpty())
        assertNull(LyricsEngine.peekLineAt(guarded, 30.0, 0f, LyricsLayerMode.All))
    }

    @Test fun tap_to_sync_diagnostics_and_zen_breathing_match_55_formulas() {
        val offset = LyricsEngine.computeTapToSyncOffsetSec(lineStartMs = 15_000L, audioCurrentSec = 14.2, docOffsetMs = 0L)
        assertEquals(0.8f, offset, 0.01f)
        val track = MinkoiCatalog.tracks.first()
        val badDoc = LyricsDocument(
            trackId = 1, title = track.name, artist = track.artist,
            syncLevel = LyricsSyncLevel.Line, source = "test", confidence = "draft",
            lines = listOf(
                LyricLine(20_000L, 22_000L, "A", "", "", hasExplicitEnd = true),
                LyricLine(10_000L, 12_000L, "B", "", "", hasExplicitEnd = true),
            ),
        )
        val diag = LyricsEngine.analyzeDiagnostics(badDoc, track, 215.0)
        assertEquals("error", diag.status)
        assertTrue(diag.errors.isNotEmpty())
        val breatheDoc = LyricsDocument(
            trackId = 1, title = track.name, artist = track.artist,
            syncLevel = LyricsSyncLevel.Line, source = "test", confidence = "verified",
            lines = listOf(
                LyricLine(10_000L, 12_000L, "Line 1", "", "", hasExplicitEnd = true, endTimingSource = "explicit"),
                LyricLine(16_000L, 19_000L, "Line 2", "", "", hasExplicitEnd = true, endTimingSource = "explicit"),
            ),
        )
        assertEquals(ZenBreathingPhase.TailHold, LyricsEngine.computeZenBreathing(breatheDoc, 12_200L).phase)
        assertEquals(ZenBreathingPhase.BreathingOut, LyricsEngine.computeZenBreathing(breatheDoc, 12_500L).phase)
    }
}
