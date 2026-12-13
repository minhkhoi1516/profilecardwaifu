package dev.minkoi.app.data

import dev.minkoi.app.effects.BannerBreezeMesh
import dev.minkoi.app.effects.bannerMotion
import dev.minkoi.app.effects.bannerMotionForUrl
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BannerBreezeTest {
    @Test
    fun motion_profile_is_read_from_legacy_and_native_asset_urls() {
        assertEquals(bannerMotion("alya"), bannerMotionForUrl("banners-4k/alya/pc/01.webp"))
        assertEquals(bannerMotion("umi"), bannerMotionForUrl("banners-4k/umi/phone/11.webp"))
        assertEquals(bannerMotion("hoshinoruby"), bannerMotionForUrl("assets/banners/hoshinoruby/phone/07.webp"))
        assertEquals(bannerMotion("yanamianna"), bannerMotionForUrl("assets/banners/yanamianna/pc/08.webp"))
    }

    @Test
    fun extreme_viewport_extension_covers_the_stage_without_moving_the_image_edge() {
        val frame = BannerFrame(30f, 0f, 340f, 1000f)
        val face = BannerFace(260, 190, 690, 500)
        val motion = bannerMotion("alya")
        val mesh = BannerBreezeMesh(frame, face, 1536, 3840, motion, viewportWidth = 400f, viewportHeight = 1000f)
        val still = mesh.vertices(null)
        val moving = mesh.vertices(.25f)

        val xs = still.positions.filterIndexed { index, _ -> index % 2 == 0 }
        assertEquals(0f, xs.min(), .001f)
        assertEquals(400f, xs.max(), .001f)
        for (i in still.positions.indices step 2) {
            if (still.positions[i] <= 30f || still.positions[i] >= 370f) {
                assertEquals(still.textureCoordinates[i], moving.textureCoordinates[i], .001f)
                assertEquals(still.textureCoordinates[i + 1], moving.textureCoordinates[i + 1], .001f)
            }
        }
    }

    @Test
    fun mesh_pins_faces_and_image_edges_while_other_regions_move() {
        val frame = BannerFrame(-40f, 0f, 800f, 600f)
        val face = BannerFace(250, 150, 700, 510)

        for (persona in MinkoiCatalog.personas) {
            val mesh = BannerBreezeMesh(frame, face, 1600, 1200, bannerMotion(persona.key))
            val first = mesh.vertices(0f)
            val second = mesh.vertices(.25f)
            assertContentEquals(first.positions, second.positions)
            assertContentEquals(first.indices, second.indices)
            var pinned = 0
            var moved = 0
            for (i in first.positions.indices step 2) {
                val x = (first.positions[i] - frame.left) / frame.width
                val y = (first.positions[i + 1] - frame.top) / frame.height
                val onEdge = x == 0f || x == 1f || y == 0f || y == 1f
                val onFace = x in 0.25f..0.70f && y in 0.15f..0.51f
                if (onEdge || onFace) {
                    assertEquals(x * 1600, second.textureCoordinates[i], .001f)
                    assertEquals(y * 1200, second.textureCoordinates[i + 1], .001f)
                    pinned++
                } else if (first.textureCoordinates[i] != second.textureCoordinates[i]) {
                    moved++
                }
            }
            assertTrue(pinned > 0)
            assertTrue(moved > 0)
        }
    }
}
