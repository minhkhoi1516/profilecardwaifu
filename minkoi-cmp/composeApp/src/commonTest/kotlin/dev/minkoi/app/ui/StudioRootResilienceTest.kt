package dev.minkoi.app.ui

import dev.minkoi.app.data.LyricsSyncLevel
import dev.minkoi.app.data.MinkoiCatalog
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
}
