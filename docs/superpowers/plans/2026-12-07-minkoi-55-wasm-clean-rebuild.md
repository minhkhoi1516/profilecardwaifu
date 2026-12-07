# MINKOI 5.5 Hybrid Wasm Clean Rebuild Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Wipe the patched `minkoi-cmp/composeApp/src/` sources and rebuild MINKOI 5.5 cleanly from scratch in 100% Kotlin/Compose Multiplatform Wasm with 100% feature parity, strict 3-library pure separation (`AndroidLiquidGlass` + `COUI 17` + `Miuix`), separated Desktop (`>= 861dp`) vs Mobile (`< 861dp`) shells, native 60–240Hz+ VSync physics, and Mobile LTPO/LTPS idle-parking.

**Architecture:** All domain logic (8 personas, 34 tracks, Banner Shuffle Bag, Lyrics V2 parser/diagnostics/Tap-to-Sync/Track 14 policy, Crossfade generation state machine, RK4 spring math, anchored popover placement) lives in pure `commonMain` Kotlin verified by `commonTest` running on Wasm/Edge Headless. Runtime audio reactivity (`48-band log FFT` + `64-pt PCM`) is sampled on `withFrameNanos` VSync into an isolated `@Stable AudioReactivityStore` read strictly inside `Canvas` draw scopes (zero UI tree recomposition), while Desktop uses non-blocking root-layered anchored popovers with live `CouiMaterialBlur` and Mobile uses pure Miuix `OverlayBottomSheet`.

**Tech Stack:** Kotlin `2.4.21` (WasmJs), Compose Multiplatform `1.13.0-rc01`, Miuix `0.9.5-rc02`, Kyant0 Backdrop `2.0.1`, Kyant0 Shapes `1.2.1`, Coroutines `1.10.2`, Skiko SKSL shaders, Web Audio API (`AudioContext`, `GainNode`, 5× `BiquadFilterNode`, `AnalyserNode`), Karma + Microsoft Edge Headless (`commonTest`), Playwright + Microsoft Edge D3D11 (visual & E2E verification).

**Spec:** `docs/superpowers/specs/2026-12-07-minkoi-55-wasm-clean-rebuild-design.md`

## Global Constraints

- **Never touch `main` or any legacy 5.5 file** (`index.html`, `css/`, `js/`, `assets/`, `music/` at repo root). All code changes stay strictly inside `minkoi-cmp/` (and verification scripts under artifact scratch).
- **Strict 3-Library Pure Separation:**
  - `dev.minkoi.app.liquid.*` imports ZERO symbols from `dev.minkoi.app.coui.*` (except reading `CouiTheme.fonts`/`CouiTheme.colors` tokens where text color/font is needed; NEVER `couiTouchMotion`, `CouiButton`, or `CouiOverScroll`).
  - `dev.minkoi.app.coui.*` owns Header, `#main-card`, Desktop popover surfaces, Mobile sheet surfaces (`CouiMaterialBlur` + G2 `CouiSquircleShape`), Whole-Sheet Rubber Elasticity (`couiOverScrollVertical` + `couiRubberSheetStretch`), and 8 Waifu cards (`CouiButton`).
  - `dev.minkoi.app.miuix.*` owns `Scaffold`, Desktop anchor-origin spring morph popovers (ZERO fullscreen dimmed scrim), Mobile swipe-dismiss `OverlayBottomSheet`, `Crossfade` `MiuixSwitch`, and 3-phase Zen Mode morph.
- **No legacy `Frosted / Liquid` toggle** anywhere in UI or storage; Hybrid is the single default.
- **Explicitly Deferred (DO NOT implement now):** Kawaii 8-Waifu Loading Screen + Anti-Bot Shield (`loading-gate.js`/`loading.css` MUST be deleted), and Smart Auto GPU/CPU/Driver Tiering Engine.
- **Image Quality & Cursors:** Every `Image(...)` MUST specify `filterQuality = FilterQuality.High`. Every interactive surface on Desktop MUST specify `Modifier.pointerHoverIcon(PointerIcon.Hand)`.
- **Zen Mode Lyrics Anti-Goal:** `ZenInkText` MUST render borderless glyphs + outline stroke + drop shadow directly over wallpaper — ZERO blur box, ZERO translucent pill, ZERO dark rectangle.
- **High-Hz & LTPO/LTPS Safety:** All physics/shader/particle loops normalize strictly by `dt = ((now - lastNanos) / 1e9f).coerceIn(0.002f, 0.05f)`. `CouiReboundOverScroller.update` clamps min `dt` to `0.002f` (NOT `0.008f`). Visualizer/vinyl loops park cleanly when `!isPlaying && sceneOpacity < 0.005f` or `isDocumentHidden()`. `FluidBackgroundShaderLayer` renders at `0.28f` scale and halts in Zen Mode.
- **Windows Toolchain:** Always set `$env:JAVA_HOME = 'C:\Users\Admin\AppData\Local\Programs\OTE-Toolchain\jdk-17.0.20.1+1'` and `$env:CHROME_BIN = 'C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe'` before Gradle commands. Never use `git add .` (stage only explicit paths under `minkoi-cmp/` or `docs/superpowers/`).

## Review Focus

1. **Track 14 (`ひとひら`) instrumental policy vs Editor reference:** Playback, Seekbar hover tooltip, and Zen Mode on Track 14 MUST treat it as `LyricsSyncLevel.Instrumental` (empty playback lines) even though `js/lyrics/data/track-14.json` exists; only clicking the Editor reference button loads `track-14.json` into the editor textarea without altering playback unless explicitly applied (`Task 1` test).
2. **Rapid track skipping during active 1.0s Crossfade or 5s Sleep fade-out:** Skipping tracks mid-fade (`< 480ms`) or cancelling Sleep Timer mid-5s ramp MUST invalidate prior fade callbacks via a monotonic generation token and restore full target volume gain so audio is never stuck muted at `0.001` (`Task 2` test).
3. **High-Hz (240Hz) & background-tab `dt` spikes in COUI RK4 spring:** `dt = 0.00417f` (240Hz) MUST match `dt = 0.01667f` (60Hz) spring-back trajectory within 5% over `0.25s`, and a `0.8f` tab-resume spike MUST clamp cleanly without `NaN` or overshoot (`Task 3` test).
4. **Seek Bar hover lyric preview edge cases (`duration <= 0`, instrumental tracks, edge clamping):** Hovering at `x = 0` or `x = trackWidth` with a wide Japanese lyric line MUST clamp the pill inside bar bounds; hovering when `duration <= 0` or on an instrumental track MUST show only the formatted timestamp with null lyric text and never leak a previous track's lyric (`Task 4` test).
5. **Category Nav Kiểu 2 drag click cancellation & last-favorite fallback:** Dragging `> 6dp` outside the active pill in Kiểu 2 MUST pan the rail and suppress tab selection on release; removing the last favorite while `currentFilter == "favorites"` MUST fall back to `"all"` so the gliding pill never targets a nonexistent tab (`Task 1` & `Task 4` tests).

---

## File Map (Clean Slate Target Structure)

```text
minkoi-cmp/composeApp/
  build.gradle.kts                                         # Add commonTest + Edge Headless Karma testTask
  src/
    commonMain/kotlin/dev/minkoi/app/
      App.kt                                               # Thin entry wrapper calling MinkoiStudioRoot
      data/
        MinkoiCatalog.kt                                   # 8 personas, 34 tracks, display ordering, 7 speeds, 6 EQ presets, 6 sleep options, social
        BannerShuffleBag.kt                                # Non-repeating shuffle bag + BANNER_MASTER_BY_URL dedup
        LyricsEngine.kt                                    # LRC/ELRC/TTML/3-layer JSON parse+export, Diagnostics, Sync, Zen breathing, Tap-to-Sync, Track 14 guard
      bridge/
        PlatformMediaBridge.kt                             # MinkoiMediaBridge interface, AudioReactivityStore, CrossfadeGate, MinkoiFontPack, DiscordPresenceState
      coui/
        CouiTheme.kt                                       # Warm Alabaster Light & Obsidian Aether Dark + MinkoiHybridTheme
        CouiSquircle.kt                                    # G2 continuous squircle shape
        CouiMaterialBlur.kt                                # Backdrop material blur defaults & modifier
        CouiTouchMotion.kt                                 # Pure COUI touch scale + haptic feedback
        CouiButton.kt                                      # Pure COUI button variants
        CouiOverScroll.kt                                  # 240Hz-safe RK4 CouiReboundOverScroller + vertical/horizontal overscroll + rubber sheet stretch
      liquid/
        LiquidMotion.kt                                    # DampedDragAnimation (H+V) + InteractiveHighlight (hover/press/tanh swell)
        LiquidButton.kt                                    # Smart GPU backdrop budget LiquidButton (0-FBO rest -> live lens hover/press)
        LiquidSlider.kt                                    # Horizontal LiquidSlider (+ hover-without-click SeekHoverTooltip) & vertical LiquidVerticalSlider
        LiquidCategoryNav.kt                               # Natural-width tabs, gliding glass pill, DstIn edge dissolve, dual-drag Kiểu 1 + Kiểu 2 + wheel
      miuix/
        OverlayCoordinator.kt                              # Single-open overlay state + anchor Rect registry
        DesktopAnchoredPopover.kt                          # Non-blocking anchor-origin Miuix spring morph popover (ZERO dark scrim)
        MobileBottomSheet.kt                               # Pure Miuix OverlayBottomSheet + COUI MaterialBlur + avatar-clearance maxHeight
        MiuixSwitch.kt                                     # Pure Miuix Switch for EQ Crossfade toggle
      effects/
        FluidBackgroundExpect.kt                           # expect FluidBackgroundShaderLayer
        AdaptiveParticlesLayer.kt                          # 5 themes, dt-normalized, mobile count cap, Zen boost, hidden-tab pause
        AvatarVisualizerStage.kt                           # 4 live modes, VSync AudioReactivityStore, LTPO idle-parking, click-avatar cycle persona
        VinylPlatter.kt                                    # Spinning vinyl platter, LTPO paused park, FilterQuality.High
        LiveMiniEqBars.kt                                  # 8-bar inline live EQ reading AudioReactivityStore in draw scope
        VizMiniPreviewIcon.kt                              # 4 vector mini-previews for Visualizer style cards
      ui/
        shared/
          MinkoiIcons.kt                                   # FA 6.5.1 glyphs + custom vector badges
          MinkoiSharedWidgets.kt                           # WaifuPersonaCard, NewPersonaPlaceholderCard, TrackMetaStage, IqooNoticeBanner, Footer, Toast
        zen/
          ZenModeOverlay.kt                                # 3-phase morph math, borderless ZenInkText (ZERO blur box), PC 1-row & Mobile 2-row Liquid Dock
        desktop/
          DesktopScrollbar.kt                              # Interactive right-edge vertical scrollbar (10dp hit, 6->8dp thumb, drag/click/wheel)
          DesktopHeader.kt                                 # COUI top bar, clock, pulsing AVAILABLE / Lanyard presence, Zen, More, Theme
          DesktopPopovers.kt                               # Anchored More (240dp), Sleep (280dp), EQ (330dp), Playlist (350dp), Visualizer (344dp), Lyrics (440dp)
          MinkoiDesktopLayout.kt                           # >=861dp 2-column Desktop workspace
        mobile/
          MobileHeader.kt                                  # Compact 1-row Mobile COUI header
          MobileSheets.kt                                  # Native Miuix Bottom Sheets for all 6 menus
          MinkoiMobileLayout.kt                            # <861dp 1-column Mobile layout + 3-pill social + 2-col/1-col Waifu grid + #zen-fab
        StudioRoot.kt                                      # Root orchestration, zero 30fps recomposition, shortcuts, Lanyard, WakeLock, breakpoint switch
    wasmJsMain/
      kotlin/
        Main.kt                                            # ComposeViewport("compose-root")
        dev/minkoi/app/bridge/WebMediaBridge.kt            # Web Audio (Crossfade + 5-band EQ + 2048 FFT), Lanyard, WakeLock, Snapshot, Fonts, File I/O, Shortcuts
        dev/minkoi/app/effects/FluidBackgroundActual.kt    # 0.28x SKSL FBM fluid shader reading AudioReactivityStore directly
      resources/
        index.html                                         # Clean minimal host page (no loading-gate.js/loading.css)
        assets/avatar_alya.png                             # Kept
        fonts/*.ttf                                        # All 16 bundled fonts kept
    commonTest/kotlin/dev/minkoi/app/
      data/MinkoiDomainTest.kt
      bridge/CrossfadeAndReactivityTest.kt
      coui/CouiRk4HighHzTest.kt
      liquid/LiquidGeometryTest.kt
      miuix/OverlayPlacementTest.kt
      ui/zen/ZenMorphMathTest.kt
```

---

### Task 1: Clean Slate, `commonTest` Edge Karma Harness & Core Data/Lyrics Domain

**Files:**
- Delete: all legacy `.kt` files under `minkoi-cmp/composeApp/src/commonMain/kotlin/` and `minkoi-cmp/composeApp/src/wasmJsMain/kotlin/`, plus `minkoi-cmp/composeApp/src/wasmJsMain/resources/loading-gate.js` and `minkoi-cmp/composeApp/src/wasmJsMain/resources/loading.css` (KEEP `resources/index.html`, `resources/assets/avatar_alya.png`, and all 16 `resources/fonts/*.ttf`).
- Modify: `minkoi-cmp/composeApp/build.gradle.kts`
- Create: `minkoi-cmp/composeApp/src/wasmJsMain/kotlin/Main.kt` (minimal `fun main() {}` stub so Wasm executable/test tasks compile cleanly from Task 1 until Task 9 wires the UI)
- Create: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/data/MinkoiCatalog.kt`
- Create: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/data/BannerShuffleBag.kt`
- Create: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/data/LyricsEngine.kt`
- Test: `minkoi-cmp/composeApp/src/commonTest/kotlin/dev/minkoi/app/data/MinkoiDomainTest.kt`

**Interfaces:**
- Consumes: Kotlin stdlib only.
- Produces:
  - `MinkoiPersona(id: Int, key: String, name: String, role: String, title: String, avatarPath: String, pcBanners: List<String>, phoneBanners: List<String>, accentHex: Long, accentSecondaryHex: Long, particleTheme: String, quotes: List<String>)`
  - `MinkoiTrack(id: Int, personaKey: String, name: String, artist: String, version: String, filePath: String, durationLabel: String, durationMs: Long)`
  - `EqPreset(id: String, name: String, iconGlyph: String, desc: String, gains: List<Float>)`
  - `SpeedPreset(rate: Float, label: String, toast: String)`
  - `SleepOption(id: String, label: String, minutes: Int?)`
  - `SocialLink(key: String, name: String, handle: String, url: String)`
  - `MinkoiCatalog`: `personas`, `tracks`, `displayPlaylist`, `speedPresets`, `eqPresets`, `eqBandFreqsHz = intArrayOf(60, 250, 1000, 4000, 12000)`, `eqBandLabels = listOf("60Hz", "250Hz", "1kHz", "4kHz", "12kHz")`, `sleepOptions`, `socialLinks`, `personaByKey(key: String)`, `filteredTracks(filterKey: String, favoriteIds: Set<Int>)`, `resolveActiveFilterAfterFavoriteRemoval(currentFilter: String, remainingFavCount: Int): String`, `formatTimeSec(sec: Double): String`
  - `BannerShuffleBag(pool: List<String>, masterOf: (String) -> String, random: () -> Double)`: `peek(recentMasters: List<String>, excluded: Set<String>): BannerPick?`, `commit(pick: BannerPick): Boolean`, plus `MinkoiBannerMasters.masterOf(url: String): String`
  - `LyricsLayerMode(key, label, showJp, showRomaji, showVi)` (`All`, `JpVi`, `JpRomaji`, `JpOnly`, `RomajiOnly`, `ViOnly`)
  - `LyricsSyncLevel` (`Syllable`, `Word`, `Line`, `Plain`, `Instrumental`, `Unavailable`, `Restricted`)
  - `LyricToken(text: String, startMs: Long?, endMs: Long?, isWhitespace: Boolean = false)`
  - `LyricLine(startMs: Long, endMs: Long?, jp: String, romaji: String, vi: String, tokens: List<LyricToken> = emptyList(), isInterlude: Boolean = false, hasExplicitEnd: Boolean = false, endTimingSource: String = "")`
  - `LyricsDocument(trackId: Int, title: String, artist: String, syncLevel: LyricsSyncLevel, source: String, confidence: String, offsetMs: Long = 0L, durationMs: Long? = null, isInstrumental: Boolean = false, isCustomImported: Boolean = false, lines: List<LyricLine> = emptyList())`
  - `LyricsDiagnosticsResult(status: String, errors: List<String>, warnings: List<String>, lineCount: Int, timedTokenCount: Int, missingJp: Int, missingRomaji: Int, missingVi: Int, durationCoverage: Float)`
  - `ZenBreathingPhase` (`Hidden`, `Visible`, `TailHold`, `BreathingOut`), `ZenBreathingState(lineIndex: Int, phase: ZenBreathingPhase, gapMs: Long)`
  - `LyricsEngine`: `detectFormat(raw: String): String`, `parseAuto(raw: String, track: MinkoiTrack, source: String): LyricsDocument`, `parseRepositoryTrackJson(rawJson: String, track: MinkoiTrack): LyricsDocument`, `exportLrc(doc: LyricsDocument): String`, `exportJson(doc: LyricsDocument): String`, `analyzeDiagnostics(doc: LyricsDocument, track: MinkoiTrack, audioDurationSec: Double?): LyricsDiagnosticsResult`, `findActiveLineIndex(lines: List<LyricLine>, timeMs: Long): Int`, `peekLineAt(doc: LyricsDocument?, previewSec: Double, userOffsetSec: Float, layerMode: LyricsLayerMode): String?`, `computeZenBreathing(doc: LyricsDocument?, currentTimeMs: Long): ZenBreathingState`, `computeTapToSyncOffsetSec(lineStartMs: Long, audioCurrentSec: Double, docOffsetMs: Long): Float`, `applyTrack14PolicyGuard(track: MinkoiTrack, doc: LyricsDocument): LyricsDocument`

- [ ] **Step 1: Wipe obsolete `minkoi-cmp/composeApp/src/` Kotlin sources & unused loading gate files, add stub `Main.kt`, and enable `commonTest` in `build.gradle.kts`**
  - Delete old `.kt` files under `commonMain/kotlin` and `wasmJsMain/kotlin`, plus `wasmJsMain/resources/loading-gate.js` and `loading.css`.
  - Write a 1-line stub `minkoi-cmp/composeApp/src/wasmJsMain/kotlin/Main.kt` (`fun main() {}`) so Gradle Wasm tasks compile cleanly while building Tasks 1–8.
  - In `minkoi-cmp/composeApp/build.gradle.kts`, configure `wasmJs { browser { testTask { useKarma { useChromeHeadless() } } } }` and add `commonTest.dependencies { implementation(kotlin("test")) }`.

- [ ] **Step 2: Write the failing unit test suite `MinkoiDomainTest.kt`**

```kotlin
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
```

- [ ] **Step 3: Run test to verify compilation fails (missing classes)**
  - Run: `$env:JAVA_HOME='C:\Users\Admin\AppData\Local\Programs\OTE-Toolchain\jdk-17.0.20.1+1'; $env:CHROME_BIN='C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe'; Push-Location minkoi-cmp; .\gradlew :composeApp:wasmJsBrowserTest; Pop-Location`
  - Expected: FAIL (`Unresolved reference: MinkoiCatalog`).

- [ ] **Step 4: Implement `MinkoiCatalog.kt`, `BannerShuffleBag.kt`, and `LyricsEngine.kt`**
  - `MinkoiCatalog.kt`: Copy exact persona metadata, banner counts (`alya 15/18, mahiru 12/11, kaoruko 10/10, sakuramiku 9/8, shinobu 5/5, hinako 9/10, umi 12/11, nakanomiku 10/15`), all 34 tracks, `orderPlaylistForDisplay` (Mahiru non-instrumental before instrumental), 7 `speedPresets`, 6 `eqPresets`, `eqBandFreqsHz = [60, 250, 1000, 4000, 12000]`, 6 `sleepOptions` (`off, 15, 30, 45, 60, track`), and 3 `socialLinks` from `js/config.js` & `js/music.js`.
  - `BannerShuffleBag.kt`: Exact Fisher-Yates bag matching `js/banner-shuffle.js` + full 65-pair `MinkoiBannerMasters` table from `js/banner-masters.js`.
  - `LyricsEngine.kt`: Pure Kotlin parsers for 3-layer JSON (`track-N.json`), TTML (regex/tag walker preserving Japanese without injecting spaces), ELRC (`<mm:ss.xx>` tokens), LRC (`[mm:ss.xx]` + `||` vi translation + `[offset:]`), plain text; serializers `exportLrc` & `exportJson`; `analyzeDiagnostics` matching `js/lyrics/diagnostics.js`; binary-search `findActiveLineIndex` & `peekLineAt` (applying `doc.offsetMs + userOffsetSec * 1000`, returning `null` for instrumental/unavailable/empty); `computeZenBreathing` (`ZEN_BREATHE_MIN_GAP_MS = 1800L`, `ZEN_TAIL_HOLD_MS = 350L`); `computeTapToSyncOffsetSec` clamped to `-10f..10f`; `applyTrack14PolicyGuard` enforcing `LyricsSyncLevel.Instrumental` unless `doc.isCustomImported`.

- [ ] **Step 5: Run `wasmJsBrowserTest` to verify all Task 1 tests pass**
  - Run: `$env:JAVA_HOME='C:\Users\Admin\AppData\Local\Programs\OTE-Toolchain\jdk-17.0.20.1+1'; $env:CHROME_BIN='C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe'; Push-Location minkoi-cmp; .\gradlew :composeApp:wasmJsBrowserTest; Pop-Location`
  - Expected: `BUILD SUCCESSFUL` with all 6 `MinkoiDomainTest` tests passing.

- [ ] **Step 6: Commit Task 1**
  - `git add minkoi-cmp/composeApp/build.gradle.kts minkoi-cmp/composeApp/src/`
  - `git commit -m "feat(wasm): clean slate commonTest harness and MINKOI 5.5 domain + lyrics engine"`

---

### Task 2: Zero-Recomposition Audio Bridge, `AudioReactivityStore` & Web Platform Interop

**Files:**
- Create: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/bridge/PlatformMediaBridge.kt`
- Create: `minkoi-cmp/composeApp/src/wasmJsMain/kotlin/dev/minkoi/app/bridge/WebMediaBridge.kt`
- Test: `minkoi-cmp/composeApp/src/commonTest/kotlin/dev/minkoi/app/bridge/CrossfadeAndReactivityTest.kt`

**Interfaces:**
- Consumes: `MinkoiTrack`, `MinkoiPersona`, `MinkoiCatalog` (Task 1).
- Produces:
  - `@Immutable data class MinkoiFontPack(display: FontFamily, sans: FontFamily, mono: FontFamily, jp: FontFamily, faSolid: FontFamily, faRegular: FontFamily, faBrands: FontFamily)`
  - `@Immutable data class DiscordPresenceState(label: String, isOnline: Boolean, activity: String?)`
  - `@Stable class AudioReactivityStore`: primitive `var frameTick: Long`, `val bands48: FloatArray`, `val wave64: FloatArray`, `var bass: Float`, `var mid: Float`, `var treble: Float`, `var envelope: Float`, `var onset: Float`, `var kick: Float`, `var isPlaying: Boolean`, `var sceneOpacity: Float`, `fun shouldParkForLtpo(): Boolean`, `fun resetToIdle()`
  - `class FadeGenerationGate`: `fun beginFade(): Long`, `fun isCurrent(token: Long): Boolean`, `fun cancelAll(): Long`
  - `interface MinkoiMediaBridge`:
    - Audio: `loadTrack(url: String, autoPlay: Boolean, crossfade: Boolean)`, `play()`, `pause()`, `seekTo(seconds: Double)`, `setVolume(percent: Int)`, `setMuted(muted: Boolean)`, `setPlaybackRate(rate: Float)`, `getCurrentTimeSec(): Double`, `getDurationSec(): Double`, `isActuallyPlaying(): Boolean`, `consumeTrackEnded(): Boolean`
    - DSP / Fades: `setEqBandGain(bandIndex: Int, db: Float)`, `setEqGains(gains: List<Float>)`, `setCrossfadeEnabled(enabled: Boolean)`, `fadeOutAndPause(durationSec: Float, onPaused: () -> Unit)`, `cancelActiveFade()`, `sampleAudioReactivityInto(store: AudioReactivityStore, nowMs: Double)`
    - Assets & Lyrics: `suspend fun loadFonts(): MinkoiFontPack`, `suspend fun loadImageBitmap(url: String): ImageBitmap?`, `suspend fun fetchText(url: String): String?`, `pickTextFile(accept: String, onLoaded: (filename: String, text: String) -> Unit)`, `downloadTextFile(filename: String, content: String)`
    - Platform / OS: `readStorage(key: String): String?`, `writeStorage(key: String, value: String)`, `suspend fun fetchDiscordPresence(discordId: String): DiscordPresenceState?`, `setZenWakeLock(enabled: Boolean)`, `captureSnapshotPng(persona: MinkoiPersona, track: MinkoiTrack)`, `updateMediaSession(track: MinkoiTrack, persona: MinkoiPersona, isPlaying: Boolean)`, `copyToClipboard(text: String): Boolean`, `shareProfile(title: String, text: String, url: String): Boolean`, `openExternalUrl(url: String)`, `playUiSfx(kind: String)`, `triggerHaptic(durationMs: Int)`, `isDocumentHidden(): Boolean`, `getCurrentClockText(): String`, `registerKeyboardHandler(handler: (key: String, shift: Boolean, ctrlOrMeta: Boolean, inInput: Boolean) -> Boolean)`, `notifyAppMounted()`

- [ ] **Step 1: Write the failing test `CrossfadeAndReactivityTest.kt`**

```kotlin
package dev.minkoi.app.bridge

import kotlin.test.*

class CrossfadeAndReactivityTest {
    @Test fun rapid_skip_invalidates_prior_crossfade_and_sleep_fade_generations() {
        val gate = FadeGenerationGate()
        val firstFade = gate.beginFade()
        assertTrue(gate.isCurrent(firstFade))
        val secondSkip = gate.beginFade()
        assertFalse(gate.isCurrent(firstFade))
        assertTrue(gate.isCurrent(secondSkip))
        gate.cancelAll()
        assertFalse(gate.isCurrent(secondSkip))
    }

    @Test fun audio_reactivity_store_parks_cleanly_for_ltpo_when_paused_and_settled() {
        val store = AudioReactivityStore()
        store.isPlaying = false
        store.sceneOpacity = 0.004f
        assertTrue(store.shouldParkForLtpo())
        store.sceneOpacity = 0.12f
        assertFalse(store.shouldParkForLtpo())
        store.isPlaying = true
        store.sceneOpacity = 0.0f
        assertFalse(store.shouldParkForLtpo())
    }
}
```

- [ ] **Step 2: Run test to verify failure**
  - Run: `$env:JAVA_HOME='C:\Users\Admin\AppData\Local\Programs\OTE-Toolchain\jdk-17.0.20.1+1'; $env:CHROME_BIN='C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe'; Push-Location minkoi-cmp; .\gradlew :composeApp:wasmJsBrowserTest; Pop-Location`
  - Expected: FAIL (`Unresolved reference: FadeGenerationGate`).

- [ ] **Step 3: Implement `PlatformMediaBridge.kt` and `WebMediaBridge.kt`**
  - `PlatformMediaBridge.kt`: Implement `MinkoiFontPack`, `DiscordPresenceState`, `AudioReactivityStore` (`shouldParkForLtpo() = !isPlaying && sceneOpacity < 0.005f`), `FadeGenerationGate`, and `MinkoiMediaBridge`.
  - `WebMediaBridge.kt`:
    - Web Audio graph: `new AudioContext({ latencyHint: 'playback' })` → `MediaElementSource` → `GainNode` → 5 `BiquadFilterNode`s (`60Hz lowshelf`, `250Hz peaking Q=1`, `1000Hz peaking Q=1`, `4000Hz peaking Q=1`, `12000Hz highshelf`) → `AnalyserNode(fftSize=2048, minDecibels=-95, maxDecibels=-15, smoothingTimeConstant=0.25)` → `destination`.
    - Crossfade (`1.0s` total): on track switch while playing and `crossfade=true`, increment generation token, cancel prior timeout + `gain.cancelScheduledValues(now)`, ramp `gain -> 0.001` over `0.48s`, swap `audio.src` if generation still current, play, ramp `0.001 -> targetGain` over `0.52s`. On rapid skip or `cancelActiveFade()`, immediately cancel scheduled ramps and restore `targetGain`.
    - Sleep fade-out: `fadeOutAndPause(5f)` ramps `gain -> 0.001` over `5.0s`, pauses if generation still current, and restores `targetGain` after pause.
    - FFT sampling: port exact 48 logarithmic bands (`40..14000Hz`), 75th-percentile rolling AGC, spectral flux onset/kick, and 64-pt zero-crossing PCM written directly into `AudioReactivityStore` arrays (zero per-frame allocations).
    - Dormant Lanyard Discord poller: returns `null` immediately without `fetch` when `discordId.length != 18 || !discordId.all(Char::isDigit)`; otherwise fetches `https://api.lanyard.rest/v1/users/$discordId`.
    - Load all 16 bundled fonts from `fonts/*.ttf`, implement Wake Lock (`navigator.wakeLock`), 1200×675 Snapshot Canvas PNG matching `js/snapshot.js`, `FileReader` file picker (`<input type="file">`), detached Blob downloader, MediaSession, `localStorage`, and `window.keydown` bridge.

- [ ] **Step 4: Run `wasmJsBrowserTest` to verify Task 2 passes**
  - Run: `$env:JAVA_HOME='C:\Users\Admin\AppData\Local\Programs\OTE-Toolchain\jdk-17.0.20.1+1'; $env:CHROME_BIN='C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe'; Push-Location minkoi-cmp; .\gradlew :composeApp:wasmJsBrowserTest; Pop-Location`
  - Expected: `BUILD SUCCESSFUL` (Tasks 1 + 2 tests pass).

- [ ] **Step 5: Commit Task 2**
  - `git add minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/bridge/ minkoi-cmp/composeApp/src/wasmJsMain/kotlin/dev/minkoi/app/bridge/ minkoi-cmp/composeApp/src/commonTest/kotlin/dev/minkoi/app/bridge/`
  - `git commit -m "feat(wasm): zero-recomposition AudioReactivityStore and full 5.5 WebMediaBridge"`

---

### Task 3: Pure `COUI 17` Theme, Squircle, MaterialBlur, Button & 240Hz-Safe RK4 OverScroll

**Files:**
- Create: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/coui/CouiTheme.kt`
- Create: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/coui/CouiSquircle.kt`
- Create: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/coui/CouiMaterialBlur.kt`
- Create: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/coui/CouiTouchMotion.kt`
- Create: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/coui/CouiButton.kt`
- Create: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/coui/CouiOverScroll.kt`
- Test: `minkoi-cmp/composeApp/src/commonTest/kotlin/dev/minkoi/app/coui/CouiRk4HighHzTest.kt`

**Interfaces:**
- Consumes: `MinkoiFontPack` (Task 2), `com.kyant.backdrop.Backdrop`, `top.yukonga.miuix.kmp.theme.MiuixTheme`.
- Produces:
  - `CouiColors`, `couiLightColorScheme(primary, primarySecondary)`, `couiDarkColorScheme(primary, primarySecondary)`, `CouiTheme.colors`, `CouiTheme.fonts`, `MinkoiHybridTheme(isDark, accentColor, accentSecondary, fonts, content)`
  - `CouiSquircleDefaults`, `CouiSquircleShape(cornerRadius: Dp, smoothing: Float = CouiSquircleDefaults.Weight)`
  - `CouiMaterialBlurStyle`, `CouiMaterialBlurDefaults.header(isDark)`, `.card(isDark)`, `.dialog(isDark)`, `Modifier.couiMaterialBlur(backdrop, style, shape, cornerRadius)`
  - `Modifier.couiTouchMotion(pressedScale: Float = 0.965f, onHaptic: (() -> Unit)? = null)`
  - `CouiButtonVariant` (`Primary`, `Secondary`, `Ghost`), `CouiButton(...)`
  - `internal class CouiReboundOverScroller(springBackTensionMultiple: Float)` with `notifyEdgeReached`, `fling`, `update(nowMs: Long, frameDeltaSec: Float): Boolean` using `frameDeltaSec.coerceIn(0.002f, 0.05f)`
  - `Modifier.couiOverScrollVertical(nestedScrollToParent: Boolean = true)`, `Modifier.couiOverScrollHorizontal(nestedScrollToParent: Boolean = true)`, `Modifier.couiRubberSheetStretch(maxPullPx: Float = 52f, enabled: () -> Boolean = { true })`

- [ ] **Step 1: Write the failing test `CouiRk4HighHzTest.kt`**

```kotlin
package dev.minkoi.app.coui

import kotlin.math.abs
import kotlin.test.*

class CouiRk4HighHzTest {
    @Test fun rk4_spring_back_matches_between_60hz_and_240hz_over_250ms() {
        val scroller60 = CouiReboundOverScroller(1.0f).apply { notifyEdgeReached(start = 120, edge = 0, min = 0, max = 0) }
        val scroller240 = CouiReboundOverScroller(1.0f).apply { notifyEdgeReached(start = 120, edge = 0, min = 0, max = 0) }
        repeat(15) { i -> scroller60.update(nowMs = (i + 1) * 16L, frameDeltaSec = 1f / 60f) }
        repeat(60) { i -> scroller240.update(nowMs = (i + 1) * 4L, frameDeltaSec = 1f / 240f) }
        val diff = abs(scroller60.position - scroller240.position)
        assertTrue(diff < 6.0, "60Hz (${scroller60.position}) vs 240Hz (${scroller240.position}) diverged by $diff")
    }

    @Test fun rk4_clamps_background_tab_dt_spike_without_nan_or_explosion() {
        val scroller = CouiReboundOverScroller(1.0f).apply { notifyEdgeReached(start = 100, edge = 0, min = 0, max = 0) }
        scroller.update(nowMs = 800L, frameDeltaSec = 0.8f)
        assertFalse(scroller.position.isNaN())
        assertFalse(scroller.velocity.isNaN())
        assertTrue(scroller.position in -20.0..120.0)
    }
}
```

- [ ] **Step 2: Run test to verify failure**
  - Run: `$env:JAVA_HOME='C:\Users\Admin\AppData\Local\Programs\OTE-Toolchain\jdk-17.0.20.1+1'; $env:CHROME_BIN='C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe'; Push-Location minkoi-cmp; .\gradlew :composeApp:wasmJsBrowserTest; Pop-Location`
  - Expected: FAIL (`Unresolved reference: CouiReboundOverScroller`).

- [ ] **Step 3: Implement the 6 pure COUI files**
  - `CouiTheme.kt`: Exact Warm Alabaster Light (`#EAE7DF` bg, `0xBDF5F2EA` surface, `#262B33` text, `lerp(primary, 0xFF101826, 0.52f)` accentInk) and Obsidian Aether Dark (`#101217` bg, `0xAD191C23` surface, `#F1F2F5` text, `lerp(primary, White, 0.22f)` accentInk).
  - `CouiSquircle.kt`, `CouiMaterialBlur.kt`, `CouiTouchMotion.kt`, `CouiButton.kt` (every clickable button sets `PointerIcon.Hand`).
  - `CouiOverScroll.kt`: Fix `CouiReboundOverScroller.update` to clamp `refreshTime = frameDeltaSec.coerceIn(0.002f, 0.05f)` (removing the old `0.008f` floor that broke 144Hz/240Hz!) and remove the single-step `abs(before - position) > 0.5` inner loop amplification on tiny `dt` so RK4 advances strictly by `refreshTime` once per frame.

- [ ] **Step 4: Run `wasmJsBrowserTest` to verify Task 3 passes**
  - Run: `$env:JAVA_HOME='C:\Users\Admin\AppData\Local\Programs\OTE-Toolchain\jdk-17.0.20.1+1'; $env:CHROME_BIN='C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe'; Push-Location minkoi-cmp; .\gradlew :composeApp:wasmJsBrowserTest; Pop-Location`
  - Expected: `BUILD SUCCESSFUL` (all `CouiRk4HighHzTest` + prior tests pass).

- [ ] **Step 5: Commit Task 3**
  - `git add minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/coui/ minkoi-cmp/composeApp/src/commonTest/kotlin/dev/minkoi/app/coui/`
  - `git commit -m "feat(wasm): pure COUI 17 material system and 240Hz-safe RK4 overscroll"`

---

### Task 4: Pure `AndroidLiquidGlass` Controls (Smart Backdrop `LiquidButton`, H+V `LiquidSlider` + Hover Lyric Tooltip, Dual-Drag `LiquidCategoryNav`)

**Files:**
- Create: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/liquid/LiquidMotion.kt`
- Create: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/liquid/LiquidButton.kt`
- Create: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/liquid/LiquidSlider.kt`
- Create: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/liquid/LiquidCategoryNav.kt`
- Test: `minkoi-cmp/composeApp/src/commonTest/kotlin/dev/minkoi/app/liquid/LiquidGeometryTest.kt`

**Interfaces:**
- Consumes: `com.kyant.backdrop.*`, `com.kyant.shapes.Capsule`, `CouiTheme.fonts` (font tokens only — ZERO COUI physics!).
- Produces:
  - `DampedDragAnimation` (horizontal or vertical), `InteractiveHighlight(animationScope)` exposing `pressProgress: Float`, `hoverProgress: Float`, `pointerPosition: Offset`, `modifier`, `drawHighlight`
  - `LiquidButtonStyle` (`Transparent`, `Surface`, `Tinted`), `LiquidButton(onClick, backdrop, isDark, modifier, style, tint, cornerRadius, minWidth, minHeight, contentPadding, alwaysLiveBackdrop: Boolean = false, enabled: Boolean = true, content)`
  - `computeSeekTooltipCenterX(posFrac: Float, trackWidthPx: Float, tipWidthPx: Float, edgePadPx: Float = 8f): Float`
  - `buildSeekTooltipPayload(posFrac: Float, durationSec: Double, lyricPeek: ((Double) -> String?)?): SeekTooltipPayload` (`timeLabel: String`, `lyricLine: String?`)
  - `LiquidSlider(value: () -> Float, onValueChange: (Float) -> Unit, backdrop: Backdrop, accentColor: Color, isDark: Boolean, modifier, valueRange, trackHeight, thumbWidth, thumbHeight, tooltipDurationSec: Double? = null, lyricPeekProvider: ((Double) -> String?)? = null, onValueChangeFinished: ((Float) -> Unit)? = null)`
  - `LiquidVerticalSlider(value: () -> Float, onValueChange: (Float) -> Unit, backdrop: Backdrop, accentColor: Color, isDark: Boolean, modifier, valueRange: ClosedFloatingPointRange<Float> = -12f..12f, trackWidth: Dp = 6.dp, thumbWidth: Dp = 26.dp, thumbHeight: Dp = 18.dp, onValueChangeFinished: ((Float) -> Unit)? = null)`
  - `CategoryNavTab(id: String, iconGlyph: String?, label: String, count: Int, accentColor: Color)`
  - `CategoryNavDragDecision` (`shouldCancelTabClick(totalDragPx: Float, slopPx: Float): Boolean`)
  - `LiquidCategoryNavBar(tabs: List<CategoryNavTab>, selectedId: String, onSelect: (String) -> Unit, backdrop: Backdrop, accentColor: Color, isDark: Boolean, modifier)`

- [ ] **Step 1: Write the failing test `LiquidGeometryTest.kt`**

```kotlin
package dev.minkoi.app.liquid

import kotlin.test.*

class LiquidGeometryTest {
    @Test fun seek_tooltip_clamps_cleanly_at_left_and_right_edges_with_wide_lyric() {
        val leftX = computeSeekTooltipCenterX(posFrac = 0.0f, trackWidthPx = 400f, tipWidthPx = 220f, edgePadPx = 8f)
        assertEquals(118f, leftX, 0.5f)
        val rightX = computeSeekTooltipCenterX(posFrac = 1.0f, trackWidthPx = 400f, tipWidthPx = 220f, edgePadPx = 8f)
        assertEquals(282f, rightX, 0.5f)
        val centerX = computeSeekTooltipCenterX(posFrac = 0.5f, trackWidthPx = 400f, tipWidthPx = 220f, edgePadPx = 8f)
        assertEquals(200f, centerX, 0.5f)
    }

    @Test fun seek_tooltip_payload_omits_lyric_when_duration_invalid_or_instrumental() {
        val noDur = buildSeekTooltipPayload(0.5f, durationSec = 0.0) { "stale lyric" }
        assertEquals("0:00", noDur.timeLabel)
        assertNull(noDur.lyricLine)
        val inst = buildSeekTooltipPayload(0.5f, durationSec = 200.0) { null }
        assertEquals("1:40", inst.timeLabel)
        assertNull(inst.lyricLine)
        val synced = buildSeekTooltipPayload(0.4f, durationSec = 200.0) { "この部屋から見えてる景色を全部" }
        assertEquals("1:20", synced.timeLabel)
        assertEquals("この部屋から見えてる景色を全部", synced.lyricLine)
    }

    @Test fun category_nav_cancels_tab_click_once_kieu2_drag_exceeds_slop() {
        assertFalse(CategoryNavDragDecision.shouldCancelTabClick(totalDragPx = 4.5f, slopPx = 6f))
        assertTrue(CategoryNavDragDecision.shouldCancelTabClick(totalDragPx = 6.1f, slopPx = 6f))
    }
}
```

- [ ] **Step 2: Run test to verify failure**
  - Run: `$env:JAVA_HOME='C:\Users\Admin\AppData\Local\Programs\OTE-Toolchain\jdk-17.0.20.1+1'; $env:CHROME_BIN='C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe'; Push-Location minkoi-cmp; .\gradlew :composeApp:wasmJsBrowserTest; Pop-Location`
  - Expected: FAIL (`Unresolved reference: computeSeekTooltipCenterX`).

- [ ] **Step 3: Implement `LiquidMotion.kt`, `LiquidButton.kt`, `LiquidSlider.kt`, and `LiquidCategoryNav.kt`**
  - `LiquidMotion.kt`: Pure `AndroidLiquidGlass` `DampedDragAnimation` (supports horizontal & vertical drag) + `InteractiveHighlight` tracking hover enter/exit/move + press down/up + `tanh` fluid swell.
  - `LiquidButton.kt`: Smart GPU backdrop budget — when `!alwaysLiveBackdrop && interactiveHighlight.pressProgress <= 0.01f && interactiveHighlight.hoverProgress <= 0.01f`, draw lightweight crisp glass rim + gradient highlight (0 extra FBO blur passes); when hovered/pressed OR `alwaysLiveBackdrop = true`, activate full `drawBackdrop(vibrancy + blur + lens)`. Always apply `PointerIcon.Hand` when `enabled`.
  - `LiquidSlider.kt`:
    - Horizontal `LiquidSlider`: listens to `PointerEventType.Enter / Move / Exit` (WITHOUT requiring press!) so hovering anywhere along the Seek bar shows the floating pill tooltip (`1:20` accent monospace + `lyricLine` single-line ellipsis when non-null) clamped via `computeSeekTooltipCenterX`; remains visible while scrubbing; full `kyant0:backdrop` optical pill thumb + `PointerIcon.Hand`.
    - Vertical `LiquidVerticalSlider`: bottom-to-top `-12f..12f` EQ fader with live `kyant0:backdrop` glass pill thumb, center `0dB` tick mark, active accent fill from center `0dB` (matching 5.5 EQ visual), and `PointerIcon.Hand`.
  - `LiquidCategoryNav.kt`: Natural per-tab full widths measured via `onPlaced` (`maxLines = 1, softWrap = false`, zero `"..."`), dynamic `translationX + width` gliding optical lens pill, `CompositingStrategy.Offscreen + BlendMode.DstIn` soft left/right edge dissolve when scrollable, **Kiểu 1** active pill 1:1 drag + `1.15x` swell + edge auto-pan, **Kiểu 2** free rail drag (`6dp` slop, cancels click via `CategoryNavDragDecision`, `exponentialDecay` fling) + PC mouse wheel horizontal scroll, `PointerIcon.Hand`.

- [ ] **Step 4: Run `wasmJsBrowserTest` to verify Task 4 passes**
  - Run: `$env:JAVA_HOME='C:\Users\Admin\AppData\Local\Programs\OTE-Toolchain\jdk-17.0.20.1+1'; $env:CHROME_BIN='C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe'; Push-Location minkoi-cmp; .\gradlew :composeApp:wasmJsBrowserTest; Pop-Location`
  - Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 5: Commit Task 4**
  - `git add minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/liquid/ minkoi-cmp/composeApp/src/commonTest/kotlin/dev/minkoi/app/liquid/`
  - `git commit -m "feat(wasm): pure AndroidLiquidGlass controls with smart backdrop, V-sliders, hover lyric tip and dual-drag nav"`

---

### Task 5: Pure `Miuix` Overlay Coordinator, Non-Blocking Desktop Anchored Popover & Mobile Bottom Sheet

**Files:**
- Create: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/miuix/OverlayCoordinator.kt`
- Create: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/miuix/DesktopAnchoredPopover.kt`
- Create: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/miuix/MobileBottomSheet.kt`
- Create: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/miuix/MiuixSwitch.kt`
- Test: `minkoi-cmp/composeApp/src/commonTest/kotlin/dev/minkoi/app/miuix/OverlayPlacementTest.kt`

**Interfaces:**
- Consumes: `CouiMaterialBlurDefaults`, `couiMaterialBlur`, `CouiSquircleShape`, `CouiTheme` (Task 3), `com.kyant.backdrop.Backdrop`, `top.yukonga.miuix.kmp.overlay.OverlayBottomSheet`, `top.yukonga.miuix.kmp.basic.Switch`.
- Produces:
  - `enum class MinkoiOverlayId { None, More, Sleep, Eq, Playlist, Visualizer, Lyrics }`
  - `data class AnchorBoundsPx(left: Float, top: Float, right: Float, bottom: Float)`
  - `@Stable class OverlayCoordinator`: `var active: MinkoiOverlayId`, `fun open(id)`, `fun toggle(id)`, `fun closeAll()`, `fun isOpen(id): Boolean`, `fun registerAnchor(key: String, bounds: AnchorBoundsPx)`, `fun anchor(key: String): AnchorBoundsPx?`
  - `enum class PopoverPlacement { BelowLeft, BelowCenter, BelowRight, BesideStageRight, RightColumnLyrics }`
  - `data class PopoverLayoutPx(left: Float, top: Float, originFracX: Float, originFracY: Float, flippedUp: Boolean)`
  - `fun computeAnchoredPopoverLayout(anchor: AnchorBoundsPx, viewportWidth: Float, viewportHeight: Float, popoverWidth: Float, popoverHeight: Float, placement: PopoverPlacement, edgePad: Float = 12f, gap: Float = 10f): PopoverLayoutPx`
  - `DesktopAnchoredPopover(visible: Boolean, anchor: AnchorBoundsPx?, placement: PopoverPlacement, width: Dp, maxHeight: Dp, stageBackdrop: Backdrop, onDismiss: () -> Unit, content: @Composable () -> Unit)`
  - `MobileBottomSheet(show: Boolean, stageBackdrop: Backdrop, onDismiss: () -> Unit, maxHeightFraction: Float = 0.88f, content: @Composable () -> Unit)`
  - `MinkoiMiuixSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier)`

- [ ] **Step 1: Write the failing test `OverlayPlacementTest.kt`**

```kotlin
package dev.minkoi.app.miuix

import kotlin.test.*

class OverlayPlacementTest {
    @Test fun overlay_coordinator_enforces_single_open_overlay_at_a_time() {
        val coord = OverlayCoordinator()
        coord.open(MinkoiOverlayId.Eq)
        assertTrue(coord.isOpen(MinkoiOverlayId.Eq))
        coord.open(MinkoiOverlayId.Playlist)
        assertFalse(coord.isOpen(MinkoiOverlayId.Eq))
        assertTrue(coord.isOpen(MinkoiOverlayId.Playlist))
        coord.toggle(MinkoiOverlayId.Playlist)
        assertEquals(MinkoiOverlayId.None, coord.active)
    }

    @Test fun visualizer_beside_stage_places_right_of_avatar_without_covering_it() {
        val avatarStage = AnchorBoundsPx(left = 180f, top = 160f, right = 420f, bottom = 400f)
        val layout = computeAnchoredPopoverLayout(
            anchor = avatarStage, viewportWidth = 1440f, viewportHeight = 900f,
            popoverWidth = 344f, popoverHeight = 360f, placement = PopoverPlacement.BesideStageRight, gap = 12f,
        )
        assertEquals(432f, layout.left, 0.5f)
        assertTrue(layout.left >= avatarStage.right)
    }

    @Test fun below_center_flips_above_trigger_when_bottom_space_is_insufficient() {
        val trigger = AnchorBoundsPx(left = 700f, top = 740f, right = 744f, bottom = 784f)
        val layout = computeAnchoredPopoverLayout(
            anchor = trigger, viewportWidth = 1440f, viewportHeight = 900f,
            popoverWidth = 330f, popoverHeight = 320f, placement = PopoverPlacement.BelowCenter,
        )
        assertTrue(layout.flippedUp)
        assertTrue(layout.top + 320f <= trigger.top)
    }

    @Test fun right_column_lyrics_anchors_over_audio_suite_without_covering_left_avatar() {
        val trigger = AnchorBoundsPx(left = 860f, top = 360f, right = 904f, bottom = 404f)
        val layout = computeAnchoredPopoverLayout(
            anchor = trigger, viewportWidth = 1440f, viewportHeight = 900f,
            popoverWidth = 440f, popoverHeight = 520f, placement = PopoverPlacement.RightColumnLyrics,
        )
        assertTrue(layout.left >= 520f, "Lyrics popover left (${layout.left}) must leave left Avatar uncovered")
        assertTrue(layout.left + 440f <= 1440f - 12f)
    }
}
```

- [ ] **Step 2: Run test to verify failure**
  - Run: `$env:JAVA_HOME='C:\Users\Admin\AppData\Local\Programs\OTE-Toolchain\jdk-17.0.20.1+1'; $env:CHROME_BIN='C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe'; Push-Location minkoi-cmp; .\gradlew :composeApp:wasmJsBrowserTest; Pop-Location`
  - Expected: FAIL (`Unresolved reference: OverlayCoordinator`).

- [ ] **Step 3: Implement `OverlayCoordinator.kt`, `DesktopAnchoredPopover.kt`, `MobileBottomSheet.kt`, and `MiuixSwitch.kt`**
  - `DesktopAnchoredPopover.kt`: Renders inside the root overlay `Box` (same coordinate space as `stageBackdrop` so live COUI `CouiMaterialBlur` refracts accurately!). Uses a **100% transparent** outside tap interceptor (NO darkened fullscreen scrim!) + interruptible Miuix spring morph (`dampingRatio = 0.86f, stiffness = 420f`, scale `0.90f -> 1.0f`, alpha `0f -> 1f`, `TransformOrigin(originFracX, originFracY)` anchored to the trigger!).
  - `MobileBottomSheet.kt`: Wraps `top.yukonga.miuix.kmp.overlay.OverlayBottomSheet` with COUI `CouiMaterialBlurDefaults.dialog(isDark)`, `CouiSquircleShape(28.dp)`, and top swipe handle `—`.
  - `MiuixSwitch.kt`: Wraps `top.yukonga.miuix.kmp.basic.Switch` with `PointerIcon.Hand`.

- [ ] **Step 4: Run `wasmJsBrowserTest` to verify Task 5 passes**
  - Run: `$env:JAVA_HOME='C:\Users\Admin\AppData\Local\Programs\OTE-Toolchain\jdk-17.0.20.1+1'; $env:CHROME_BIN='C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe'; Push-Location minkoi-cmp; .\gradlew :composeApp:wasmJsBrowserTest; Pop-Location`
  - Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 5: Commit Task 5**
  - `git add minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/miuix/ minkoi-cmp/composeApp/src/commonTest/kotlin/dev/minkoi/app/miuix/`
  - `git commit -m "feat(wasm): pure Miuix OverlayCoordinator, non-blocking DesktopAnchoredPopover and MobileBottomSheet"`

---

### Task 6: Visual Effects, 4-Mode Visualizer & High-Hz / LTPO Engine

**Files:**
- Create: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/effects/FluidBackgroundExpect.kt`
- Create: `minkoi-cmp/composeApp/src/wasmJsMain/kotlin/dev/minkoi/app/effects/FluidBackgroundActual.kt`
- Create: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/effects/AdaptiveParticlesLayer.kt`
- Create: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/effects/AvatarVisualizerStage.kt`
- Create: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/effects/VinylPlatter.kt`
- Create: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/effects/LiveMiniEqBars.kt`
- Create: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/effects/VizMiniPreviewIcon.kt`

**Interfaces:**
- Consumes: `AudioReactivityStore`, `MinkoiMediaBridge` (Task 2), `CouiTheme` (Task 3), `LiquidButton` (Task 4), `AnchorBoundsPx` (Task 5).
- Produces:
  - `@Immutable data class VisualizerStyleOption(id: String, name: String, note: String)` & `MINKOI_VIZ_STYLES` (`crown / Aurora Crown`, `halo / Spectral Halo`, `manga / Manga Soundwave`, `kinetic / Kinetic Orbit`)
  - `expect @Composable fun FluidBackgroundShaderLayer(accentPrimary: Color, accentSecondary: Color, isDark: Boolean, isZenMode: Boolean, reactivityStore: AudioReactivityStore, isDocumentHidden: () -> Boolean, modifier: Modifier = Modifier)`
  - `@Composable fun AdaptiveParticlesLayer(particleTheme: String, accentColor: Color, isDark: Boolean, isZenMode: Boolean, isMobile: Boolean, isDocumentHidden: () -> Boolean, modifier: Modifier = Modifier)`
  - `@Composable fun AvatarVisualizerStage(avatarBitmap: ImageBitmap?, accentColor: Color, accentSecondary: Color, isDark: Boolean, isPlaying: Boolean, visualizerStyle: String, vizIntensity: Float, vizReactivity: Float, reactivityStore: AudioReactivityStore, mediaBridge: MinkoiMediaBridge, stageBackdrop: Backdrop, isMobile: Boolean, onAvatarClick: () -> Unit, onOpenVisualizerMenu: () -> Unit, onStagePositioned: (AnchorBoundsPx) -> Unit, onVizButtonPositioned: (AnchorBoundsPx) -> Unit, modifier: Modifier = Modifier)`
  - `@Composable fun VinylPlatter(albumBitmap: ImageBitmap?, accentColor: Color, isDark: Boolean, isPlaying: Boolean, reactivityStore: AudioReactivityStore, size: Dp = 64.dp, modifier: Modifier = Modifier)`
  - `@Composable fun LiveMiniEqBars(accentColor: Color, isPlaying: Boolean, reactivityStore: AudioReactivityStore, modifier: Modifier = Modifier)`
  - `@Composable fun VizMiniPreviewIcon(styleId: String, accentColor: Color, isDark: Boolean, modifier: Modifier = Modifier)`

- [ ] **Step 1: Implement `FluidBackgroundExpect.kt` & `FluidBackgroundActual.kt`**
  - Render SKSL FBM fluid shader via `drawIntoCanvas { canvas -> skiaPaint.shader = ...; canvas.skiaCanvas.drawRect(...) }` (never deprecated `nativeCanvas`, never `ShaderBrush`) at internal `0.28f` resolution scale (`renderW = (size.width * 0.28f).coerceAtLeast(1f)`).
  - Read `reactivityStore.bass` & `reactivityStore.frameTick` directly inside draw scope; advance shader clock via `withFrameNanos` normalized by `dt.coerceIn(0.002f, 0.05f)`; suspend completely when `isZenMode || isDocumentHidden()`. Use `rememberUpdatedState` for all props read in `LaunchedEffect`.

- [ ] **Step 2: Implement `AdaptiveParticlesLayer.kt`**
  - Support all 5 themes (`snow`, `stardust`, `sakura`, `twilight`, `ocean`), cap mobile count (`16` normal / `24` Zen vs Desktop `28` normal / `42` Zen) to keep LTPS 120Hz phones rock-solid, normalize all motion by `dt.coerceIn(0.002f, 0.05f)`, pause cleanly when `isDocumentHidden()`.

- [ ] **Step 3: Implement `AvatarVisualizerStage.kt`, `VinylPlatter.kt`, `LiveMiniEqBars.kt`, and `VizMiniPreviewIcon.kt`**
  - `AvatarVisualizerStage`: VSync `withFrameNanos` loop samples `mediaBridge.sampleAudioReactivityInto(reactivityStore, nowMs)` and steps the 4 analytic spring modes (`crown`, `halo`, `manga`, `kinetic`) scaled by `vizIntensity (0.55..1.40)` and `vizReactivity (0.45..1.45)`. **LTPO idle-parking:** `LaunchedEffect(isPlaying, visualizerStyle, vizIntensity, vizReactivity)` runs until `!isPlaying && reactivityStore.shouldParkForLtpo()`, then exits the frame loop so LTPO screens drop to 1–10Hz with zero wakeups! Avatar `Image` uses `filterQuality = FilterQuality.High`, clickable with `PointerIcon.Hand` to cycle next Waifu persona (`onAvatarClick`). Reports both `avatarStage` bounds and `Visualizer` trigger bounds for side-popover placement.
  - `VinylPlatter`: `FilterQuality.High` art, spins via `withFrameNanos` ONLY while `isPlaying` (zero wakeups when paused!), reads `reactivityStore.bass` inside draw scope for radial glow.
  - `LiveMiniEqBars` & `VizMiniPreviewIcon`: draw-scope-only Canvas rendering.

- [ ] **Step 4: Compile Wasm target to verify zero warnings/errors**
  - Run: `$env:JAVA_HOME='C:\Users\Admin\AppData\Local\Programs\OTE-Toolchain\jdk-17.0.20.1+1'; Push-Location minkoi-cmp; .\gradlew :composeApp:compileKotlinWasmJs; Pop-Location`
  - Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 5: Commit Task 6**
  - `git add minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/effects/ minkoi-cmp/composeApp/src/wasmJsMain/kotlin/dev/minkoi/app/effects/`
  - `git commit -m "feat(wasm): 0.28x SKSL fluid shader, 5-theme particles, 4-mode VSync visualizer and LTPO idle-parking"`

---

### Task 7: Shared Widgets & Zen Mode Overlay (3-Phase Morph + Borderless `ZenInkText` + Elastic Liquid Dock)

**Files:**
- Create: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/ui/shared/MinkoiIcons.kt`
- Create: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/ui/shared/MinkoiSharedWidgets.kt`
- Create: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/ui/zen/ZenModeOverlay.kt`
- Test: `minkoi-cmp/composeApp/src/commonTest/kotlin/dev/minkoi/app/ui/zen/ZenMorphMathTest.kt`

**Interfaces:**
- Consumes: `MinkoiPersona`, `MinkoiTrack`, `LyricsDocument`, `LyricsLayerMode`, `LyricsEngine` (Task 1), `AudioReactivityStore` (Task 2), `CouiTheme`, `CouiButton`, `CouiSquircleShape` (Task 3), `LiquidButton` (Task 4), `VinylPlatter`, `LiveMiniEqBars` (Task 6).
- Produces:
  - `MinkoiIcons` (FA Solid/Regular/Brands glyphs + `VerifiedCheckBadge`, `RepeatOneBadge`)
  - `WaifuPersonaCard(persona, avatarBitmap, isSelected, onClick, modifier)` (pure `CouiButton` + `FilterQuality.High`)
  - `NewPersonaPlaceholderCard(onClick, modifier)` (dashed outline)
  - `TrackMetaStage(track, persona, albumBitmap, isFavorite, isPlaying, reactivityStore, stageBackdrop, onCategoryClick, onToggleFavorite, modifier)`
  - `IqooNoticeBanner(visible, onDismiss, modifier)`
  - `MinkoiFooter(modifier)`
  - `MinkoiToastHost(message: String?, iconGlyph: String, stageBackdrop: Backdrop, modifier)`
  - `ZenMorphState(cardAlpha, cardTranslateYDp, cardScale, headerAlpha, headerTranslateYDp, headerScale, bannerScale, dockAlpha, dockTranslateYDp, dockScale)` & `fun computeZenMorphState(f: Float): ZenMorphState`
  - `ZenModeOverlay(zenProgress: Float, isZenMode: Boolean, isMobile: Boolean, track: MinkoiTrack, persona: MinkoiPersona, isPlaying: Boolean, progressFraction: Float, lyricsDoc: LyricsDocument?, currentTimeMs: Long, userOffsetSec: Float, layerMode: LyricsLayerMode, showZenLyrics: Boolean, stageBackdrop: Backdrop, onPrev: () -> Unit, onTogglePlay: () -> Unit, onNext: () -> Unit, onToggleZenLyrics: () -> Unit, onExitZen: () -> Unit)`

- [ ] **Step 1: Write the failing test `ZenMorphMathTest.kt`**

```kotlin
package dev.minkoi.app.ui.zen

import kotlin.test.*

class ZenMorphMathTest {
    @Test fun three_phase_zen_morph_matches_55_exact_choreography() {
        val rest = computeZenMorphState(0f)
        assertEquals(1f, rest.cardAlpha, 0.001f)
        assertEquals(1f, rest.bannerScale, 0.001f)
        assertEquals(0f, rest.dockAlpha, 0.001f)

        val midPhase = computeZenMorphState(0.56f)
        assertEquals(0f, midPhase.cardAlpha, 0.001f)
        assertTrue(midPhase.dockAlpha > 0f)

        val fullZen = computeZenMorphState(1f)
        assertEquals(0f, fullZen.cardAlpha, 0.001f)
        assertEquals(1.018f, fullZen.bannerScale, 0.0005f)
        assertEquals(1f, fullZen.dockAlpha, 0.001f)
        assertEquals(1f, fullZen.dockScale, 0.001f)
        assertEquals(0f, fullZen.dockTranslateYDp, 0.001f)
    }
}
```

- [ ] **Step 2: Run test to verify failure**
  - Run: `$env:JAVA_HOME='C:\Users\Admin\AppData\Local\Programs\OTE-Toolchain\jdk-17.0.20.1+1'; $env:CHROME_BIN='C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe'; Push-Location minkoi-cmp; .\gradlew :composeApp:wasmJsBrowserTest; Pop-Location`
  - Expected: FAIL (`Unresolved reference: computeZenMorphState`).

- [ ] **Step 3: Implement `MinkoiIcons.kt`, `MinkoiSharedWidgets.kt`, and `ZenModeOverlay.kt`**
  - `computeZenMorphState(f)`: exact port of `js/features.js:179-203` (`cardFade = easeOutQuad(1 - clamp01(f / 0.56))`, `dockProgress = clamp01((f - 0.32) / 0.68)`, `dockAlpha = easeOutQuad(dockProgress)`, `bannerScale = 1f + 0.018f * f`).
  - `ZenInkText`: draws ONLY multi-layer borderless text (`jp`, `romaji`, `vi` per `LyricsLayerMode`) with crisp dark/light outline stroke (`DrawStyle = Stroke(...)`) + soft `Shadow` directly over wallpaper — **ZERO blur box, ZERO background fill, ZERO border rectangle**. Driven by `LyricsEngine.computeZenBreathing(lyricsDoc, effectiveTimeMs)` for breathing fade-in/out.
  - `#zen-mini-dock`: pure `AndroidLiquidGlass` `drawBackdrop` (`vibrancy + blur + lens`, `alwaysLiveBackdrop = true`) with interactive `tanh` fluid drag swell; 1-row horizontal pill on Desktop (`>= 861dp`) and 2-row compact pill on Mobile (`< 861dp`); thin accent progress strip at bottom; Prev, Play/Pause, Next, CC lyrics toggle (`minkoi_zen_lyrics_visible`), Exit Zen.

- [ ] **Step 4: Run `wasmJsBrowserTest` to verify Task 7 passes**
  - Run: `$env:JAVA_HOME='C:\Users\Admin\AppData\Local\Programs\OTE-Toolchain\jdk-17.0.20.1+1'; $env:CHROME_BIN='C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe'; Push-Location minkoi-cmp; .\gradlew :composeApp:wasmJsBrowserTest; Pop-Location`
  - Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 5: Commit Task 7**
  - `git add minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/ui/shared/ minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/ui/zen/ minkoi-cmp/composeApp/src/commonTest/kotlin/dev/minkoi/app/ui/zen/`
  - `git commit -m "feat(wasm): shared COUI widgets and 3-phase Zen Mode with borderless ZenInkText + Liquid Dock"`

---

### Task 8: Dedicated Desktop Shell (`DesktopScrollbar`, `DesktopHeader`, All 6 Non-Blocking `DesktopPopovers`, `MinkoiDesktopLayout`)

**Files:**
- Create: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/ui/shared/MinkoiUiContract.kt`
- Create: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/ui/desktop/DesktopScrollbar.kt`
- Create: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/ui/desktop/DesktopHeader.kt`
- Create: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/ui/desktop/DesktopPopovers.kt`
- Create: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/ui/desktop/MinkoiDesktopLayout.kt`

**Interfaces:**
- Consumes: All interfaces from Tasks 1–7.
- Produces:
  - `@Stable data class MinkoiUiState(...)` & `data class MinkoiUiActions(...)` (placed in `ui/shared/MinkoiUiContract.kt` or top of `StudioRoot` — put in `dev/minkoi/app/ui/shared/MinkoiUiContract.kt` as part of Task 8 so BOTH Desktop and Mobile share one crisp immutable/callback contract!)
  - `@Composable fun DesktopScrollbar(scrollState: ScrollState, modifier: Modifier = Modifier)`
  - `@Composable fun DesktopHeader(state: MinkoiUiState, actions: MinkoiUiActions, stageBackdrop: Backdrop, onMorePositioned: (AnchorBoundsPx) -> Unit, modifier: Modifier = Modifier)`
  - `@Composable fun DesktopPopoverHost(state: MinkoiUiState, actions: MinkoiUiActions, overlayCoordinator: OverlayCoordinator, stageBackdrop: Backdrop)`
  - `@Composable fun MinkoiDesktopLayout(state: MinkoiUiState, actions: MinkoiUiActions, reactivityStore: AudioReactivityStore, mediaBridge: MinkoiMediaBridge, overlayCoordinator: OverlayCoordinator, scrollState: ScrollState, stageBackdrop: Backdrop, cardBackdrop: Backdrop, zenMorph: ZenMorphState, modifier: Modifier = Modifier)`

- [ ] **Step 1: Create `MinkoiUiContract.kt` defining `MinkoiUiState` & `MinkoiUiActions`**
  - Holds all UI state (`isDark`, `currentPersona`, `currentTrack`, `isPlaying`, `currentTimeSec`, `durationSec`, `isRemainingTimeMode`, `volumePercent`, `isMuted`, `speedIndex`, `isShuffle`, `repeatMode`, `activeFilter`, `favoriteIds`, `eqPresetId`, `eqGains`, `isCrossfadeEnabled`, `sleepMode`, `sleepRemainingSec`, `visualizerStyle`, `vizIntensity`, `vizReactivity`, `lyricsDoc`, `lyricsDiagnostics`, `lyricsLayerMode`, `lyricsViewMode`, `lyricsOffsetSec`, `isTapSyncMode`, `isLyricsEditorOpen`, `lyricsEditorDraft`, `lyricsEditorPreviewMsg`, `playlistSearchQuery`, `clockText`, `discordPresence`, `sfxEnabled`, `hapticEnabled`, `iqooNoticeDismissed`, `avatarBitmaps`) and typed callbacks (`MinkoiUiActions`) so Desktop and Mobile layouts stay 100% pure presentation shells.

- [ ] **Step 2: Implement `DesktopScrollbar.kt` and `DesktopHeader.kt`**
  - `DesktopScrollbar.kt`: `10dp` wide hit zone pinned to `Alignment.CenterEnd`, translucent rounded pill thumb (`6dp` rest → `8dp` hover/drag) tinted by `CouiTheme.colors.accentInk` / `labelTertiary`, supports pointer vertical drag-to-scroll + track click jump + `PointerIcon.Hand`; returns early (auto-hides) when `scrollState.maxValue == 0`.
  - `DesktopHeader.kt`: COUI `CouiMaterialBlurDefaults.header(isDark)` top bar (`maxWidth = 1120.dp`), `MK` monogram + `MINKOI V5` + `PERSONAL WAIFU ARCHIVE`, monospace `clockText` (`HH:mm:ss ICT`), pulsing emerald `AVAILABLE` pill (or Lanyard `ONLINE/IDLE/DND/SPOTIFY` when configured), Zen icon button, `More ⋮` button registering `"more"` anchor, and Theme toggle (`☀/🌙`).

- [ ] **Step 3: Implement `DesktopPopovers.kt` (ALL 6 Non-Blocking Anchored Popovers)**
  - Mount each via `DesktopAnchoredPopover` (ZERO dark scrim, Miuix spring morph from anchor, live `CouiMaterialBlur`):
    1. **More (`240dp`, `BelowRight` on `"more"`):** Sao chép liên kết, Chia sẻ hồ sơ, Chụp ảnh thẻ (PNG 1200×675), Âm thanh tương tác (Bật/Tắt), Rung khi chạm (Bật/Tắt).
    2. **Sleep (`280dp`, `BelowLeft` on `"sleep"`):** `Tắt hẹn giờ`, `15 phút`, `30 phút`, `45 phút`, `60 phút`, **`Hết bài hiện tại`** + active countdown readout.
    3. **Studio 5-Band EQ (`330dp`, `BelowCenter` on `"eq"`):** 5 vertical `LiquidVerticalSlider`s (`60Hz, 250Hz, 1kHz, 4kHz, 12kHz`, `-12..+12dB` with live `+XdB` top readouts) + scrollable 6 Presets list + **`Chuyển bài êm dịu (Crossfade)`** row with pure `MinkoiMiuixSwitch`.
    4. **Playlist (`350dp × max 520dp`, `BelowRight` on `"playlist"`):** Header (`ALL TRACKS` / Waifu name + `×`), **Now Playing Mini-Header (`NOW` badge)**, live Search input + clear `×`, scrollable track rows with `FilterQuality.High` thumbnails & Heart `♥`.
    5. **Visualizer (`344dp`, `BesideStageRight` on `"avatarStage"`):** NEVER covers the live dancing Avatar! 2×2 COUI style cards with `VizMiniPreviewIcon` + 2 horizontal `LiquidSlider`s (`Độ nổi bật 55–140%`, `Bám nhạc 45–145%`).
    6. **Lyrics V2 (`440dp × min(540dp, 76vh)`, `RightColumnLyrics` on `"lyrics"`):** Anchored over right Audio Suite column leaving left Avatar + Visualizer 100% uncovered! Includes `LIVE LYRICS`, sync badge (`LINE SYNC`/`WORD`/`SYLLABLE`/`PLAIN`/`INSTRUMENTAL`), `Toàn bài / Focus`, anchored child **`Hiển thị lời`** 6-layer dropdown (`Nhật+Romaji+Việt`, `Nhật+Việt`, `Nhật+Romaji`, `Chỉ Nhật`, `Chỉ Romaji`, `Chỉ Việt`), 5 offset buttons (`-1s, -0.2s, 0.0s, +0.2s, +1s`), floating `Theo lời` recenter button, `Tap to Sync` toggle & tap-line calibration, and full `Editor` sub-view (textarea for LRC/ELRC/TTML/3-layer JSON, file upload button `.json/.ttml/.xml/.lrc/.elrc/.txt`, Kiểm tra định dạng / Diagnostics list, Áp dụng, Xuất LRC, Xuất JSON ba tầng, Khôi phục gốc, and explicit Track 14 reference transcript loader button).

- [ ] **Step 4: Implement `MinkoiDesktopLayout.kt`**
  - 2-column `#main-card` (`maxWidth = 1120.dp`, `CouiMaterialBlurDefaults.card(isDark)`, `CouiSquircleShape(28.dp)`, `couiOverScrollVertical` + `couiRubberSheetStretch(enabled = { scrollState.maxValue == 0 })`):
    - Left column (`~320dp`): `AvatarVisualizerStage`, `MinKoi` + `VerifiedCheckBadge`, `@minkoi`, persona role/title, bio pill `"Tuturu tôi chỉ muốn bình yên ☺"`, 2+1 Social links (`Discord`, `GitHub` row + `TikTok` full row) with `PointerIcon.Hand`.
    - Right column (`weight(1f)`): `STUDIO AUDIO SUITE` header + direct-cycle `1.0X` speed pill (`LiquidButton`) + `X / 34` counter, `LiquidCategoryNavBar`, `TrackMetaStage`, 4 tool buttons (`[🕒, 🎚, ❞, ☰]` registering `"sleep"`, `"eq"`, `"lyrics"`, `"playlist"` anchors), Seek `LiquidSlider` with PC hover-without-click `lyricPeekProvider` + clickable total/remaining time label, Transport row (`Shuffle`, `Prev`, Hero `Play/Pause` with `alwaysLiveBackdrop = true`, `Next`, `Repeat` with `RepeatOneBadge`), Volume row (`Mute` + Volume `LiquidSlider` + `%`), `WAIFU & THEME COLLECTION` 3-col grid (`8` `WaifuPersonaCard`s + `NewPersonaPlaceholderCard`), `IqooNoticeBanner`, and `MinkoiFooter`.
  - Mount `DesktopScrollbar` at `Alignment.CenterEnd` and `DesktopPopoverHost` at root overlay layer (ABOVE `#main-card` and `DesktopHeader`).

- [ ] **Step 5: Compile Wasm target to verify Task 8**
  - Run: `$env:JAVA_HOME='C:\Users\Admin\AppData\Local\Programs\OTE-Toolchain\jdk-17.0.20.1+1'; Push-Location minkoi-cmp; .\gradlew :composeApp:compileKotlinWasmJs; Pop-Location`
  - Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 6: Commit Task 8**
  - `git add minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/ui/shared/MinkoiUiContract.kt minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/ui/desktop/`
  - `git commit -m "feat(wasm): dedicated Desktop shell, interactive scrollbar and all 6 non-blocking anchored popovers"`

---

### Task 9: Dedicated Mobile Shell, Root Orchestration & Clean Entrypoint

**Files:**
- Create: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/ui/mobile/MobileHeader.kt`
- Create: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/ui/mobile/MobileSheets.kt`
- Create: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/ui/mobile/MinkoiMobileLayout.kt`
- Create: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/ui/StudioRoot.kt`
- Create: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/App.kt`
- Create: `minkoi-cmp/composeApp/src/wasmJsMain/kotlin/Main.kt`
- Modify: `minkoi-cmp/composeApp/src/wasmJsMain/resources/index.html`

**Interfaces:**
- Consumes: All interfaces from Tasks 1–8.
- Produces:
  - `@Composable fun MinkoiMobileLayout(state, actions, reactivityStore, mediaBridge, overlayCoordinator, scrollState, stageBackdrop, cardBackdrop, zenMorph, modifier)`
  - `@Composable fun MinkoiStudioRoot(mediaBridge: MinkoiMediaBridge)`
  - `@Composable fun App(mediaBridge: MinkoiMediaBridge)`

- [ ] **Step 1: Implement `MobileHeader.kt`, `MobileSheets.kt`, and `MinkoiMobileLayout.kt`**
  - `MobileHeader.kt`: Compact 1-row COUI header (monogram + brand + status dot + `More ⋮` + theme toggle).
  - `MobileSheets.kt`: All 6 menus (`More`, `Sleep`, `EQ` with 5 vertical `LiquidVerticalSlider`s + 6 Presets + `MinkoiMiuixSwitch` Crossfade, `Playlist` with `NOW` header + Search + Heart, `Visualizer` with compact `maxHeightFraction = 0.56f` so Avatar remains visible above sheet, and full `Lyrics V2` + Editor + Tap to Sync) rendered strictly via `MobileBottomSheet` (pure Miuix `OverlayBottomSheet`).
  - `MinkoiMobileLayout.kt`: Dedicated `< 861dp` 1-column layout (`couiOverScrollVertical`), compact `AvatarVisualizerStage`, horizontal 3-capsule social row, `LiquidCategoryNavBar`, `TrackMetaStage`, 4 tool triggers, Seek & Volume `LiquidSlider`s, Transport row, 2-col (1-col `< 360dp`) Waifu grid, `IqooNoticeBanner`, `MinkoiFooter`, and floating `#zen-fab` (`LiquidButton` pinned bottom-right).

- [ ] **Step 2: Implement `StudioRoot.kt`, `App.kt`, `Main.kt`, and clean `index.html`**
  - `StudioRoot.kt`:
    - Restores all `localStorage` keys (`minkoi_theme`, `minkoi_fav_tracks`, `minkoi_player_filter`, `minkoi_player_shuffle`, `minkoi_player_repeat`, `minkoi_player_speed_idx`, `mahikari_audio_fx`, `minkoi_crossfade`, `minkoi_visualizer_style`, `minkoi_visualizer_intensity`, `minkoi_visualizer_reactivity`, `minkoi_lyrics_mode`, `minkoi_lyrics_layers`, `minkoi_zen_lyrics_visible`, `minkoi_sfx`, `minkoi_haptic`, `minkoi_iqoo_dismissed`, per-track lyrics custom import & `userOffsetSec`).
    - **Zero 30fps root recomposition:** `AudioReactivityStore` lives in `remember { AudioReactivityStore() }` and is mutated ONLY inside `AvatarVisualizerStage`/`Canvas` VSync loops. Coarse playback time (`currentTimeSec`, `durationSec`, ended check) updates at `250ms` ONLY while `isPlaying` (and immediately on seek/track switch), zero timers while paused!
    - Wires `BannerShuffleBag` per persona + viewport role (`pc` when `maxWidth >= 861.dp`, `phone` when `< 861.dp`), smooth wallpaper `Crossfade` with `FilterQuality.High` + `zenMorph.bannerScale`.
    - Loads lyrics asynchronously from `js/lyrics/data/track-${id}.json` (respecting custom `localStorage` overrides and `LyricsEngine.applyTrack14PolicyGuard`).
    - Wires Sleep Timer (`15/30/45/60m` countdown triggering `mediaBridge.fadeOutAndPause(5f)` at `<= 5s`, and `'track'` stopping cleanly at track end).
    - Wires Lanyard Discord poller every `30s` ONLY when `discordId` is a valid 18-digit ID (dormant by default with zero HTTP requests!).
    - Wires Zen Mode 3-phase `Animatable` Miuix spring (`dampingRatio = 0.88f, stiffness = 300f`, 100% interruptible) + `mediaBridge.setZenWakeLock(isZenMode)`.
    - Wires global keyboard shortcuts (`Space`, `Esc`, `Z`, `M`, `J`, `K`, `S`, `R`, `←/→`, `Shift+←/→`, `1`–`8`, `PageUp`/`PageDown`/`Home`/`End` scrolling Desktop `scrollState`).
    - Switches cleanly between `MinkoiDesktopLayout` (`maxWidth >= 861.dp`) and `MinkoiMobileLayout` (`maxWidth < 861.dp`), layered inside `top.yukonga.miuix.kmp.basic.Scaffold`.
  - `Main.kt` & `index.html`: Clean minimal host calling `ComposeViewport("compose-root") { App(WebMediaBridge()) }` and `mediaBridge.notifyAppMounted()`.

- [ ] **Step 3: Run full Wasm compile + all unit tests**
  - Run: `$env:JAVA_HOME='C:\Users\Admin\AppData\Local\Programs\OTE-Toolchain\jdk-17.0.20.1+1'; $env:CHROME_BIN='C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe'; Push-Location minkoi-cmp; .\gradlew :composeApp:wasmJsBrowserTest :composeApp:compileKotlinWasmJs; Pop-Location`
  - Expected: `BUILD SUCCESSFUL` with 100% unit tests green.

- [ ] **Step 4: Commit Task 9**
  - `git add minkoi-cmp/composeApp/src/`
  - `git commit -m "feat(wasm): dedicated Mobile shell, StudioRoot zero-recompose orchestration and clean entrypoint"`

---

### Task 10: Full Webpack Build, Edge D3D11 Playwright Verification, Visual Audit & Whole-Branch Code Review

**Files:**
- Create (artifact scratch, never committed to repo): `<ArtifactDir>/scratch/verify_rebuild/verify_rebuild.mjs`
- Create (artifact scratch): `<ArtifactDir>/scratch/verify_rebuild/serve_rebuild.mjs`

**Interfaces:**
- Consumes: Compiled webpack bundle at `minkoi-cmp/composeApp/build/dist/wasmJs/developmentExecutable/`.
- Produces: Verified build, automated Edge D3D11 pass report (including rAF frame-time & LTPO idle-parking audit), visual screenshots inspected via `read_file`, and clean `code-reviewer` sign-off.

- [ ] **Step 1: Build full Wasm webpack distribution**
  - Run: `$env:JAVA_HOME='C:\Users\Admin\AppData\Local\Programs\OTE-Toolchain\jdk-17.0.20.1+1'; Push-Location minkoi-cmp; .\gradlew :composeApp:wasmJsBrowserDevelopmentWebpack; Pop-Location`
  - Expected: `BUILD SUCCESSFUL` and `composeApp.js` + `.wasm` emitted under `minkoi-cmp/composeApp/build/dist/wasmJs/developmentExecutable/`.

- [ ] **Step 2: Write & run automated Edge D3D11 Playwright verification (`verify_rebuild.mjs`)**
  - Serve `developmentExecutable/` alongside repo root `assets/`, `music/`, `js/lyrics/data/` on a local HTTP port (zero legacy file edits).
  - Run Microsoft Edge D3D11 (`--use-gl=angle --use-angle=d3d11`) covering:
    1. **Health:** 0 console errors, 0 page errors, 0 HTTP 404s, all 16 bundled fonts loaded, zero requests to `api.lanyard.rest` when `discordId=""`.
    2. **Cursors:** Shadow DOM `<canvas>` `style.cursor === 'pointer'` over Play, EQ, Visualizer, Category Nav, Waifu card, right-edge Scrollbar.
    3. **PC (`1440×900` Dark & Light):** Initial views, Category Nav full labels (no `"..."`) + Kiểu 1/Kiểu 2 drag + wheel, right-edge Scrollbar drag, Seekbar mouse-hover lyric tooltip (`1:20 + lyric line`) WITHOUT clicking, all 6 anchored non-blocking popovers (EQ 5 vertical sliders + Crossfade Switch, side Visualizer beside Avatar, Playlist NOW + Search, Sleep `Hết bài hiện tại`, compact right-column Lyrics + `Hiển thị lời` + Editor, More `⋮` with NO Frosted/Liquid toggle), keyboard shortcuts (`1`–`8`, `Z`, `Esc`), and PC Zen Mode (borderless `ZenInkText`, 1-row Liquid Dock).
    4. **Mobile (`390×844 @ 2x` Dark & Light):** Initial views, Miuix Bottom Sheets (EQ, Visualizer keeping Avatar visible, Lyrics), `#zen-fab`, Mobile Zen Mode (2-row Liquid Dock).
    5. **Performance & LTPO Audit:** Measure `rAF` p50/p95 frame delta during active playback (`< 20ms` p95 on 60Hz desktop) and confirm paused idle stability.

- [ ] **Step 3: Visually inspect EVERY captured screenshot via `read_file`**
  - Verify zero jagged edges (`FilterQuality.High`), zero dark fullscreen scrim on PC popovers, zero blur box behind Zen lyrics, crisp Warm Alabaster Light & Obsidian Dark contrast, visible PC scrollbar, visible hover Seek lyric tooltip, and clean Mobile Bottom Sheets. Fix any visual flaw immediately and re-verify!

- [ ] **Step 4: Run `code-reviewer` subagent across the full `feature/wasm-rewrite` diff & verify `git diff main` touches ZERO legacy 5.5 files**
  - Run: `git diff --name-only main` and confirm every path starts with `minkoi-cmp/` or `docs/superpowers/`.
  - Address any Blocking/Important review findings and re-run `wasmJsBrowserTest` + `verify_rebuild.mjs`.

- [ ] **Step 5: Start live local preview server & present verified results to user**
  - Serve the rebuilt app cleanly so the user can test PC & Mobile interactively right away.
