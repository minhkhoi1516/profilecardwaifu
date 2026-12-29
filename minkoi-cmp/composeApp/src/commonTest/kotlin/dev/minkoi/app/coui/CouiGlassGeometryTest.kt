package dev.minkoi.app.coui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Guards the GPU glass fast path: the shader may only take over shapes whose exact superellipse
 * contour it reproduces. Everything else (soft capsules, non-squircle shapes, degenerate sizes)
 * must keep falling back to the original path-based drawing.
 */
class CouiGlassGeometryTest {

    private val width = 360f
    private val height = 260f

    @Test
    fun squircle_resolves_to_its_exact_superellipse_parameters() {
        val shape = CouiSquircleShape(cornerRadius = 24.dp)
        val geometry = assertNotNull(
            resolveCouiSquircleGlassGeometry(shape, width, height, densityPx = 2f),
            "A plain squircle must use the GPU glass path",
        )
        // 24dp at density 2 = 48px.
        assertEquals(48f, geometry.radiusPx, 0.001f)
        // smoothing 0.6 -> ColorOS G2 exponent 2.5.
        assertEquals(2.5f, geometry.exponent, 0.001f)

        val densityOne = assertNotNull(resolveCouiSquircleGlassGeometry(shape, width, height, densityPx = 1f))
        assertEquals(24f, densityOne.radiusPx, 0.001f)
    }

    @Test
    fun radius_is_clamped_to_half_the_shorter_side() {
        // A radius past the half of the shorter side becomes fully rounded, which the path draws
        // as a `SoftCapsule` at smoothing 0.6; the shader now reproduces that contour too.
        val capsule = assertNotNull(
            resolveCouiSquircleGlassGeometry(CouiSquircleShape(cornerRadius = 500.dp), width, height, 1f),
        )
        assertTrue(capsule.isSoftCapsule, "Full-radius default smoothing must resolve as a soft capsule")
        assertEquals(180f, capsule.capsuleHalfLongPx, 0.001f)
        assertEquals(130f, capsule.capsuleHalfShortPx, 0.001f)
        assertEquals(1f, capsule.capsuleMix, 0.001f)
        assertTrue(!capsule.capsuleVertical)
        // With an explicit superellipse exponent (> capsule weight) the fully rounded shape is a
        // plain superellipse, so the shader takes it with the clamped radius.
        val geometry = assertNotNull(
            resolveCouiSquircleGlassGeometry(
                CouiSquircleShape(cornerRadius = 500.dp, smoothing = 3f),
                width, height, 1f,
            ),
        )
        assertEquals(130f, geometry.radiusPx, 0.001f)
        assertEquals(3f, geometry.exponent, 0.001f)
        assertTrue(!geometry.isSoftCapsule)
    }

    @Test
    fun soft_capsule_full_radius_resolves_to_the_capsule_contour() {
        // smoothing 0.6 with FullRadius uses `SoftCapsule` in the path; at or above the default
        // weight the capsule mix is pure (1.0) for any smoothing up to CapsuleWeight.
        val defaultBlend = assertNotNull(
            resolveCouiSquircleGlassGeometry(
                CouiSquircleShape(cornerRadius = CouiSquircleDefaults.FullRadius),
                width, height, densityPx = 1f,
            ),
        )
        assertTrue(defaultBlend.isSoftCapsule)
        assertEquals(1f, defaultBlend.capsuleMix, 0.001f)
        assertEquals(180f, defaultBlend.capsuleHalfLongPx, 0.001f)
        assertEquals(130f, defaultBlend.capsuleHalfShortPx, 0.001f)

        val pureCapsule = assertNotNull(
            resolveCouiSquircleGlassGeometry(
                CouiSquircleShape(
                    cornerRadius = CouiSquircleDefaults.FullRadius,
                    smoothing = CouiSquircleDefaults.CapsuleWeight,
                ),
                width, height, densityPx = 1f,
            ),
        )
        assertTrue(pureCapsule.isSoftCapsule)
        assertEquals(1f, pureCapsule.capsuleMix, 0.001f)

        // Below the default weight the contour blends between rounded-rect and pure capsule.
        val blended = assertNotNull(
            resolveCouiSquircleGlassGeometry(
                CouiSquircleShape(
                    cornerRadius = CouiSquircleDefaults.FullRadius,
                    smoothing = 0.3f,
                ),
                width, height, densityPx = 1f,
            ),
        )
        assertTrue(blended.isSoftCapsule)
        assertEquals(0.5f, blended.capsuleMix, 0.001f)

        // A pill whose height exceeds its width flips the long axis to vertical.
        val vertical = assertNotNull(
            resolveCouiSquircleGlassGeometry(
                CouiSquircleShape(cornerRadius = CouiSquircleDefaults.FullRadius),
                90f, 240f, densityPx = 1f,
            ),
        )
        assertTrue(vertical.isSoftCapsule)
        assertTrue(vertical.capsuleVertical)
        assertEquals(120f, vertical.capsuleHalfLongPx, 0.001f)
        assertEquals(45f, vertical.capsuleHalfShortPx, 0.001f)
    }

    @Test
    fun fully_rounded_without_smoothing_is_a_true_ellipse() {
        val geometry = assertNotNull(
            resolveCouiSquircleGlassGeometry(
                CouiSquircleShape(cornerRadius = CouiSquircleDefaults.FullRadius, smoothing = 0f),
                width, height, densityPx = 1f,
            ),
        )
        assertEquals(130f, geometry.radiusPx, 0.001f)
        assertEquals(2f, geometry.exponent, 0.001f)
    }

    @Test
    fun explicit_coloros_exponents_are_used_directly() {
        val geometry = assertNotNull(
            resolveCouiSquircleGlassGeometry(
                CouiSquircleShape(cornerRadius = 20.dp, smoothing = 4.5f),
                width, height, densityPx = 1f,
            ),
        )
        assertEquals(4.5f, geometry.exponent, 0.001f)
        assertTrue(geometry.exponent <= CouiSquircleDefaults.WeightMax)
    }

    @Test
    fun zero_radius_squircle_still_uses_the_shader_box_sdf() {
        val geometry = assertNotNull(
            resolveCouiSquircleGlassGeometry(CouiSquircleShape(cornerRadius = 0.dp), width, height, 1f),
        )
        assertEquals(0f, geometry.radiusPx, 0.001f)
    }

    @Test
    fun non_squircle_shapes_and_degenerate_sizes_keep_the_path_fallback() {
        assertNull(resolveCouiSquircleGlassGeometry(RoundedCornerShape(24.dp), width, height, 1f))
        val shape = CouiSquircleShape(cornerRadius = 24.dp)
        assertNull(resolveCouiSquircleGlassGeometry(shape, 0f, height, 1f))
        assertNull(resolveCouiSquircleGlassGeometry(shape, width, 0f, 1f))
        assertNull(resolveCouiSquircleGlassGeometry(shape, Float.NaN, height, 1f))
    }
}
