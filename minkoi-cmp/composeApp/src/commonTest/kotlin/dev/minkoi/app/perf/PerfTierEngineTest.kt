package dev.minkoi.app.perf

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PerfTierEngineTest {

    @Test
    fun auto_relative_load_distinguishes_smooth_60_hz_from_dropped_frames_at_144_hz() {
        val normal = PerfTierEngine(HardwareCapabilityProfile())
        val fast = PerfTierEngine(HardwareCapabilityProfile())
        repeat(4) {
            assertEquals(PerfTier.High, fast.recordFrameWindow(7.1f, 8.2f, 6.9f))
            assertEquals(PerfTier.High, normal.recordFrameWindow(16.7f, 18f, 16.6f))
        }
        repeat(2) {
            normal.recordFrameWindow(16.7f, 18f, 16.6f)
            fast.recordFrameWindow(16.7f, 18f, 16.6f)
        }
        assertEquals(PerfTier.High, normal.effectiveTier)
        assertEquals(PerfTier.Smooth, fast.effectiveTier)
    }

    @Test
    fun auto_recovers_from_startup_stalls_without_assuming_a_display_refresh_rate() {
        val engine = PerfTierEngine(HardwareCapabilityProfile())
        assertEquals(PerfTier.High, engine.recordFrameWindow(100f, 150f, 70f))
        assertEquals(PerfTier.Smooth, engine.recordFrameWindow(100f, 150f, 70f))
        assertFalse(engine.detectedHighHz)
        assertEquals(PerfTier.Smooth, engine.recordFrameWindow(7.1f, 8.2f, 6.9f))
        assertEquals(PerfTier.High, engine.recordFrameWindow(7.1f, 8.2f, 6.9f))
    }

    @Test
    fun smooth_start_can_promote_and_never_overrides_explicit_high() {
        val engine = PerfTierEngine(HardwareCapabilityProfile(isLegacyOrWeakGpu = true))
        assertEquals(PerfTier.Smooth, engine.effectiveTier)
        engine.setUserMode(PerfMode.High)
        assertEquals(PerfTier.High, engine.effectiveTier)
        engine.setUserMode(PerfMode.Auto)
        repeat(4) {
            assertEquals(PerfTier.Smooth, engine.recordFrameWindow(16.5f, 17f, 16f))
        }
        assertEquals(PerfTier.High, engine.recordFrameWindow(16.5f, 17f, 16f))
    }

    @Test
    fun perf_mode_storage_key_roundtrip_cycle_and_generic_ui_labels() {
        assertEquals(PerfMode.Auto, PerfMode.fromStorageKey(null))
        assertEquals(PerfMode.Auto, PerfMode.fromStorageKey("unknown"))
        assertEquals(PerfMode.Auto, PerfMode.fromStorageKey("auto"))
        assertEquals(PerfMode.High, PerfMode.fromStorageKey("high"))
        assertEquals(PerfMode.Smooth, PerfMode.fromStorageKey("SMOOTH"))

        assertEquals(PerfMode.High, PerfMode.next(PerfMode.Auto))
        assertEquals(PerfMode.Smooth, PerfMode.next(PerfMode.High))
        assertEquals(PerfMode.Auto, PerfMode.next(PerfMode.Smooth))

        val allowedLabels = setOf("Tự động", "Cao", "Mượt")
        val forbiddenTokens = listOf("intel", "hd 3000", "rtx", "adreno", "mali", "swiftshader", "llvmpipe", "iqoo", "gpu", "cpu")

        val legacyProfile = HardwareCapabilityProfile(isLegacyOrWeakGpu = true, hardwareConcurrency = 2, deviceMemoryGb = 2f)
        val engine = PerfTierEngine(legacyProfile, PerfMode.Auto)

        for (mode in PerfMode.entries) {
            engine.setUserMode(mode)
            val label = engine.userModeLabel()
            assertTrue(label in allowedLabels, "Unexpected UI mode label: $label")
            val lower = label.lowercase()
            for (token in forbiddenTokens) {
                assertFalse(lower.contains(token), "UI label must never contain hardware token '$token': $label")
            }
        }
        assertEquals("Tự động", PerfMode.Auto.labelVi)
        assertEquals("Cao", PerfMode.High.labelVi)
        assertEquals("Mượt", PerfMode.Smooth.labelVi)
    }

    @Test
    fun legacy_or_weak_gpu_classifier_requires_positive_gpu_evidence() {
        assertTrue(
            classifyLegacyOrWeakGpu(
                renderer = "ANGLE (Intel, Intel(R) HD Graphics 3000 Direct3D11 vs_4_1 ps_4_1, D3D11)",
                shadingLangVersion = "WebGL GLSL ES 1.00",
            )
        )
        assertTrue(
            classifyLegacyOrWeakGpu(
                renderer = "ANGLE (Intel, Intel(R) HD Graphics 2000 Direct3D11)",
                shadingLangVersion = null,
            )
        )
        assertTrue(
            classifyLegacyOrWeakGpu(
                renderer = "Intel(R) HD Graphics 4000",
                shadingLangVersion = null,
            )
        )
        assertTrue(
            classifyLegacyOrWeakGpu(
                renderer = "Google SwiftShader",
                shadingLangVersion = null,
            )
        )
        assertTrue(
            classifyLegacyOrWeakGpu(
                renderer = "Mesa llvmpipe (LLVM 15.0.7, 256 bits)",
                shadingLangVersion = null,
            )
        )
        assertTrue(
            classifyLegacyOrWeakGpu(
                renderer = "Gallium 0.4 on softpipe",
                shadingLangVersion = null,
            )
        )
        assertTrue(
            classifyLegacyOrWeakGpu(
                renderer = "Mali-400 MP",
                shadingLangVersion = null,
            )
        )
        assertTrue(
            classifyLegacyOrWeakGpu(
                renderer = "Adreno (TM) 306",
                shadingLangVersion = null,
            )
        )
        assertTrue(
            classifyLegacyOrWeakGpu(
                renderer = "Custom SM4 Driver",
                shadingLangVersion = "vs_4_0 ps_4_0",
            )
        )
        assertTrue(
            classifyLegacyOrWeakGpu(
                renderer = "ANGLE (Microsoft, Microsoft Basic Render Driver Direct3D11 vs_5_0 ps_5_0, D3D11)",
                shadingLangVersion = "WebGL GLSL ES 3.00",
            )
        )
        assertTrue(
            classifyLegacyOrWeakGpu(
                renderer = "PowerVR Rogue GE8320",
                shadingLangVersion = "WebGL GLSL ES 3.00",
            )
        )
        assertFalse(classifyLegacyOrWeakGpu(null, null))
        assertFalse(classifyLegacyOrWeakGpu(null, "WebGL GLSL ES 1.0"))
        assertEquals(
            PerfTier.High,
            PerfTierEngine(HardwareCapabilityProfile(hardwareConcurrency = 2, deviceMemoryGb = 2f)).effectiveTier,
        )

        // Modern GPUs must NOT be flagged
        assertFalse(
            classifyLegacyOrWeakGpu(
                renderer = "ANGLE (NVIDIA, NVIDIA GeForce RTX 4070 Direct3D11 vs_5_0 ps_5_0, D3D11)",
                shadingLangVersion = "WebGL GLSL ES 3.00",
            )
        )
        assertFalse(
            classifyLegacyOrWeakGpu(
                renderer = "ANGLE (Intel, Intel(R) UHD Graphics 630 Direct3D11 vs_5_0 ps_5_0, D3D11)",
                shadingLangVersion = "WebGL GLSL ES 3.00",
            )
        )
        assertFalse(
            classifyLegacyOrWeakGpu(
                renderer = "Adreno (TM) 740",
                shadingLangVersion = "WebGL GLSL ES 3.00",
            )
        )
        assertFalse(
            classifyLegacyOrWeakGpu(
                renderer = "Mali-G78",
                shadingLangVersion = "WebGL GLSL ES 3.00",
            )
        )
    }

    @Test
    fun recommended_banner_cache_limit_and_prefetch_policy_respect_device_constraints() {
        assertEquals(4, recommendedBannerCacheLimit(deviceMemoryGb = 16f, isMobile = true))
        assertEquals(4, recommendedBannerCacheLimit(deviceMemoryGb = 4f, isMobile = false))
        assertEquals(4, recommendedBannerCacheLimit(deviceMemoryGb = 2f, isMobile = false))
        assertEquals(6, recommendedBannerCacheLimit(deviceMemoryGb = 6f, isMobile = false))
        assertEquals(6, recommendedBannerCacheLimit(deviceMemoryGb = 8f, isMobile = false))
        assertEquals(8, recommendedBannerCacheLimit(deviceMemoryGb = 16f, isMobile = false))

        assertTrue(HardwareCapabilityProfile(saveData = false, slowNetwork = false).allowPrefetch())
        assertFalse(HardwareCapabilityProfile(saveData = true, slowNetwork = false).allowPrefetch())
        assertFalse(HardwareCapabilityProfile(saveData = false, slowNetwork = true).allowPrefetch())
    }

    @Test
    fun sixty_hz_hysteresis_demotes_at_26_42_and_promotes_at_19_2_30_with_exact_configs() {
        val engine = PerfTierEngine(HardwareCapabilityProfile(isLegacyOrWeakGpu = false), PerfMode.Auto)
        assertEquals(PerfTier.High, engine.effectiveTier)
        assertFalse(engine.detectedHighHz)
        assertEquals(240_000, engine.config.fluidMaxPixels)
        assertEquals(60, engine.config.fluidTargetFps)
        assertFalse(engine.config.usePreBakedCouiBlur)
        assertFalse(engine.config.preferLightRestingLiquidGlass)
        assertTrue(engine.config.alwaysLiveHeroButtons)
        assertEquals(42, engine.config.maxDesktopParticles)
        assertEquals(24, engine.config.maxMobileParticles)
        assertEquals(64, engine.config.haloRayCount)

        // One heavy window alone does not demote
        assertEquals(PerfTier.High, engine.recordFrameWindow(avgMs = 28f, p95Ms = 38f, p10Ms = 16.6f))
        // Neutral window resets heavy streak
        assertEquals(PerfTier.High, engine.recordFrameWindow(avgMs = 22f, p95Ms = 35f, p10Ms = 16.6f))
        // Single heavy again still stays High
        assertEquals(PerfTier.High, engine.recordFrameWindow(avgMs = 20f, p95Ms = 45f, p10Ms = 16.6f))
        // Second consecutive heavy window demotes High -> Smooth
        assertEquals(PerfTier.Smooth, engine.recordFrameWindow(avgMs = 27f, p95Ms = 36f, p10Ms = 16.6f))
        assertEquals(1, engine.sessionDemotionCount)

        val smoothCfg = engine.config
        assertEquals(PerfTier.Smooth, smoothCfg.tier)
        assertTrue(smoothCfg.usePreBakedCouiBlur)
        assertEquals(100_000, smoothCfg.fluidMaxPixels)
        assertEquals(24, smoothCfg.fluidTargetFps)
        assertTrue(smoothCfg.preferLightRestingLiquidGlass)
        assertFalse(smoothCfg.alwaysLiveHeroButtons)
        assertEquals(PerfTierConfig.High.maxDesktopParticles, smoothCfg.maxDesktopParticles)
        assertEquals(PerfTierConfig.High.maxMobileParticles, smoothCfg.maxMobileParticles)
        assertEquals(PerfTierConfig.High.haloRayCount, smoothCfg.haloRayCount)

        // Neutral window (avg 19.5 not < 19.2) does NOT promote
        assertEquals(PerfTier.Smooth, engine.recordFrameWindow(avgMs = 19.5f, p95Ms = 25f, p10Ms = 16.5f))
        // First healthy window (< 19.2 and < 30) starts streak
        assertEquals(PerfTier.Smooth, engine.recordFrameWindow(avgMs = 17.0f, p95Ms = 24f, p10Ms = 16.4f))
        // Second consecutive healthy window promotes Smooth -> High
        assertEquals(PerfTier.High, engine.recordFrameWindow(avgMs = 16.8f, p95Ms = 22f, p10Ms = 16.5f))
    }

    @Test
    fun slow_first_windows_do_not_latch_thirty_fps_as_the_display_cadence() {
        val engine = PerfTierEngine(HardwareCapabilityProfile(isLegacyOrWeakGpu = false), PerfMode.Auto)
        // Device is stuck near 30 fps from the first measured window (p10 = 33 ms).
        // It must not become the baseline that makes 33 ms look "healthy".
        assertEquals(PerfTier.High, engine.recordFrameWindow(avgMs = 33f, p95Ms = 38f, p10Ms = 33f))
        assertEquals(PerfTier.Smooth, engine.recordFrameWindow(avgMs = 33f, p95Ms = 38f, p10Ms = 33f))
        assertEquals(1, engine.sessionDemotionCount)

        // Once Smooth actually reaches 60 fps, the real cadence is learned and the normal
        // recovery hysteresis can promote back to High.
        engine.recordFrameWindow(avgMs = 16.7f, p95Ms = 22f, p10Ms = 16.6f)
        engine.recordFrameWindow(avgMs = 16.6f, p95Ms = 20f, p10Ms = 16.6f)
        assertEquals(PerfTier.High, engine.effectiveTier)
    }

    @Test
    fun high_hz_latch_is_monotonic_and_uses_strictly_separated_14_24_and_10_5_16_thresholds() {
        val engine = PerfTierEngine(HardwareCapabilityProfile(isLegacyOrWeakGpu = false), PerfMode.Auto)

        // First window has p10 = 8.3ms (< 10ms) -> latches detectedHighHz = true, avg = 16ms (> 14ms) -> heavy streak 1
        assertEquals(PerfTier.High, engine.recordFrameWindow(avgMs = 16.0f, p95Ms = 20.0f, p10Ms = 8.3f))
        assertTrue(engine.detectedHighHz)

        // Under load p10 rises to 15ms; detectedHighHz MUST remain latched true (monotonic!)
        // avg = 15.5ms (> 14ms) -> heavy streak 2 -> demotes to Smooth
        assertEquals(PerfTier.Smooth, engine.recordFrameWindow(avgMs = 15.5f, p95Ms = 22.0f, p10Ms = 15.0f))
        assertTrue(engine.detectedHighHz)
        assertEquals(1, engine.sessionDemotionCount)

        // 12ms avg would be "healthy" under 60Hz (< 19.2), but MUST stay neutral under latched High-Hz (>= 10.5)
        assertEquals(PerfTier.Smooth, engine.recordFrameWindow(avgMs = 12.0f, p95Ms = 15.0f, p10Ms = 11.5f))
        assertEquals(PerfTier.Smooth, engine.recordFrameWindow(avgMs = 12.0f, p95Ms = 15.0f, p10Ms = 11.5f))

        // Only strictly healthy High-Hz windows (< 10.5 avg AND < 16 p95) promote back
        assertEquals(PerfTier.Smooth, engine.recordFrameWindow(avgMs = 9.0f, p95Ms = 14.0f, p10Ms = 8.3f))
        assertEquals(PerfTier.High, engine.recordFrameWindow(avgMs = 8.8f, p95Ms = 13.0f, p10Ms = 8.3f))
    }

    @Test
    fun legacy_gpu_hint_keeps_auto_smooth_while_observed_load_remains_high() {
        val engine = PerfTierEngine(HardwareCapabilityProfile(isLegacyOrWeakGpu = true), PerfMode.Auto)
        assertEquals(PerfTier.Smooth, engine.effectiveTier)

        // These windows miss the recovery budget for the observed cadence.
        repeat(6) {
            assertEquals(PerfTier.Smooth, engine.recordFrameWindow(avgMs = 16f, p95Ms = 24f, p10Ms = 11f))
        }
        assertEquals(PerfTier.Smooth, engine.effectiveTier)

        // Manual High override must still work when user explicitly chooses "Cao"
        engine.setUserMode(PerfMode.High)
        assertEquals(PerfTier.High, engine.effectiveTier)
        assertEquals("Cao", engine.userModeLabel())
        // Frame windows under manual High do not demote
        repeat(4) {
            assertEquals(PerfTier.High, engine.recordFrameWindow(avgMs = 95f, p95Ms = 130f, p10Ms = 60f))
        }

        // Switching back to Auto restores Smooth ceiling
        engine.setUserMode(PerfMode.Auto)
        assertEquals(PerfTier.Smooth, engine.effectiveTier)
        assertEquals("Tự động", engine.userModeLabel())
    }

    @Test
    fun modern_gpu_can_recover_after_multiple_demotions_with_a_longer_proving_period() {
        val engine = PerfTierEngine(HardwareCapabilityProfile(isLegacyOrWeakGpu = false), PerfMode.Auto)

        // Demotion #1
        engine.recordFrameWindow(30f, 45f, 16.6f)
        assertEquals(PerfTier.Smooth, engine.recordFrameWindow(30f, 45f, 16.6f))
        assertEquals(1, engine.sessionDemotionCount)

        // First recovery takes two healthy windows.
        engine.recordFrameWindow(16.5f, 20f, 16.2f)
        assertEquals(PerfTier.High, engine.recordFrameWindow(16.5f, 20f, 16.2f))

        // Demotion #2
        engine.recordFrameWindow(28f, 44f, 16.6f)
        assertEquals(PerfTier.Smooth, engine.recordFrameWindow(28f, 44f, 16.6f))
        assertEquals(2, engine.sessionDemotionCount)

        // Another recovery requires four uninterrupted healthy windows.
        repeat(3) {
            assertEquals(PerfTier.Smooth, engine.recordFrameWindow(14f, 18f, 13f))
        }
        engine.resetFrameStreaks()
        repeat(3) {
            assertEquals(PerfTier.Smooth, engine.recordFrameWindow(14f, 18f, 13f))
        }
        assertEquals(PerfTier.High, engine.recordFrameWindow(14f, 18f, 13f))

        // Manual High still works if user chooses it
        engine.setUserMode(PerfMode.High)
        assertEquals(PerfTier.High, engine.effectiveTier)
    }

    @Test
    fun idle_probes_are_bounded_to_two_and_invalid_frame_windows_are_safely_ignored() {
        val engine = PerfTierEngine(HardwareCapabilityProfile(isLegacyOrWeakGpu = false), PerfMode.Auto)
        assertEquals(2, engine.idleProbesRemaining)
        assertTrue(engine.consumeIdleProbe())
        assertEquals(1, engine.idleProbesRemaining)
        assertTrue(engine.consumeIdleProbe())
        assertEquals(0, engine.idleProbesRemaining)
        assertFalse(engine.consumeIdleProbe())
        assertEquals(0, engine.idleProbesRemaining)

        // Non-finite or <= 0 inputs must not corrupt high-Hz latch or tier
        assertEquals(PerfTier.High, engine.recordFrameWindow(Float.NaN, 16f, 8f))
        assertEquals(PerfTier.High, engine.recordFrameWindow(16f, Float.POSITIVE_INFINITY, 8f))
        assertEquals(PerfTier.High, engine.recordFrameWindow(16f, 20f, Float.NaN))
        assertEquals(PerfTier.High, engine.recordFrameWindow(0f, 16f, 8f))
        assertEquals(PerfTier.High, engine.recordFrameWindow(-5f, 16f, -1f))
        assertFalse(engine.detectedHighHz)
        assertEquals(PerfTier.High, engine.effectiveTier)
    }
}
