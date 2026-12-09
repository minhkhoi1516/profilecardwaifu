package dev.minkoi.app.ui

import dev.minkoi.app.data.LyricsSyncLevel
import dev.minkoi.app.data.MinkoiCatalog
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
}
