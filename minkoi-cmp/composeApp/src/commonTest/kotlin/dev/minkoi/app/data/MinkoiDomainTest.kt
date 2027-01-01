package dev.minkoi.app.data

import kotlin.test.*

class MinkoiDomainTest {
    @Test fun catalog_has_twelve_personas_117_tracks_and_mahiru_vocals_first() {
        assertEquals(12, MinkoiCatalog.personas.size)
        assertEquals(117, MinkoiCatalog.tracks.size)
        assertEquals(listOf(15, 18), MinkoiCatalog.personaByKey("alya").let { listOf(it.pcBanners.size, it.phoneBanners.size) })
        assertEquals(listOf(10, 15), MinkoiCatalog.personaByKey("nakanomiku").let { listOf(it.pcBanners.size, it.phoneBanners.size) })
        assertEquals(listOf(61, 59), MinkoiCatalog.personaByKey("chinatsu").let { listOf(it.pcBanners.size, it.phoneBanners.size) })
        assertEquals(listOf(27, 11), MinkoiCatalog.personaByKey("kubo").let { listOf(it.pcBanners.size, it.phoneBanners.size) })
        val mahiruIds = MinkoiCatalog.filteredTracks("mahiru", emptySet()).map { it.id }
        assertEquals(listOf(5, 6, 32, 33, 34, 7, 8, 9, 10, 11), mahiruIds)
        assertEquals(117, MinkoiCatalog.displayPlaylist.size)
        assertEquals((35..50).toList(), MinkoiCatalog.filteredTracks("hoshinoruby", emptySet()).map { it.id })
        assertEquals((51..59).toList(), MinkoiCatalog.filteredTracks("yanamianna", emptySet()).map { it.id })
        assertEquals((60..85).toList(), MinkoiCatalog.filteredTracks("chinatsu", emptySet()).map { it.id })
        assertEquals((86..117).toList(), MinkoiCatalog.filteredTracks("kubo", emptySet()).map { it.id })
        assertEquals(
            MinkoiBannerMasters.masterOf("assets/banners/hoshinoruby/pc/03.webp"),
            MinkoiBannerMasters.masterOf("assets/banners/hoshinoruby/phone/11.webp"),
        )
        assertEquals(
            MinkoiBannerMasters.masterOf("assets/banners/chinatsu/pc/01.webp"),
            MinkoiBannerMasters.masterOf("assets/banners/chinatsu/phone/01.webp"),
        )
        assertEquals(
            MinkoiBannerMasters.masterOf("assets/banners/kubo/pc/01.webp"),
            MinkoiBannerMasters.masterOf("assets/banners/kubo/phone/01.webp"),
        )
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

    @Test fun tap_to_sync_diagnostics_and_zen_breathing_use_source_timing() {
        assertEquals(-15f, LyricsEngine.MIN_OFFSET_SEC)
        assertEquals(15f, LyricsEngine.MAX_OFFSET_SEC)
        val offset = LyricsEngine.computeTapToSyncOffsetSec(lineStartMs = 15_000L, audioCurrentSec = 14.2, docOffsetMs = 0L)
        assertEquals(0.8f, offset, 0.01f)
        val widePositive = LyricsEngine.computeTapToSyncOffsetSec(lineStartMs = 24_000L, audioCurrentSec = 10.0, docOffsetMs = 0L)
        assertEquals(14.0f, widePositive, 0.01f)
        val clampedHigh = LyricsEngine.computeTapToSyncOffsetSec(lineStartMs = 40_000L, audioCurrentSec = 10.0, docOffsetMs = 0L)
        assertEquals(15.0f, clampedHigh, 0.01f)
        val clampedLow = LyricsEngine.computeTapToSyncOffsetSec(lineStartMs = 5_000L, audioCurrentSec = 35.0, docOffsetMs = 0L)
        assertEquals(-15.0f, clampedLow, 0.01f)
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

    @Test fun zen_holds_until_the_last_overlapping_vocal_and_returns_at_the_next_cue() {
        val doc = LyricsDocument(
            trackId = 1, title = "", artist = "", syncLevel = LyricsSyncLevel.Word,
            source = "test", confidence = "verified",
            lines = listOf(
                LyricLine(1000L, 2400L, "Long voice", "", "", hasExplicitEnd = true,
                    tokens = listOf(LyricToken("voice", 2100L, 3100L))),
                LyricLine(1800L, 2500L, "Other voice", "", "", hasExplicitEnd = true),
                LyricLine(4800L, 6200L, "Next vocal", "", "", hasExplicitEnd = true),
            ),
        )
        assertEquals(0, LyricsEngine.computeZenBreathing(doc, 2900L).lineIndex)
        assertEquals(ZenBreathingPhase.Visible, LyricsEngine.computeZenBreathing(doc, 3100L).phase)
        assertEquals(ZenBreathingPhase.TailHold, LyricsEngine.computeZenBreathing(doc, 3300L).phase)
        assertEquals(ZenBreathingPhase.BreathingOut, LyricsEngine.computeZenBreathing(doc, 3340L).phase)
        assertEquals(2, LyricsEngine.computeZenBreathing(doc, 4800L).lineIndex)
    }

    @Test fun zen_never_guesses_a_vocal_end_but_respects_a_marked_interlude() {
        val doc = LyricsDocument(
            trackId = 1, title = "", artist = "", syncLevel = LyricsSyncLevel.Line,
            source = "test", confidence = "draft",
            lines = listOf(
                LyricLine(1000L, 2000L, "Start-only cue", "", "", endTimingSource = "estimated"),
                LyricLine(4500L, null, "Instrumental marker", "", "", isInterlude = true),
                LyricLine(7500L, 9000L, "Next vocal", "", "", hasExplicitEnd = true),
                LyricLine(9500L, null, "Short gap must stay smooth", "", ""),
            ),
        )
        val finalTail = LyricsEngine.computeZenBreathing(doc, 4400L)
        assertEquals(0, finalTail.lineIndex)
        assertEquals(ZenBreathingPhase.Visible, finalTail.phase)
        assertEquals(-1, LyricsEngine.computeZenBreathing(doc, 4500L).lineIndex)
        assertEquals(2, LyricsEngine.computeZenBreathing(doc, 7500L).lineIndex)
        assertEquals(ZenBreathingPhase.Visible, LyricsEngine.computeZenBreathing(doc, 9300L).phase)
    }

    @Test fun zen_long_gap_estimate_is_opt_in_and_keeps_short_gaps_visible() {
        val doc = LyricsDocument(
            trackId = 1, title = "", artist = "", syncLevel = LyricsSyncLevel.Line,
            source = "test", confidence = "draft",
            lines = listOf(
                LyricLine(1000L, null, "短い歌", "", ""),
                LyricLine(12000L, null, "次の歌", "", ""),
                LyricLine(18000L, null, "最後", "", ""),
            ),
        )
        assertEquals(ZenBreathingPhase.Visible, LyricsEngine.computeZenBreathing(doc, 7000L).phase)
        assertEquals(ZenBreathingPhase.TailHold, LyricsEngine.computeZenBreathing(doc, 6150L, true).phase)
        assertEquals(ZenBreathingPhase.BreathingOut, LyricsEngine.computeZenBreathing(doc, 7000L, true).phase)
        assertEquals(1, LyricsEngine.computeZenBreathing(doc, 12000L, true).lineIndex)
        assertEquals(ZenBreathingPhase.Visible, LyricsEngine.computeZenBreathing(doc, 17500L, true).phase)
    }

    @Test fun bundled_outro_hides_without_shortening_the_source_or_custom_lyrics() {
        val track = MinkoiCatalog.tracks.first { it.id == 53 }
        val doc = LyricsEngine.parseRepositoryTrackJson(
            """{"durationMs":234500,"lines":[{"startMs":188340,"jp":"歌"},{"startMs":230780,"jp":"♪","isInterlude":true}]}""",
            track,
        )
        assertEquals(230780L, doc.lines.first().endMs)
        assertNull(LyricsEngine.peekLineAt(doc, 200.0, 0f, LyricsLayerMode.All))
        assertEquals("歌", LyricsEngine.peekLineAt(doc, 200.0, -5f, LyricsLayerMode.All))
        assertEquals(0, LyricsEngine.computeZenBreathing(doc, 200000L, false).lineIndex)
        assertEquals(0, LyricsEngine.computeZenBreathing(doc.copy(isCustomImported = true), 200000L).lineIndex)
        assertEquals(-1, LyricsEngine.computeZenBreathing(doc, 234500L).lineIndex)
    }

    @Test fun bundled_break_suppresses_transcript_noise_then_resumes_on_seek() {
        val doc = LyricsEngine.parseRepositoryTrackJson(
            """{"lines":[{"startMs":147440,"endMs":150960,"jp":"誤"},
                {"startMs":150960,"endMs":154560,"jp":"誤"},{"startMs":158860,"jp":"歌"}]}""",
            MinkoiCatalog.tracks.first { it.id == 33 },
        )
        assertEquals(2, LyricsEngine.computeZenBreathing(doc, 158860L).lineIndex)
        assertNull(LyricsEngine.peekLineAt(doc, 150.96, 0f, LyricsLayerMode.All))
        assertEquals(-1, LyricsEngine.computeZenBreathing(doc, 148000L, false).lineIndex)
    }

    @Test fun bundled_sustained_phrase_is_not_cut_using_character_count() {
        val doc = LyricsEngine.parseRepositoryTrackJson(
            """{"lines":[{"startMs":163430,"jp":"ほら"},{"startMs":177730,"jp":"次"}]}""",
            MinkoiCatalog.tracks.first { it.id == 5 },
        )
        assertEquals(0, LyricsEngine.computeZenBreathing(doc, 177000L, true).lineIndex)
    }

    @Test fun zen_json_uses_a_valid_corrected_end_instead_of_the_old_inferred_boundary() {
        val track = MinkoiCatalog.tracks.first()
        val doc = LyricsEngine.parseAuto(
            """{"syncLevel":"line","lines":[
                {"sourceStartMs":1000,"endMs":9000,"correctedEndMs":4000,"endTimingSource":"next-line-boundary","hasExplicitEnd":false,"jp":"歌"},
                {"startMs":9000,"jp":"次"}]}""",
            track,
            "test",
        )
        assertEquals(4000L, doc.lines.first().endMs)
        assertEquals(ZenBreathingPhase.Visible, LyricsEngine.computeZenBreathing(doc, 3950L).phase)
        assertEquals(ZenBreathingPhase.BreathingOut, LyricsEngine.computeZenBreathing(doc, 4500L).phase)
    }

    @Test fun elrc_multi_word_span_preserves_word_tokens_and_whitespace() {
        val track = MinkoiCatalog.tracks.first()
        val elrc = "[00:12.00]<00:12.00>Hello world<00:13.50>"
        val doc = LyricsEngine.parseAuto(elrc, track, "custom-elrc")
        val tokens = doc.lines.single().tokens
        assertEquals(3, tokens.size)

        val hello = tokens[0]
        val space = tokens[1]
        val world = tokens[2]
        assertEquals("Hello", hello.text)
        assertFalse(hello.isWhitespace)
        assertEquals(12_000L, hello.startMs)
        assertEquals(13_500L, hello.endMs)

        assertEquals(" ", space.text)
        assertTrue(space.isWhitespace)
        assertNull(space.startMs)
        assertNull(space.endMs)

        assertEquals("world", world.text)
        assertFalse(world.isWhitespace)
        assertEquals(12_000L, world.startMs)
        assertEquals(13_500L, world.endMs)

        val exported = LyricsEngine.exportLrc(doc)
        val reparsed = LyricsEngine.parseAuto(exported, track, "custom-elrc")
        assertEquals(listOf("Hello", "world"), reparsed.lines.single().tokens.filter { !it.isWhitespace }.map { it.text })
        assertTrue(reparsed.lines.single().tokens.filter { !it.isWhitespace }.all { it.startMs == 12_000L && it.endMs == 13_500L })
    }

    @Test fun json_reader_rejects_trailing_non_whitespace_so_bracketed_lrc_is_not_misdetected_as_json() {
        val track = MinkoiCatalog.tracks.first()
        val bracketedLrc = "[0]\n[00:12.00] Line one"
        assertEquals("lrc", LyricsEngine.detectFormat(bracketedLrc))
        val doc = LyricsEngine.parseAuto(bracketedLrc, track, "custom-lrc")
        assertEquals(LyricsSyncLevel.Line, doc.syncLevel)
        assertEquals(12_000L, doc.lines.single().startMs)
        assertEquals("Line one", doc.lines.single().romaji)

        val trailingJson = """{ "lines": [] } trailing"""
        assertEquals("plain", LyricsEngine.detectFormat(trailingJson))
    }

    @Test fun token_derived_line_timing_sorts_and_propagates_next_line_boundary_end_ms() {
        val track = MinkoiCatalog.tracks.first()
        val ttml = """<tt xmlns="http://www.w3.org/ns/ttml"><body><div><p><span begin="00:10.00" end="00:12.00">B</span></p><p><span begin="00:05.00">A1</span><span begin="00:06.00">A2</span></p></div></body></tt>"""
        val ttmlDoc = LyricsEngine.parseAuto(ttml, track, "custom-ttml")
        assertTrue(ttmlDoc.syncLevel == LyricsSyncLevel.Syllable || ttmlDoc.syncLevel == LyricsSyncLevel.Word)
        assertEquals(2, ttmlDoc.lines.size)
        val firstTtml = ttmlDoc.lines[0]
        val secondTtml = ttmlDoc.lines[1]
        assertEquals(5_000L, firstTtml.startMs)
        assertEquals(10_000L, firstTtml.endMs)
        assertEquals("next-line-boundary", firstTtml.endTimingSource)
        assertFalse(firstTtml.hasExplicitEnd)
        assertEquals(10_000L, firstTtml.tokens.last().endMs)
        assertEquals(10_000L, secondTtml.startMs)
        assertEquals(12_000L, secondTtml.endMs)

        val json = """
            {
              "lines": [
                { "tokens": [ { "text": "Two", "startMs": 8000, "endMs": 9500 } ] },
                { "tokens": [ { "text": "One", "startMs": 3000 } ] }
              ]
            }
        """.trimIndent()
        val jsonDoc = LyricsEngine.parseAuto(json, track, "custom-json")
        assertEquals(LyricsSyncLevel.Word, jsonDoc.syncLevel)
        assertEquals(3_000L, jsonDoc.lines[0].startMs)
        assertEquals(8_000L, jsonDoc.lines[0].endMs)
        assertEquals("next-line-boundary", jsonDoc.lines[0].endTimingSource)
        assertEquals(8_000L, jsonDoc.lines[0].tokens.single().endMs)
        assertEquals(8_000L, jsonDoc.lines[1].startMs)
        assertEquals(9_500L, jsonDoc.lines[1].endMs)
    }

    @Test fun elrc_trailing_multi_word_span_without_closing_tag_backfills_line_end() {
        val track = MinkoiCatalog.tracks.first()
        val withNextLine = "[00:12.00]<00:12.00>Hello world\n[00:15.00]Next line"
        val docNext = LyricsEngine.parseAuto(withNextLine, track, "custom-elrc")
        val lineWords = docNext.lines[0].tokens.filter { !it.isWhitespace }
        assertEquals(listOf("Hello", "world"), lineWords.map { it.text })
        assertTrue(lineWords.all { it.startMs == 12_000L && it.endMs == 15_000L })

        val singleTrailing = "[00:12.00]<00:12.00>Hello world"
        val docSingle = LyricsEngine.parseAuto(singleTrailing, track, "custom-elrc")
        val singleWords = docSingle.lines.single().tokens.filter { !it.isWhitespace }
        assertEquals(listOf("Hello", "world"), singleWords.map { it.text })
        assertTrue(singleWords.all { it.startMs == 12_000L && it.endMs == track.durationMs })
    }
}
