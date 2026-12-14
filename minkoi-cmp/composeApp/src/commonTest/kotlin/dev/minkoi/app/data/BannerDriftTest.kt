package dev.minkoi.app.data

import dev.minkoi.app.effects.bannerDriftTransform
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class BannerDriftTest {
    @Test
    fun drift_is_continuous_and_returns_to_its_start() {
        val frame = BannerFrame(-40f, 0f, 800f, 600f)
        val face = BannerFace(250, 150, 700, 510)
        val start = bannerDriftTransform(frame, face, 720f, 600f, 0f)
        val middle = bannerDriftTransform(frame, face, 720f, 600f, .5f)
        val end = bannerDriftTransform(frame, face, 720f, 600f, 1f)

        assertNotEquals(start.scale, middle.scale)
        assertEquals(start.scale, end.scale, .001f)
        assertEquals(start.x, end.x, .001f)
        assertEquals(start.y, end.y, .001f)
    }

    @Test
    fun drift_preserves_face_visibility_and_never_exposes_an_edge_of_a_cover_crop() {
        val viewports = listOf(320f to 932f, 430f to 800f, 1920f to 1080f, 2560f to 720f)
        for (persona in MinkoiCatalog.personas) {
            for (url in persona.pcBanners + persona.phoneBanners) {
                val face = requireNotNull(bannerFace(url))
                val sourceWidth = if ("/phone/" in url) 2160f else 3840f
                val sourceHeight = if ("/phone/" in url) 3840f else 2160f
                for ((width, height) in viewports) {
                    val frame = protectedBannerFrame(sourceWidth, sourceHeight, width, height, face)
                    for (step in 0..11) {
                        val motion = bannerDriftTransform(frame, face, width, height, step / 12f, zenProgress = 1f)
                        val left = (frame.left - width / 2f) * motion.scale + width / 2f + motion.x
                        val top = (frame.top - height / 2f) * motion.scale + height / 2f + motion.y
                        val imageWidth = frame.width * motion.scale
                        val imageHeight = frame.height * motion.scale
                        assertTrue(left + imageWidth * face.left / 1000f >= -.01f, url)
                        assertTrue(top + imageHeight * face.top / 1000f >= -.01f, url)
                        assertTrue(left + imageWidth * face.right / 1000f <= width + .01f, url)
                        assertTrue(top + imageHeight * face.bottom / 1000f <= height + .01f, url)
                        if (frame.width >= width - .01f) {
                            assertTrue(left <= .01f && left + imageWidth >= width - .01f, url)
                        }
                        if (frame.height >= height - .01f) {
                            assertTrue(top <= .01f && top + imageHeight >= height - .01f, url)
                        }
                    }
                }
            }
        }
    }
}
