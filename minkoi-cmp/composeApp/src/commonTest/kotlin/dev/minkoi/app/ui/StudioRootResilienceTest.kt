package dev.minkoi.app.ui

import dev.minkoi.app.data.LyricsSyncLevel
import dev.minkoi.app.data.MinkoiCatalog
import dev.minkoi.app.data.MinkoiTrack
import dev.minkoi.app.ui.desktop.filterPlaylistTracksByQuery
import dev.minkoi.app.ui.desktop.normalizePlaylistSearchText
import dev.minkoi.app.ui.shared.sanitizeFiniteDouble
import dev.minkoi.app.ui.shared.sanitizeFiniteFloat
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StudioRootResilienceTest {
    @Test
    fun spaHtmlFallbackNeverThrowsForMissingTrackJson() {
        val track7 = MinkoiCatalog.tracks.first { it.id == 7 }
        val spaHtml = "<!doctype html><html><body><div id=\"compose-root\"></div></body></html>"
        val doc = parseRepositoryLyricsSafely(spaHtml, track7)
        assertEquals(LyricsSyncLevel.Instrumental, doc.syncLevel)
        assertTrue(doc.isInstrumental)
        assertTrue(doc.lines.isEmpty())

        val track1 = MinkoiCatalog.tracks.first { it.id == 1 }
        val docVocal = parseRepositoryLyricsSafely(spaHtml, track1)
        assertEquals(LyricsSyncLevel.Unavailable, docVocal.syncLevel)
        assertFalse(docVocal.isInstrumental)
        assertTrue(docVocal.lines.isEmpty())
    }

    @Test
    fun malformedCustomStorageNeverThrowsAndFallsBackCleanly() {
        val track1 = MinkoiCatalog.tracks.first { it.id == 1 }
        val doc = parseCustomLyricsSafely("{malformed-json", track1)
        assertEquals(track1.id, doc.trackId)
        assertTrue(doc.lines.isEmpty() || doc.syncLevel == LyricsSyncLevel.Plain)
    }

    @Test
    fun track14PolicyGuardEnforcedOnRepositoryJsonEvenWhenLinesPresent() {
        val track14 = MinkoiCatalog.tracks.first { it.id == 14 }
        val repoJsonWithDraftLines = """
            {
              "trackId": 14,
              "title": "ひとひら (Hitohira)",
              "artist": "原田萌喜",
              "source": "user-supplied:lyric.txt",
              "lines": [
                { "startMs": 1000, "endMs": 4000, "jp": "テスト", "romaji": "tesuto", "vi": "thử" }
              ]
            }
        """.trimIndent()
        val repoDoc = parseRepositoryLyricsSafely(repoJsonWithDraftLines, track14)
        assertEquals(LyricsSyncLevel.Instrumental, repoDoc.syncLevel)
        assertTrue(repoDoc.isInstrumental)
        assertTrue(repoDoc.lines.isEmpty())

        val customDoc = parseCustomLyricsSafely(repoJsonWithDraftLines, track14)
        assertTrue(customDoc.isCustomImported)
        assertEquals(1, customDoc.lines.size)
    }

    @Test
    fun sanitizeFavoriteTrackIdsStripsStaleIdsAndTriggersFavoritesFilterFallback() {
        val staleOnly = sanitizeFavoriteTrackIds(setOf(-1, 0, 999, 10_000))
        assertTrue(staleOnly.isEmpty())
        assertEquals(
            "all",
            MinkoiCatalog.resolveActiveFilterAfterFavoriteRemoval("favorites", staleOnly.size),
        )

        val mixed = sanitizeFavoriteTrackIds(setOf(1, 999, 14, 404))
        assertEquals(setOf(1, 14), mixed)
        assertEquals(
            "favorites",
            MinkoiCatalog.resolveActiveFilterAfterFavoriteRemoval("favorites", mixed.size),
        )
    }

    @Test
    fun shortcutGateBlocksTypingWhenDomOrComposeInputFocusedButAllowsEscape() {
        val hijackableKeys = listOf("z", "Z", "j", "k", "1", "8", " ", "Spacebar", "m", "s", "r", "ArrowLeft", "ArrowRight")

        for (key in hijackableKeys) {
            assertFalse(
                shouldHandleGlobalShortcut(key = key, ctrlOrMeta = false, domInInput = true, composeTextInputFocused = false),
                "Key '$key' must not hijack when DOM input is focused",
            )
            assertFalse(
                shouldHandleGlobalShortcut(key = key, ctrlOrMeta = false, domInInput = false, composeTextInputFocused = true),
                "Key '$key' must not hijack when Compose text input is focused",
            )
            assertFalse(
                shouldHandleGlobalShortcut(key = key, ctrlOrMeta = false, domInInput = true, composeTextInputFocused = true),
                "Key '$key' must not hijack when both inputs are focused",
            )
            assertTrue(
                shouldHandleGlobalShortcut(key = key, ctrlOrMeta = false, domInInput = false, composeTextInputFocused = false),
                "Key '$key' should be handled when unfocused",
            )
            assertFalse(
                shouldHandleGlobalShortcut(key = key, ctrlOrMeta = true, domInInput = false, composeTextInputFocused = false),
                "Key '$key' with Ctrl/Meta must never be hijacked",
            )
        }

        // Escape must STILL dismiss editor/overlay cleanly even while focused inside an input.
        assertTrue(shouldHandleGlobalShortcut(key = "Escape", ctrlOrMeta = false, domInInput = true, composeTextInputFocused = false))
        assertTrue(shouldHandleGlobalShortcut(key = "Escape", ctrlOrMeta = false, domInInput = false, composeTextInputFocused = true))
        assertTrue(shouldHandleGlobalShortcut(key = "Escape", ctrlOrMeta = false, domInInput = true, composeTextInputFocused = true))
        assertFalse(shouldHandleGlobalShortcut(key = "Escape", ctrlOrMeta = true, domInInput = false, composeTextInputFocused = false))
    }

    @Test
    fun finiteSanitizationHelpersNeverReturnNaNOrThrowOnRoundToInt() {
        val nanFloat = sanitizeFiniteFloat(Float.NaN, -12f, 12f, 0f)
        val posInfFloat = sanitizeFiniteFloat(Float.POSITIVE_INFINITY, 0.55f, 1.40f, 1.0f)
        val negInfFloat = sanitizeFiniteFloat(Float.NEGATIVE_INFINITY, 0f, 100f, 45f)
        val nanFallback = sanitizeFiniteFloat(Float.NaN, 0f, 100f, Float.NaN)

        assertTrue(nanFloat.isFinite())
        assertEquals(0, nanFloat.roundToInt())
        assertTrue(posInfFloat.isFinite())
        assertEquals(100, (posInfFloat * 100f).roundToInt())
        assertTrue(negInfFloat.isFinite())
        assertEquals(45, negInfFloat.roundToInt())
        assertTrue(nanFallback.isFinite())
        assertEquals(0, nanFallback.roundToInt())

        val nanDouble = sanitizeFiniteDouble(Double.NaN, 0.0, 240.0, 0.0)
        val infDouble = sanitizeFiniteDouble(Double.POSITIVE_INFINITY, 0.0, 240.0, 12.5)
        assertTrue(nanDouble.isFinite())
        assertEquals(0.0, nanDouble)
        assertTrue(infDouble.isFinite())
        assertEquals(12.5, infDouble)
    }

    @Test
    fun explicitEmptyCustomLyricsStorageNeverResurrectsLegacyV2Entry() {
        val track1 = MinkoiCatalog.tracks.first { it.id == 1 }
        val legacyKey = dev.minkoi.app.data.LyricsEngine.legacyV2TrackKey(track1)
        val legacyJson = """
            {
              "1": "[00:01.00] stale id-only",
              "$legacyKey": { "schemaVersion": 2, "rawText": "[00:03.11] 可愛くてごめん" }
            }
        """.trimIndent()

        // `""` = user explicitly reset to repository default -> legacy MUST NOT be resurrected.
        val reset = resolveStoredCustomLyrics(storedValue = "", legacyRawJson = legacyJson, track = track1)
        assertTrue(reset.explicitlyReset, "Empty stored value must be treated as an explicit reset")
        assertFalse(reset.migratedFromLegacy, "Explicit reset must never migrate legacy lyrics")
        assertEquals(null, reset.rawText)
        assertEquals(null, resolveCustomLyricsRawText(storedValue = "", legacyRawJson = legacyJson, track = track1))

        // Whitespace-only behaves identically to an explicit reset.
        val blank = resolveStoredCustomLyrics(storedValue = "   ", legacyRawJson = legacyJson, track = track1)
        assertTrue(blank.explicitlyReset)
        assertFalse(blank.migratedFromLegacy)
        assertEquals(null, blank.rawText)

        // `null` = absent key -> migrate the legacy V2 composite entry cleanly.
        val migrated = resolveStoredCustomLyrics(storedValue = null, legacyRawJson = legacyJson, track = track1)
        assertFalse(migrated.explicitlyReset, "Absent storage is NOT an explicit reset")
        assertTrue(migrated.migratedFromLegacy, "Absent storage must migrate legacy V2 lyrics")
        assertEquals("[00:03.11] 可愛くてごめん", migrated.rawText)

        // Existing wasm-era custom text always wins over legacy.
        val stored = resolveStoredCustomLyrics(
            storedValue = "[00:02.00] wasm custom",
            legacyRawJson = legacyJson,
            track = track1,
        )
        assertFalse(stored.explicitlyReset)
        assertFalse(stored.migratedFromLegacy)
        assertEquals("[00:02.00] wasm custom", stored.rawText)

        // Absent wasm key with no legacy payload stays empty without throwing.
        val none = resolveStoredCustomLyrics(storedValue = null, legacyRawJson = null, track = track1)
        assertFalse(none.explicitlyReset)
        assertFalse(none.migratedFromLegacy)
        assertEquals(null, none.rawText)

        // Malformed legacy JSON is swallowed (never throws, never migrates).
        val malformed = resolveStoredCustomLyrics(storedValue = null, legacyRawJson = "{broken", track = track1)
        assertFalse(malformed.migratedFromLegacy)
        assertEquals(null, malformed.rawText)
    }

    @Test
    fun sliderFocusedShortcutGateDefersOnlyUnshiftedArrowHomeEndKeys() {
        // Unshifted navigation keys belong to the focused slider -> MUST defer.
        for (key in listOf("ArrowLeft", "ArrowRight", "Home", "End")) {
            assertFalse(
                shouldHandleGlobalShortcut(
                    key = key,
                    ctrlOrMeta = false,
                    domInInput = false,
                    composeTextInputFocused = false,
                    isSliderFocused = true,
                ),
                "Key '$key' must defer to the focused slider",
            )
            // With no slider focus the same keys stay global.
            assertTrue(
                shouldHandleGlobalShortcut(
                    key = key,
                    ctrlOrMeta = false,
                    domInInput = false,
                    composeTextInputFocused = false,
                    isSliderFocused = false,
                ),
                "Key '$key' must be global when no slider is focused",
            )
        }

        // Shift+Arrow (seek nudge) must still be handled even while the slider is focused.
        for (key in listOf("ArrowLeft", "ArrowRight")) {
            assertTrue(
                shouldHandleGlobalShortcut(
                    key = key,
                    ctrlOrMeta = false,
                    domInInput = false,
                    composeTextInputFocused = false,
                    isSliderFocused = true,
                    shift = true,
                ),
                "Shift+$key must still nudge the playhead while the slider is focused",
            )
        }

        // Every non-slider global key keeps working while a slider is focused.
        for (key in listOf(" ", "Spacebar", "z", "m", "j", "k", "1", "4", "8", "s", "r")) {
            assertTrue(
                shouldHandleGlobalShortcut(
                    key = key,
                    ctrlOrMeta = false,
                    domInInput = false,
                    composeTextInputFocused = false,
                    isSliderFocused = true,
                ),
                "Key '$key' must still be handled while a slider is focused",
            )
        }

        // Escape always wins, even over a focused slider.
        assertTrue(
            shouldHandleGlobalShortcut(
                key = "Escape",
                ctrlOrMeta = false,
                domInInput = false,
                composeTextInputFocused = false,
                isSliderFocused = true,
            ),
        )

        // Ctrl/Meta still disables everything, and text inputs still block non-Escape keys.
        assertFalse(
            shouldHandleGlobalShortcut(
                key = "ArrowLeft",
                ctrlOrMeta = true,
                domInInput = false,
                composeTextInputFocused = false,
                isSliderFocused = false,
                shift = true,
            ),
        )
        assertFalse(
            shouldHandleGlobalShortcut(
                key = "z",
                ctrlOrMeta = false,
                domInInput = true,
                composeTextInputFocused = false,
                isSliderFocused = true,
            ),
        )
    }

    @Test
    fun escapePrecedenceClearsPlaylistSearchAndClosesZenPaletteBeforeClosingContainers() {
        // Playlist: first Escape clears a non-empty query and KEEPS the playlist open.
        assertEquals(
            EscapeAction.ClearPlaylistSearch,
            resolveEscapeAction(
                playlistOpen = true,
                playlistSearchQuery = "kawa",
                isZenMode = false,
                isZenPaletteOpen = false,
            ),
        )
        // Playlist: second Escape (empty query) closes the playlist.
        assertEquals(
            EscapeAction.ClosePlaylist,
            resolveEscapeAction(
                playlistOpen = true,
                playlistSearchQuery = "",
                isZenMode = false,
                isZenPaletteOpen = false,
            ),
        )
        // Whitespace-only query still counts as empty -> close immediately.
        assertEquals(
            EscapeAction.ClosePlaylist,
            resolveEscapeAction(
                playlistOpen = true,
                playlistSearchQuery = "   ",
                isZenMode = false,
                isZenPaletteOpen = false,
            ),
        )

        // Zen: first Escape closes ONLY the palette strip.
        assertEquals(
            EscapeAction.CloseZenPalette,
            resolveEscapeAction(
                playlistOpen = false,
                playlistSearchQuery = "",
                isZenMode = true,
                isZenPaletteOpen = true,
            ),
        )
        // Zen: second Escape exits Zen mode.
        assertEquals(
            EscapeAction.ExitZen,
            resolveEscapeAction(
                playlistOpen = false,
                playlistSearchQuery = "",
                isZenMode = true,
                isZenPaletteOpen = false,
            ),
        )

        // Lyrics editor closes before any container-level behaviour.
        assertEquals(
            EscapeAction.CloseLyricsEditor,
            resolveEscapeAction(
                playlistOpen = false,
                playlistSearchQuery = "",
                isZenMode = false,
                isZenPaletteOpen = false,
                isLyricsEditorOpen = true,
            ),
        )

        // Zen palette wins over a stale playlist query when both are somehow open.
        assertEquals(
            EscapeAction.CloseZenPalette,
            resolveEscapeAction(
                playlistOpen = true,
                playlistSearchQuery = "x",
                isZenMode = true,
                isZenPaletteOpen = true,
            ),
        )

        // Nothing open -> no-op.
        assertEquals(
            EscapeAction.None,
            resolveEscapeAction(
                playlistOpen = false,
                playlistSearchQuery = "",
                isZenMode = false,
                isZenPaletteOpen = false,
            ),
        )
    }

    @Test
    fun bannerEvictionNeverEvictsActiveOrCrossfadeOutgoingKeys() {
        // LRU order is oldest -> newest; `f` is the active banner, `a` is the crossfade outgoing one.
        val lruOrder = listOf("a.png", "b.png", "c.png", "d.png", "e.png", "f.png")
        val activeKey = "f.png"
        val crossfadeOutgoingKey = "a.png"
        val protectedKeys = setOf(activeKey, crossfadeOutgoingKey)

        val evicted = selectBannerEvictionKeys(
            cacheKeysInLruOrder = lruOrder,
            cap = 4,
            protectedKeys = protectedKeys,
        )
        assertEquals(2, evicted.size, "6 entries at cap 4 must evict exactly 2")
        assertEquals(listOf("b.png", "c.png"), evicted)
        for (key in evicted) {
            assertFalse(key in protectedKeys, "Protected key '$key' must never be evicted")
        }

        // Under the cap -> nothing to evict.
        assertTrue(
            selectBannerEvictionKeys(
                cacheKeysInLruOrder = listOf("a.png", "b.png"),
                cap = 4,
                protectedKeys = setOf("a.png"),
            ).isEmpty(),
        )

        // Everything protected -> evict nothing rather than breaking a live bitmap.
        val allProtected = listOf("a.png", "b.png", "c.png", "d.png", "e.png", "f.png")
        val noneEvicted = selectBannerEvictionKeys(
            cacheKeysInLruOrder = allProtected,
            cap = 2,
            protectedKeys = allProtected.toSet(),
        )
        assertTrue(noneEvicted.isEmpty(), "No protected entry may be evicted")

        // Degenerate inputs are safe.
        assertTrue(selectBannerEvictionKeys(emptyList(), cap = 4, protectedKeys = emptySet()).isEmpty())
        assertTrue(selectBannerEvictionKeys(listOf("a.png"), cap = 0, protectedKeys = emptySet()).isEmpty())
        assertTrue(
            selectBannerEvictionKeys(
                cacheKeysInLruOrder = listOf("a.png", "b.png", "c.png"),
                cap = 4,
                protectedKeys = emptySet(),
            ).isEmpty(),
        )
    }

    @Test
    fun initialThemeResolutionMatchesBootScriptContract() {
        // No stored preference -> follow OS colour scheme.
        assertTrue(resolveInitialDarkTheme(savedTheme = null, systemLight = false))
        assertFalse(resolveInitialDarkTheme(savedTheme = null, systemLight = true))

        // Stored preference always wins, including legacy or arbitrary dark values.
        assertFalse(resolveInitialDarkTheme(savedTheme = "light", systemLight = false))
        assertTrue(resolveInitialDarkTheme(savedTheme = "dark", systemLight = true))
        assertTrue(resolveInitialDarkTheme(savedTheme = "sepia", systemLight = true))

        // Empty string behaves like an absent key, matching the inline boot script.
        assertTrue(resolveInitialDarkTheme(savedTheme = "", systemLight = false))
        assertFalse(resolveInitialDarkTheme(savedTheme = "", systemLight = true))
    }

    @Test
    fun storedVolumePercentRestoresCleanlyAndClampsCorruptValues() {
        assertEquals(45, parseStoredVolumePercent(null))
        assertEquals(45, parseStoredVolumePercent(""))
        assertEquals(45, parseStoredVolumePercent("not-a-number"))
        assertEquals(0, parseStoredVolumePercent("0"))
        assertEquals(73, parseStoredVolumePercent(" 73 "))
        assertEquals(0, parseStoredVolumePercent("-8"))
        assertEquals(100, parseStoredVolumePercent("150"))
    }

    @Test
    fun playlistSearchFoldsVietnameseDiacriticsCaseWidthAndTokens() {
        val synthetic = MinkoiTrack(
            id = 901,
            personaKey = "chinatsu",
            name = "Đêm Mùa Hạ (Yume)",
            artist = "Ca Sĩ",
            version = "cover",
            filePath = "music/test.mp3",
            durationLabel = "1:00",
            durationMs = 60_000L,
        )
        val list = listOf(synthetic)

        // Diacritic-insensitive title, uppercase and artist queries.
        assertEquals(1, filterPlaylistTracksByQuery(list, "dem mua ha").size)
        assertEquals(1, filterPlaylistTracksByQuery(list, "ĐÊM").size)
        assertEquals(1, filterPlaylistTracksByQuery(list, "ca si").size)

        // Multi-token queries may span title + persona owner.
        assertEquals(1, filterPlaylistTracksByQuery(list, "dem kano").size)

        // Full-width Latin input folds to ASCII, and unrelated queries return empty.
        assertEquals("yume", normalizePlaylistSearchText("Ｙｕｍｅ"))
        assertEquals(1, filterPlaylistTracksByQuery(list, "ｙｕｍｅ").size)
        assertTrue(filterPlaylistTracksByQuery(list, "khong khop").isEmpty())
        assertTrue(filterPlaylistTracksByQuery(list, "   ").size == 1)
    }
}

