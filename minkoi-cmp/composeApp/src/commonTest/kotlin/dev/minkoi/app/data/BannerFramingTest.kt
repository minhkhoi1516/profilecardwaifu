package dev.minkoi.app.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class BannerFramingTest {
    @Test
    fun audited_faces_remain_visible_across_viewport_shapes() {
        var checked = 0
        for (persona in MinkoiCatalog.personas) {
            for (url in persona.pcBanners + persona.phoneBanners) {
                val face = assertNotNull(bannerFace(url), url)
                val portrait = "/phone/" in url
                val sourceWidth = when {
                    !portrait -> 3840f
                    MinkoiCatalog.hasNativeBannerPool(url) -> 1772f
                    else -> 2160f
                }
                val sourceHeight = if (portrait) 3840f else 2160f
                val viewports = if (portrait) {
                    listOf(390f to 844f, 320f to 1100f, 768f to 1024f)
                } else {
                    listOf(861f to 1200f, 1280f to 960f, 1920f to 1080f, 844f to 390f, 5120f to 1440f)
                }
                for ((width, height) in viewports) {
                    val frame = protectedBannerFrame(sourceWidth, sourceHeight, width, height, face)
                    val left = frame.left + frame.width * face.left / 1000f
                    val right = frame.left + frame.width * face.right / 1000f
                    val top = frame.top + frame.height * face.top / 1000f
                    val bottom = frame.top + frame.height * face.bottom / 1000f
                    assertTrue(left >= -.01f && right <= width + .01f, "$url at $width×$height")
                    assertTrue(top >= -.01f && bottom <= height + .01f, "$url at $width×$height")
                }
                checked++
            }
        }
        assertEquals(211, checked)
    }

    @Test
    fun centered_cover_is_preserved_when_face_already_fits() {
        val frame = protectedBannerFrame(1600f, 900f, 1200f, 900f, BannerFace(300, 200, 600, 500))
        assertEquals(BannerFrame(-200f, 0f, 1600f, 900f), frame)
    }
}
