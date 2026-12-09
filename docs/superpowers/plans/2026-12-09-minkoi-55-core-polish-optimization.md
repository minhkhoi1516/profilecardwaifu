# MINKOI 5.5 Core Polish, Full Parity, Typography, Zen Colors & Smart GPU/Cache Engine Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use `superpowers:subagent-driven-development` (recommended) or `superpowers:executing-plans` to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Complete 100% of MINKOI 5.5 core feature parity (zero cuts), luminous translucent COUI 17 glass, soft complete EN/VI/JP/Cyrillic typography, customizable borderless Zen Mode lyrics colors, and a zero-cut Smart Auto GPU/CPU/Driver & Dual-Layer Cache engine on branch `feature/wasm-rewrite`.

**Architecture:** Extends the clean-slate 3-library Kotlin/Compose Multiplatform Wasm studio (`COUI 17` + `AndroidLiquidGlass` + `Miuix`) without breaking module boundaries: introduces pure leaf `dev.minkoi.app.text`, pure `dev.minkoi.app.perf.PerfTierEngine`, pure `ZenLyricTheme`, pre-baked Skia `Smooth` blurred+blended COUI wallpaper caching (true 0 blur FBOs/frame), packed 116-float JS FFT feeding one Kotlin `AudioReactivityEngine` + `AudioReactivityStore`, leaf-isolated `PlaybackClockState`, in-Skia viewport-capped image downscaling, hardened `minkoi-assets-v2` Cache Storage, and complete legacy 5.5 persistence/UX parity.

**Tech Stack:** Kotlin 2.4.21 Multiplatform WasmJS, Compose Multiplatform, Skiko/WebGL, `io.github.kyant0:backdrop:2.0.1`, Miuix KMP, Web Audio API, Cache Storage API, Python `fontTools` (`pyftsubset`), Gradle Wasm Karma (Headless Edge), Playwright Edge D3D11.

**Spec:** `docs/superpowers/specs/2026-12-09-minkoi-55-core-polish-optimization-design.md`

## Global Constraints
- **Branch & Legacy Boundary:** Work exclusively on `feature/wasm-rewrite` inside `minkoi-cmp/` and `docs/superpowers/`. NEVER touch `main` or any legacy root 5.5 file (`index.html`, `css/`, `js/`, `assets/`, `music/`). Verify `git diff --name-only main` shows 0 legacy files.
- **Strict 3-Library Separation:** `dev.minkoi.app.coui.*` stays pure COUI 17; `dev.minkoi.app.liquid.*` stays pure AndroidLiquidGlass (ZERO `coui` physics or `ui.shared` imports — only `CouiTheme.fonts` and pure leaf `dev.minkoi.app.text` allowed); `dev.minkoi.app.miuix.*` stays pure Miuix.
- **Zero Device / GPU / Brand Names on UI:** NEVER display `iQOO`, `Intel`, `HD 3000`, `RTX`, `Adreno`, `Mali`, driver strings, or phone model names in any UI composable or toast. Keep hardware detection strictly internal to `perf/` and `bridge/`.
- **Zero Visual / Feature Cuts on Weak GPUs:** Fluid shader, ambient particles, translucent COUI glass blur, elastic Liquid Glass controls, 4-mode audio visualizer, 60fps word sweep, and Zen wallpaper drift remain visibly active on every tier (`High` and `Smooth`).
- **Zero Blur Box Behind Zen Lyrics:** Zen lyrics render strictly via 100% opaque ink fill + adaptive contrast outer stroke (`2.4–3.4dp`) + grounding shadow/neon glow — ZERO background box or backdrop blur behind lyrics.
- **Zero Console / Page / HTTP 404 Errors & Bounded Resources:** Close all temporary Skia `Surface`/`Image`/`Paint`/`ImageFilter` objects in `finally`, call `WEBGL_lose_context` after probing, swallow Cache Storage private-browsing/quota rejections cleanly, and gate repository lyrics JSON fetches strictly on the 27 existing `SOURCE_TRACK_IDS`.
- **Gradle Verification Environment (Windows PowerShell):**
  - `$env:JAVA_HOME = 'C:\Users\Admin\AppData\Local\Programs\OTE-Toolchain\jdk-17.0.20.1+1'`
  - `$env:CHROME_BIN = 'C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe'`
  - Run `.\gradlew :composeApp:wasmJsBrowserTest :composeApp:compileKotlinWasmJs --console=plain` inside `minkoi-cmp/` (NEVER pass `--rerun-tasks`; if busy daemon error appears, run `.\gradlew --stop` first).

## Review Focus
1. **Unverified legacy `localStorage` reset resurrection:** User had custom lyrics in legacy 5.5 `minkoi_lyrics_custom_v2`, imported or reset to default in Wasm (`""` stored in `minkoi_lyrics_custom_<id>`), and reloads — must stay reset to repository default rather than silently resurrecting legacy 5.5 custom lyrics (pinned in Task 7 `StudioRootResilienceTest`).
2. **Rapid persona click & crossfade eviction race:** User clicks through 6+ personas within 500ms on a `<= 4GB` device while `Crossfade` holds the outgoing wallpaper — LRU eviction must never evict active or outgoing crossfade bitmaps, and cancelling hover prefetch must never cancel an active banner fetch (pinned in Task 3 & Task 7 tests).
3. **Cache Storage hostile responses & private browsing:** Server returns SPA `200 text/html` fallback for a missing resource, `206 Partial Content`, or Firefox Private Browsing rejects `caches.open()` with `SecurityError` — cache helper must reject HTML/206 without calling `res.clone()` on a consumed body and produce 0 unhandled rejections (pinned in Task 3 `WebMediaBridgeSmokeTest`).
4. **Mixed-script edge punctuation & symbols in `ScriptText`:** Strings starting/ending with fullwidth CJK punctuation (`"何が悪いの？"`, `"「...」"`, `"五等分の花嫁～ありがとうの花～"`), Alya's Cyrillic quote (`"Было бы неплохо..."`), and Track 32's `"♪~"` must route to `jpFont` with 0 tofu boxes (pinned in Task 1 `ScriptTextAndFontTest` + Python per-script `cmap` gate).
5. **High-Hz & Weak-GPU hysteresis stability:** A weak GPU smoothed to `< 15ms` under `Smooth` must NEVER ping-pong back to `High` under `Auto`, and a 120Hz device averaging `16ms` must latch `detectedHighHz = true` monotonically without demote/promote thrashing (pinned in Task 2 `PerfTierEngineTest`).

---

### Task 1: Pure Leaf `ScriptText`, Subsetted Soft Font Stack (`Be Vietnam Pro` + `Zen Maru Gothic` + `JetBrains Mono NL`) & Snapshot `@font-face`

**Files:**
- Create: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/text/ScriptText.kt`
- Create: `minkoi-cmp/composeApp/src/commonTest/kotlin/dev/minkoi/app/text/ScriptTextAndFontTest.kt`
- Modify: `minkoi-cmp/composeApp/src/wasmJsMain/resources/fonts/` (remove 13 legacy `SpaceGrotesk-*`, `PlusJakartaSans-*`, `FiraCode-*`, `MPLUS1p-*` TTFs; add `BeVietnamPro-{400,500,600,700,800}.ttf`, `JetBrainsMonoNL-{500,600,700}.ttf`, and `pyftsubset`-trimmed `ZenMaruGothic-{500,700}.ttf` `<= 1.5 MB` combined; keep `fa-solid-900.ttf`, `fa-regular-400.ttf`, `fa-brands-400.ttf`)
- Modify: `minkoi-cmp/composeApp/src/wasmJsMain/resources/index.html`
- Modify: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/ui/shared/MinkoiIcons.kt`
- Modify: `minkoi-cmp/composeApp/src/wasmJsMain/kotlin/dev/minkoi/app/bridge/WebMediaBridge.kt` (update font file paths in `loadFonts()` temporarily so Task 1 compiles & runs cleanly before Task 3's 2-stage loader)

**Interfaces:**
- Consumes: Compose `AnnotatedString`, `FontFamily`, `top.yukonga.miuix.kmp.basic.Text` (zero `coui`/`liquid`/`miuix` theme or physics imports in `dev.minkoi.app.text`).
- Produces:
  - `dev.minkoi.app.text.ScriptRun(val text: String, val isSecondaryScript: Boolean)`
  - `dev.minkoi.app.text.segmentScriptRuns(text: String): List<ScriptRun>`
  - `dev.minkoi.app.text.buildMinkoiScriptText(text: String, latinFont: FontFamily, jpFont: FontFamily): AnnotatedString`
  - `@Composable dev.minkoi.app.text.ScriptText(text: String, latinFont: FontFamily, jpFont: FontFamily, color: Color, fontSize: TextUnit, ...)`
  - `MinkoiIcons.FaceSmile` (`"\uF118"`), `MinkoiIcons.Spotify` (`"\uF1BC"`) + matching `FallbackVectorGlyph` paths.

- [ ] **Step 1: Write failing `ScriptTextAndFontTest`** in `minkoi-cmp/composeApp/src/commonTest/kotlin/dev/minkoi/app/text/ScriptTextAndFontTest.kt` asserting:
  - Mixed JP + EN `"可愛くてごめん (Kawaikute Gomen)"` splits into `[("可愛くてごめん", true), (" (Kawaikute Gomen)", false)]` (no mid-word jump).
  - Leading/trailing fullwidth CJK punctuation `"何が悪いの？"`, `"「テスト」"`, `"五等分の花嫁～ありがとうの花～"` stays 100% `isSecondaryScript = true`.
  - Alya's Cyrillic quote `"Было бы неплохо... (Nếu như vậy thì tốt biết mấy...)"` routes Cyrillic to `isSecondaryScript = true` and Vietnamese parenthetical to `false`.
  - Track 32 `"♪~"` routes `♪` to `isSecondaryScript = true`.
  - Intra-JP spaces (`"届きませんね そのリプライ"`) coalesce into ONE `isSecondaryScript = true` run (no line-height jitter).
  - Pure Vietnamese `"Tuturu tôi chỉ muốn bình yên"` stays 100% `isSecondaryScript = false`.
- [ ] **Step 2: Run test to verify failure** via `.\gradlew :composeApp:wasmJsBrowserTest --console=plain` (Expected: FAIL — `dev.minkoi.app.text` unresolved).
- [ ] **Step 3: Implement `ScriptText.kt`** in `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/text/ScriptText.kt` with `isSecondaryScriptChar(ch)` covering Hiragana/Katakana/CJK (`U+3040..30FF`, `U+4E00..9FFF`, `U+3400..4DBF`, `U+3005..3007`), fullwidth & CJK punctuation (`U+3000..303F`, `U+FF00..FFEF`), Cyrillic (`U+0400..04FF`), and symbols (`♪` `U+266A`, `♫` `U+266B`, `☆` `U+2606`, `♥` `U+2665`, `✦` `U+2726`), plus intra-secondary ASCII space/punctuation coalescing and zero `coui`/`liquid`/`miuix` imports.
- [ ] **Step 4: Install `fontTools`, fetch official OFL TTFs, subset `ZenMaruGothic-{500,700}.ttf`, and run per-script `cmap` audit:**
  - Install `fonttools` via `python -m pip install --quiet fonttools`.
  - Fetch verified official static TTFs from Google Fonts / official GitHub releases:
    - `BeVietnamPro-{400,500,600,700,800}.ttf`
    - `JetBrainsMonoNL-{500,600,700}.ttf` (or `JetBrainsMono-{500,600,700}.ttf` if NL mirrors identical metrics)
    - `ZenMaruGothic-{500,700}.ttf` -> subset with `pyftsubset` preserving all Hiragana/Katakana (`U+3040..30FF`), JIS Level 1 common Kanji, ALL characters extracted from `MinkoiCatalog.kt`, all 28 existing `js/lyrics/data/track-*.json`, and all Kotlin UI string literals, CJK punctuation (`U+3000..303F`, `U+FF00..FFEF`), Cyrillic (`U+0400..04FF`), and symbols (`♪♫→←·•—–…×✓♥☆✦`). Verify combined `ZenMaruGothic-{500,700}.ttf` size `<= 1.5 MB`.
  - Remove the 13 replaced TTFs (`SpaceGrotesk-*`, `PlusJakartaSans-*`, `FiraCode-*`, `MPLUS1p-*`).
  - Run an automated Python `cmap` check simulating `segmentScriptRuns` across all 134 Vietnamese accented letters (in BOTH `BeVietnamPro` and `JetBrainsMono`), `MinkoiCatalog.kt`, all 28 `track-*.json`, and Kotlin UI strings — assert **0 missing codepoints**!
- [ ] **Step 5: Update `index.html`, `MinkoiIcons.kt`, and `WebMediaBridge.kt` font paths:**
  - Add `@font-face` declarations for `"Be Vietnam Pro"` (`400..800`), `"JetBrains Mono"` (`500..700`), and `"Zen Maru Gothic"` (`500, 700`) + `<meta name="theme-color" content="#0a0c12" />` + `<title>MINKOI — Personal Waifu Music Archive</title>` in `minkoi-cmp/composeApp/src/wasmJsMain/resources/index.html`.
  - Add `FaceSmile` (`"\uF118"`) and `Spotify` (`"\uF1BC"`) + vector fallbacks in `MinkoiIcons.kt`.
  - Point `WebMediaBridge.kt`'s `loadFonts()` to the new 13 font filenames (`BeVietnamPro-*`, `JetBrainsMonoNL-*`, `ZenMaruGothic-*`, `fa-*`).
- [ ] **Step 6: Verify tests & compile pass, then commit:**
  - Run `.\gradlew :composeApp:wasmJsBrowserTest :composeApp:compileKotlinWasmJs --console=plain` (Expected: ALL tests PASS, 0 errors).
  - Commit on `feature/wasm-rewrite`: `feat(wasm): add leaf ScriptText and soft subsetted EN/VI/JP/Cyrillic font stack`.

---

### Task 2: Pure Domain Parity (`MinkoiCatalog`, `LyricsEngine`), `PerfTierEngine` & `ZenLyricTheme`

**Files:**
- Modify: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/data/MinkoiCatalog.kt`
- Modify: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/data/LyricsEngine.kt`
- Create: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/perf/PerfTierEngine.kt`
- Create: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/ui/zen/ZenLyricTheme.kt`
- Modify: `minkoi-cmp/composeApp/src/commonTest/kotlin/dev/minkoi/app/data/MinkoiDomainTest.kt`
- Create: `minkoi-cmp/composeApp/src/commonTest/kotlin/dev/minkoi/app/perf/PerfTierEngineTest.kt`
- Create: `minkoi-cmp/composeApp/src/commonTest/kotlin/dev/minkoi/app/ui/zen/ZenLyricThemeTest.kt`
- Create: `minkoi-cmp/composeApp/src/commonTest/kotlin/dev/minkoi/app/data/ParityBehaviorTest.kt`

**Interfaces:**
- Consumes: `MinkoiCatalog`, `LyricsEngine`, `LyricsDocument`, `LyricLine`, `LyricsDiagnosticsResult`.
- Produces:
  - `MinkoiCatalog.lyricsSourceTrackIds: Set<Int>` (exact 27 IDs: `1..6, 12, 13, 16..34`)
  - `MinkoiCatalog.spotifyUrlFor(track: MinkoiTrack): String?`
  - `MinkoiCatalog.navigationListForFilter(activeFilter: String, currentTrack: MinkoiTrack, favoriteIds: Set<Int>): List<MinkoiTrack>` (falls back to `displayPlaylist` if `activeFilter` is a persona filter that does not contain `currentTrack`)
  - `MinkoiCatalog.chibiOpticalMetrics(personaKey: String): ChibiOpticalMetrics(val heightDp: Float, val bottomOffsetDp: Float)` (`sakuramiku` `182f/-8f`, `nakanomiku` `167f/-6f`, `hinako`/`kaoruko` `150f/0f`, others `148f/2f`)
  - `LyricsInterludeGap(val afterLineIndex: Int, val startMs: Long, val endMs: Long, val durationMs: Long)`
  - `LyricsDiagnosticsResult.longGaps: List<LyricsInterludeGap>` (gaps `>= 14_000L`, skipping adjacent native `isInterlude == true`)
  - `ActiveLyricsInterlude(val afterLineIndex: Int, val startMs: Long, val endMs: Long, val progress: Float)`
  - `LyricsPresentationRow` (`LineRow(lineIndex, line)` | `InterludeRow(gap)`) + `LyricsEngine.buildPresentationRows(doc, longGaps)` + `LyricsEngine.lineIndexToPresentationRow(rows, activeLineIndex): Int`
  - `LyricsEngine.findActiveInterlude(doc, currentTimeMs): ActiveLyricsInterlude?` (gaps `>= 6_000L`)
  - `LyricsEngine.findOverlappingLineIndices(doc, currentTimeMs, activeLineIndex): Set<Int>`
  - `LyricsEngine.exportExtensionFor(doc: LyricsDocument): String` (`"elrc"` for word/syllable sync, `"lrc"` otherwise)
  - `LyricsEngine.parseLegacyV2Offset(rawJson: String?, track: MinkoiTrack): Float?` & `LyricsEngine.parseLegacyV2Custom(rawJson: String?, track: MinkoiTrack): String?` (checks `"v2::${id}::${version}::${filePath}"` first, then `"${id}"`, extracting `rawText` from object or string!)
  - `PerfMode` (`Auto`, `High`, `Smooth`), `PerfTier` (`High`, `Smooth`), `HardwareCapabilityProfile`, `PerfTierConfig`, `PerfTierEngine` (`recordFrameWindow(avgMs, p95Ms, p10Ms)`, `setUserMode(mode)`, `effectiveTier`, `config`, `userModeLabel()` strictly `"Tự động"` / `"Cao"` / `"Mượt"`).
  - `WallpaperInkSample`, `ZenLyricColorPreset` (8 presets: `Auto`, `Waifu`, `NeonCyan`, `NeonSakura`, `NeonGold`, `NeonMint`, `Ivory`, `Custom`), `ZenLyricLayerHarmony` (`Unified`, `Layered`), `ZenLyricResolvedColors`, `scoreWallpaperInkSample(argbPixels: IntArray): WallpaperInkSample`, `resolveZenLyricColors(preset, customHex, harmony, personaAccent, sample): ZenLyricResolvedColors`.

- [ ] **Step 1: Write failing tests** (`PerfTierEngineTest`, `ZenLyricThemeTest`, `ParityBehaviorTest`, and update `MinkoiDomainTest` for `[-15f, +15f]` offset clamp):
  - `PerfTierEngineTest`: 60Hz `19.2/30` promotion & `26/42` demotion, monotonic `detectedHighHz` latch (`p10 < 10ms` -> `10.5/16` promote vs `14/24` demote), legacy GPU `Auto` ceiling pinned at `Smooth` (no ping-pong), manual `High` override works on legacy GPU, 2-demotion session lock on modern GPU, bounded `idleProbesRemaining == 2`, zero hardware strings in `userModeLabel()`.
  - `ZenLyricThemeTest`: WCAG 10th-percentile bright sky pixels -> `preferDarkInk == true`, dark night pixels -> `preferDarkInk == false`, half-dark/half-bright cloud scene scores worst-case 10th percentile cleanly, `stdDev` scales stroke width within `2.4f..3.4f`, ALL 8 presets + custom return `alpha == 1f` for both `jpSung` and `jpUnsung` (zero translucent stroke bleed!), `Unified` vs `Layered` harmony colors distinct and legible.
  - `ParityBehaviorTest`: `lyricsSourceTrackIds.size == 27` (excludes `7, 8, 9, 10, 11, 14, 15`), `navigationListForFilter` falls back to `displayPlaylist` when `currentTrack` not in persona filter, `longGaps` leaves `doc.lines` untouched and skips adjacent native `isInterlude == true`, `lineIndexToPresentationRow` maps accurately after inserted interludes, `[-15f, +15f]` offset clamp, `.elrc` vs `.lrc` extension, exact `v2::id::version::filePath` legacy JSON extraction for both `offsets_v2` and `custom_v2` object `{ rawText }`.
- [ ] **Step 2: Run tests to verify failure** via `.\gradlew :composeApp:wasmJsBrowserTest --console=plain`.
- [ ] **Step 3: Implement `MinkoiCatalog.kt` & `LyricsEngine.kt` parity upgrades** (including verifying `spotifyTrackId`s against `js/music.js` without modifying `js/music.js`).
- [ ] **Step 4: Implement `PerfTierEngine.kt` and `ZenLyricTheme.kt`** per Spec §5 and §6 Layer B.4.
- [ ] **Step 5: Run full test suite & compile check, then commit:**
  - Run `.\gradlew :composeApp:wasmJsBrowserTest :composeApp:compileKotlinWasmJs --console=plain` (Expected: ALL tests PASS).
  - Commit on `feature/wasm-rewrite`: `feat(wasm): add PerfTierEngine, ZenLyricTheme, and 5.5 catalog/lyrics parity domain`.

---

### Task 3: Packed 116-Float FFT Bridge, Hardened Cache Storage, In-Skia Image Downscale & Browser Parity (`PlatformMediaBridge` + `WebMediaBridge`)

**Files:**
- Modify: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/bridge/PlatformMediaBridge.kt`
- Modify: `minkoi-cmp/composeApp/src/wasmJsMain/kotlin/dev/minkoi/app/bridge/WebMediaBridge.kt`
- Modify: `minkoi-cmp/composeApp/src/commonTest/kotlin/dev/minkoi/app/bridge/CrossfadeAndReactivityTest.kt`
- Modify: `minkoi-cmp/composeApp/src/wasmJsTest/kotlin/dev/minkoi/app/bridge/WebMediaBridgeSmokeTest.kt`

**Interfaces:**
- Consumes: `HardwareCapabilityProfile` (Task 2), new font files & `@font-face` (Task 1).
- Produces:
  - `AudioRuntimeStatus` (`IDLE`, `BUFFERING`, `PLAYING`, `SUSPENDED`) on `AudioReactivityStore.audioStatus`
  - `AudioReactivityStore.delayed(bandIdx: Int, delaySec: Float): Float` (16-slot timestamped ring buffer in seconds `<= 0.045s`, cleared in `resetToIdle()`)
  - `AudioReactivityEngine.samplePackedFrame(packed116: FloatArray, dtSec: Float, reactivity: Float, store: AudioReactivityStore)` (116 floats: `[0..47]` 48 raw band sums, `[48..50]` `rawBass/rawMid/rawTreble`, `[51..114]` 64 raw un-gained wave bins, `[115]` raw RMS)
  - `MinkoiFontPack.isJpLoaded: Boolean`
  - Extended `MinkoiMediaBridge` methods (all with safe defaults in `NoOpMediaBridge`):
    - `loadCoreFonts(): MinkoiFontPack` & `loadJpFonts(base: MinkoiFontPack): MinkoiFontPack`
    - `loadImageBitmap(url: String, maxPhysicalPx: Int = 2048): ImageBitmap?` (in-Skia downscale + `SupervisorJob`-owned `inflightImages` keyed by `(url, sizeBucketPx)`)
    - `sampleAudioReactivityInto(store: AudioReactivityStore, nowMs: Double, reactivity: Float = 1.0f)`
    - `probeHardwareProfile(): HardwareCapabilityProfile` (calls `WEBGL_lose_context` immediately; handles `null` extension)
    - `isReducedMotionPreferred(): Boolean`, `observeReducedMotion(onChange: (Boolean) -> Unit): () -> Unit`
    - `isHapticSupported(): Boolean`, `isFinePointerDesktop(): Boolean`, `isSystemLightMode(): Boolean`
    - `setDocumentTitle(title: String)`, `setThemeColor(hexColor: String)`, `getShareUrl(fallbackUrl: String): String`
    - `prefetchNextAudio(url: String)`, `restartForRepeatOne()`, `cancelPendingRepeatSeek()`
    - `setAudioErrorCallback(onError: (code: Int, message: String) -> Unit, onCleared: () -> Unit): () -> Unit`
    - `captureSnapshotPng(..., onResult: (success: Boolean, message: String) -> Unit)`
    - `fetchLyricsJson(url: String): String?` (network-first with hardened Cache Storage fallback)

- [ ] **Step 1: Write failing tests** in `CrossfadeAndReactivityTest.kt` and `WebMediaBridgeSmokeTest.kt`:
  - `CrossfadeAndReactivityTest`: (a) `samplePackedFrame` with `reactivity = 1.45f` vs `0.45f` scales pre-compression levels monotonically without NaN, (b) `AudioReactivityStore.delayed(bandIdx, 0.030f)` returns time-matched delayed band consistently across 60Hz (`16.67ms`) and 240Hz (`4.17ms`) step rates and clears on `resetToIdle()`, (c) `rawBass/rawMid/rawTreble` slots `[48..50]` drive macro `bass/mid/treble` accurately.
  - `WebMediaBridgeSmokeTest`: (a) `probeHardwareProfile()` returns valid profile without leaking WebGL contexts or throwing, (b) Cache Storage helper ignores `text/html` fallback responses & never throws `Response body is already used` or unhandled rejections, (c) `loadGeneration`-guarded `<audio>` error gate ignores stale empty-`src` errors during track switches, (d) `restartForRepeatOne()` + `cancelPendingRepeatSeek()` cleans up cleanly.
- [ ] **Step 2: Run tests to verify failure** via `.\gradlew :composeApp:wasmJsBrowserTest --console=plain`.
- [ ] **Step 3: Upgrade `PlatformMediaBridge.kt`** with `AudioRuntimeStatus`, `AudioReactivityStore` timestamped 16-slot history + `delayed()`, `AudioReactivityEngine.samplePackedFrame` (116 floats + pre-compression `reactivity`), `MinkoiFontPack.isJpLoaded`, and default `MinkoiMediaBridge` methods.
- [ ] **Step 4: Upgrade `WebMediaBridge.kt`** implementing:
  - Packed 116-float JS FFT + macro + 64-pt wave extraction (zero 2,048-call `timeBuf` loop!),
  - Hardened `minkoi-assets-v2` Cache Storage (boot purge of obsolete `minkoi-assets-*`, read body -> validate `status === 200 && type !== 'opaque'`, non-HTML, font/image magic bytes or valid JSON -> `new Response(bytesOrText, ...)` -> `cache.put(...)` with `.catch(() => {})` everywhere, 24-banner prune),
  - In-Skia viewport-capped downscaling (`Image.makeFromEncoded` -> capped `Surface.makeRasterN32Premul` -> `makeImageSnapshot` -> `close()` in `finally`) + `SupervisorJob`-owned `inflightImages`,
  - 2-stage font loader (`loadCoreFonts`, `loadJpFonts` without freezing failed Stage 2),
  - `loadGeneration`-guarded `<audio>` `'error'` listener + 1× raw-URL auto-retry (only when `raw != encoded`, using Kotlin-tracked intended `autoPlay`) + `'waiting'`/`'playing'`/`'canplay'` -> `audioStatus`,
  - Cancellable `restartForRepeatOne()` / `cancelPendingRepeatSeek()` (checking `!audio.seeking` immediately), MediaSession `seekbackward`/`seekforward` (±10s), `document.title`, `<meta name="theme-color">`, `prefers-color-scheme`, reactive `prefers-reduced-motion`, `isHapticSupported`, `isFinePointerDesktop`, `getShareUrl` (fallback on `file://`/`127.0.0.1`/`localhost`/`[::1]`), `<link id="minkoi-next-prefetch" rel="prefetch" as="fetch">`, async Snapshot PNG with multi-weight `document.fonts.load` + `"Zen Maru Gothic"` fallback stack + `onResult` callback, and safe `WEBGL_lose_context` probe.
- [ ] **Step 5: Run tests & compile check, then commit:**
  - Run `.\gradlew :composeApp:wasmJsBrowserTest :composeApp:compileKotlinWasmJs --console=plain` (Expected: ALL tests PASS).
  - Commit on `feature/wasm-rewrite`: `feat(wasm): add packed 116-float FFT, hardened Cache Storage, Skia image downscale & browser parity`.

---

### Task 4: Luminous Translucent COUI 17 Glass, Pre-Baked `Smooth` Skia Blur Cache & Zero-FBO Resting Liquid Controls (`coui/` + `liquid/`)

**Files:**
- Create: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/coui/CouiBlurredBackdropExpect.kt`
- Create: `minkoi-cmp/composeApp/src/wasmJsMain/kotlin/dev/minkoi/app/coui/CouiBlurredBackdropActual.kt`
- Modify: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/coui/CouiMaterialBlur.kt`
- Modify: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/coui/CouiTheme.kt`
- Modify: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/liquid/LiquidSlider.kt`
- Modify: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/liquid/LiquidCategoryNav.kt`
- Modify: `minkoi-cmp/composeApp/src/commonTest/kotlin/dev/minkoi/app/liquid/LiquidGeometryTest.kt`
- Create: `minkoi-cmp/composeApp/src/commonTest/kotlin/dev/minkoi/app/coui/CouiSmoothBackdropTest.kt`

**Interfaces:**
- Consumes: `dev.minkoi.app.text.ScriptText` (Task 1), `WallpaperInkSample` & `scoreWallpaperInkSample` (Task 2).
- Produces:
  - `CouiPreBakedBackdrop(val blurredBitmap: ImageBitmap?, val viewportWidthPx: Int, val viewportHeightPx: Int, val usePreBakedSmooth: Boolean)`
  - `LocalCouiPreBakedBackdrop: ProvidableCompositionLocal<CouiPreBakedBackdrop?>`
  - `expect fun createPreBlurredWallpaper(source: ImageBitmap, viewportW: Int, viewportH: Int, isDark: Boolean, blurRadiusPx: Float): ImageBitmap?` (uses `Surface.makeRasterN32Premul` `0.35× <= 720px`, `ContentScale.Crop`, mode-specific veil + `FilterTileMode.CLAMP` blur + `COUIMaterialBlend` parity, closes all Skia objects in `finally`)
  - `expect fun sampleWallpaperZenInk(source: ImageBitmap, viewportW: Int, viewportH: Int, isMobile: Boolean): WallpaperInkSample?` (`40×14` offscreen Skia crop -> 560-pixel `readPixels` -> `scoreWallpaperInkSample`, closes surface in `finally`)
  - `CouiMaterialBlurDefaults.zenHint(isDark: Boolean): CouiMaterialBlurStyle` + calibrated translucent `Card`/`Header`/`Dialog` tokens + `isScrolled: Boolean = false` elevation option
  - `Modifier.couiMaterialBlur(..., preBaked: CouiPreBakedBackdrop? = null)` implemented cleanly with a `ModifierNodeElement` (`GlobalPositionAwareModifierNode` + `DrawModifierNode`) clipping to the exact `CouiSquircleShape`/`Capsule` outline path on `Smooth` tier (TRUE 0 blur FBOs/frame!) + keyed sheen/crest `Brush` cache!
  - `LiquidSlider` & `LiquidVerticalSlider`: zero-FBO resting thumb preserving live `layerBlock` AND resting `.graphicsLayer` full bounce, gated `trackBackdrop`, vertical axis fix, keyboard focus (`onFocusChanged`, `ArrowLeft`/`ArrowRight`/`Home`/`End`), `onHoverOrScrubChanged: ((Boolean) -> Unit)? = null`.
  - `LiquidCategoryNavBar`: `preferLightRestingGlass: Boolean = false` (100% pure `liquid/`, ZERO COUI imports — unconditionally mounted gliding pill + Kiểu 1 gestures with `drawWithCache` resting glass, gated `CompositingStrategy.Offscreen` on `scrollState.maxValue > 0`, `metrics.revision`-aware selection re-centering).

- [ ] **Step 1: Write failing tests** (`CouiSmoothBackdropTest.kt` + expand `LiquidGeometryTest.kt`):
  - `CouiSmoothBackdropTest`: pure root-crop math maps any root `Rect(left, top, right, bottom)` cleanly into downscaled `0.35×` blurred wallpaper `IntOffset`/`IntSize` clamped within bitmap bounds (handling negative scroll/overscroll/0-size gracefully without throwing), and `CouiMaterialBlurDefaults.card(true).surfaceTint.alpha <= 0.42f` / `zenHint(false)` contrast verified.
  - `LiquidGeometryTest`: keyboard seek delta calculation (`ArrowLeft`/`ArrowRight` ±5s, `Home` -> 0, `End` -> duration) clamped to `valueRange` cleanly; `preferLightRestingGlass` live-backdrop predicate activates on hover/press/drag and returns `false` at rest.
- [ ] **Step 2: Run tests to verify failure** via `.\gradlew :composeApp:wasmJsBrowserTest --console=plain`.
- [ ] **Step 3: Implement `CouiBlurredBackdropExpect.kt`, `CouiBlurredBackdropActual.kt`, `CouiMaterialBlur.kt`, and `CouiTheme.kt`** per Spec §3 and §6 Layer B.1.
- [ ] **Step 4: Upgrade `LiquidSlider.kt` and `LiquidCategoryNav.kt`** per Spec §6 Layer A.1 & Layer B.3 (verifying ZERO `dev.minkoi.app.coui` physics imports in `dev.minkoi.app.liquid.*`!).
- [ ] **Step 5: Run tests & compile check, then commit:**
  - Run `.\gradlew :composeApp:wasmJsBrowserTest :composeApp:compileKotlinWasmJs --console=plain` (Expected: ALL tests PASS).
  - Commit on `feature/wasm-rewrite`: `feat(wasm): add luminous COUI blur, Smooth Skia wallpaper blur cache & zero-FBO resting Liquid controls`.

---

### Task 5: Effects Optimization & Shared Widgets Parity (`effects/` + `ui/shared/`)

**Files:**
- Modify: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/effects/FluidBackgroundExpect.kt`
- Modify: `minkoi-cmp/composeApp/src/wasmJsMain/kotlin/dev/minkoi/app/effects/FluidBackgroundActual.kt`
- Modify: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/effects/AdaptiveParticlesLayer.kt`
- Modify: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/effects/VinylPlatter.kt`
- Modify: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/effects/AvatarVisualizerStage.kt`
- Modify: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/ui/shared/MinkoiUiContract.kt`
- Modify: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/ui/shared/MinkoiSharedWidgets.kt`
- Modify: `minkoi-cmp/composeApp/src/commonTest/kotlin/dev/minkoi/app/effects/VisualizerPhysicsTest.kt`

**Interfaces:**
- Consumes: `dev.minkoi.app.text.ScriptText` (Task 1), `PerfMode`/`PerfTier`/`PerfTierConfig` & `ZenLyricColorPreset`/`ZenLyricLayerHarmony` & `MinkoiCatalog.chibiOpticalMetrics` (Task 2), `AudioReactivityStore.delayed`/`audioStatus` (Task 3), `CouiPreBakedBackdrop` (Task 4).
- Produces:
  - `@Stable class PlaybackClockState` (`currentTimeSec`, `durationSec`, `clockText`, `livePlaybackMs`, `isScrubbingOrHovering`) — isolated from `MinkoiUiState`!
  - Updated `MinkoiUiState` (removed `currentTimeSec`/`durationSec`/`clockText`; added `perfMode`, `effectivePerfTier`, `zenLyricColorPreset`, `zenLyricCustomHex`, `zenLyricHarmony`, `audioErrorMessage`, `isHapticSupported`, `isReducedMotion`) and updated `MinkoiUiActions` (added `onCyclePerfMode`, `onRetryAudio`, `onSkipBrokenTrack`, `onSelectZenColorPreset`, `onSelectZenCustomHex`, `onToggleZenLayerHarmony`, `onCompareLegacyLyrics`, `onInspectTrack14Transcript`, `onOpenSpotifyMetadata`, `onSliderFocusChange`, `onPersonaHoverWarmup`).
  - `FluidBackgroundShaderLayer(..., maxPixelBudget: Int, targetFps: Int, isReducedMotion: Boolean)` — keeps `RuntimeEffect` & offscreen cache alive across Zen/tier toggles (NO early return above `remember`/`DisposableEffect`!).
  - `AdaptiveParticlesLayer(..., maxCountOverride: Int?, isReducedMotion: Boolean)` — pre-baked `ImageBitmap` sprite atlas (`snow` & `sakura` primary/glow variants, `stardust`, `twilight`; crisp vector strokes for `ocean` bubbles).
  - `AvatarVisualizerStage(..., personaKey: String, haloRayCount: Int, isReducedMotion: Boolean)` — per-persona chibi optical scale, PC-only `PointerType.Mouse` hover lift, `"MK"` monogram fallback, `#soundstage-caption` `audioStatus` suffix, 24-step quantized brushes, timestamped `store.delayed()` wave propagation, NO double-reactivity multiplier!
  - `TrackMetaStage(..., isFilterDimmed: Boolean)` — soundstage breath top specular filament, `${track.artist} · ${track.versionLabel}`, disc icon, `.is-dim` when `isFilterDimmed`, `ScriptText`.
  - `AudioErrorAlertBanner(message: String, onRetry: () -> Unit, onSkip: () -> Unit)`
  - `BackgroundPlaybackNoticeBanner` — clean generic text `"Nếu nhạc bị ngắt khi khóa màn hình, hãy tắt giới hạn pin nền cho trình duyệt."` (**ZERO `iQOO`/brand names!**).

- [ ] **Step 1: Write failing tests** in `VisualizerPhysicsTest.kt`:
  - `VisualizerPhysicsState.step()` consumes `store.delayed(...)` and does NOT double-multiply post-compression `bands48` by `visualReactivity` (bounded response when `reactivity = 1.45f`).
  - `MinkoiCatalog.chibiOpticalMetrics` returns calibrated heights for `sakuramiku`, `nakanomiku`, `hinako`, `kaoruko`, and default personas.
- [ ] **Step 2: Run tests to verify failure** via `.\gradlew :composeApp:wasmJsBrowserTest --console=plain`.
- [ ] **Step 3: Upgrade `effects/`** (`FluidBackgroundActual.kt` removing early `if (isZenMode) return` above `remember`, `AdaptiveParticlesLayer.kt` cached sprite atlas, `VinylPlatter.kt` `drawWithCache` + PC-only hover lift, `AvatarVisualizerStage.kt` per-persona chibi scale + hover lift + `"MK"` monogram + caption suffix + 24-step brush cache + `store.delayed()` + non-doubled reactivity).
- [ ] **Step 4: Upgrade `MinkoiUiContract.kt` & `MinkoiSharedWidgets.kt`** (`PlaybackClockState`, `AudioErrorAlertBanner`, soundstage breath filament, `versionLabel` + disc icon + `.is-dim`, cached `NewPersonaPlaceholderCard` path, generic `BackgroundPlaybackNoticeBanner` with ZERO brand names, `ScriptText`).
- [ ] **Step 5: Temporarily keep existing callers compiling** (or update minimal signature defaults in `MinkoiDesktopLayout`/`MinkoiMobileLayout`/`StudioRoot` only if needed so Task 5 compiles & passes tests independently before Task 7!).
- [ ] **Step 6: Run tests & compile check, then commit:**
  - Run `.\gradlew :composeApp:wasmJsBrowserTest :composeApp:compileKotlinWasmJs --console=plain` (Expected: ALL tests PASS).
  - Commit on `feature/wasm-rewrite`: `feat(wasm): optimize effects sprites/brushes, isolate PlaybackClockState & restore stage parity`.

---

### Task 6: Borderless Zen Mode Colors, 60fps Multi-Line `clipPath` Word Sweep & Fallback/Drift (`ZenModeOverlay.kt`)

**Files:**
- Modify: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/ui/zen/ZenModeOverlay.kt`
- Modify: `minkoi-cmp/composeApp/src/commonTest/kotlin/dev/minkoi/app/ui/zen/ZenMorphMathTest.kt`

**Interfaces:**
- Consumes: `dev.minkoi.app.text.ScriptText` (Task 1), `ZenLyricTheme` & `ZenLyricColorPreset`/`ZenLyricLayerHarmony`/`WallpaperInkSample` (Task 2), `CouiMaterialBlurDefaults.zenHint` & `LocalCouiPreBakedBackdrop` (Task 4), `PlaybackClockState` & `PerfTier` (Task 5).
- Produces:
  - Updated `ZenModeOverlay` accepting `isDark`, `playbackClock: PlaybackClockState`, `effectiveTier: PerfTier`, `wallpaperInkSample: WallpaperInkSample`, `zenColorPreset`, `zenCustomHex`, `zenLayerHarmony`, `isZenPaletteOpen: Boolean`, `onToggleZenPalette: () -> Unit`, `onCloseZenPalette: () -> Unit`, `onSelectZenColorPreset`, `onSelectZenCustomHex`, `onToggleZenLayerHarmony`.
  - Reusable pure `computeMultiLineSweepRects(layoutResult, text, tokens, currentTimeMs)` helper (shared with Task 7 `LyricsMenuContent` — clamping char offsets `0 until text.length` so empty/whitespace tokens never crash `MultiParagraph.getBoundingBox`!).

- [ ] **Step 1: Write failing tests** in `ZenMorphMathTest.kt`:
  - `ZenFallbackCopy` resolves exact Vietnamese fallback titles/subtitles for `Instrumental`, `Plain`, `Unavailable`, and empty-layer docs (never returns blank!).
  - Word-sweep token progress math clamps out-of-range offsets cleanly and returns full `1f` for `Line`-sync tracks without fabricating fake sub-word sweeps.
- [ ] **Step 2: Run tests to verify failure** via `.\gradlew :composeApp:wasmJsBrowserTest --console=plain`.
- [ ] **Step 3: Upgrade `ZenModeOverlay.kt`:**
  - Top exit hint pill uses `couiMaterialBlur(style = CouiMaterialBlurDefaults.zenHint(isDark), shape = Capsule(), cornerRadius = CouiSquircleDefaults.FullRadius)` + adaptive text (`#F3F5FA` Dark / `#1F242C` Light) + `CouiTheme.colors.accentInk` sparkle icon!
  - `ZenInkText` & `ZenAmbientLyricsBand`: 100% opaque sung/unsung fills from `resolveZenLyricColors`, `2.4–3.4dp` `stdDev`-scaled rim with dark grounding shadow on unclipped stroke pass + optional neon glow on fill pass (**ZERO blur box!**), draw-phase `onTextLayout` + multi-line union `clipPath` 60fps sweep for word-synced tracks (full `sung` color on `Line`-sync), `ScriptText`, and borderless fallback ink text on `Instrumental`/`Plain`/`Unavailable`/empty-layer tracks!
  - Add compact circular swatch `LiquidButton` next to `CC` on Desktop 1-row & Mobile 2-row docks + compact COUI-blurred palette strip (`height <= 136dp`) inside the bottom `Column` right above the dock (7 presets + `Tùy chỉnh` 12-swatch & Hue slider + `Đồng bộ / Phân tầng dịu` toggle), closing ONLY the palette on outside tap when `isZenPaletteOpen == true`!
  - Set `alwaysLiveBackdrop = (effectiveTier == PerfTier.High)` on the 5 inner Zen Dock buttons.
- [ ] **Step 4: Run tests & compile check, then commit:**
  - Run `.\gradlew :composeApp:wasmJsBrowserTest :composeApp:compileKotlinWasmJs --console=plain` (Expected: ALL tests PASS).
  - Commit on `feature/wasm-rewrite`: `feat(wasm): add borderless adaptive/neon Zen lyric colors, 60fps clipPath sweep & COUI exit pill`.

---

### Task 7: Desktop & Mobile Shells, 3-Mode Lyrics V2, Interludes & Complete `StudioRoot` Wiring

**Files:**
- Modify: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/ui/desktop/DesktopHeader.kt`
- Modify: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/ui/desktop/DesktopPopovers.kt`
- Modify: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/ui/desktop/MinkoiDesktopLayout.kt`
- Modify: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/ui/mobile/MobileHeader.kt`
- Modify: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/ui/mobile/MobileSheets.kt`
- Modify: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/ui/mobile/MinkoiMobileLayout.kt`
- Modify: `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/ui/StudioRoot.kt`
- Modify: `minkoi-cmp/composeApp/src/commonTest/kotlin/dev/minkoi/app/ui/StudioRootResilienceTest.kt`

**Interfaces:**
- Consumes ALL modules from Tasks 1–6 (`ScriptText`, `MinkoiCatalog`, `LyricsEngine`, `PerfTierEngine`, `ZenLyricTheme`, `WebMediaBridge`, `CouiPreBakedBackdrop`, `PlaybackClockState`, `ZenModeOverlay`).
- Produces: Fully integrated, parity-complete Desktop & Mobile MINKOI 5.5 Hybrid Wasm Studio.

- [ ] **Step 1: Write failing tests** in `StudioRootResilienceTest.kt`:
  - Legacy custom lyrics reset guard: when `minkoi_lyrics_custom_<id>` is `""` (explicitly reset), loader does NOT resurrect legacy `minkoi_lyrics_custom_v2`; when `null` (absent), loader migrates `v2::id::version::filePath` `{ rawText }` cleanly!
  - `shouldHandleGlobalShortcut` with `isSliderFocused == true`: defers unshifted `ArrowLeft`/`ArrowRight`/`Home`/`End` ONLY, while still handling `Space`, `z`, `m`, `j`, `k`, `1..8`, `Shift+ArrowLeft/Right`, and `Escape`!
  - Playlist `Escape` precedence: clears non-empty `playlistSearchQuery` first (keeping Playlist open), then closes Playlist on second `Escape`; Zen `Escape` precedence: closes `isZenPaletteOpen` first before exiting Zen on second `Escape`.
  - Eviction protection helper excludes active + crossfade outgoing banner keys from LRU eviction even when cache cap is `4`.
- [ ] **Step 2: Run tests to verify failure** via `.\gradlew :composeApp:wasmJsBrowserTest --console=plain`.
- [ ] **Step 3: Upgrade `DesktopPopovers.kt`:**
  - `MoreMenuContent`: generic **`Hiệu năng`** row (`Tự động` / `Cao` / `Mượt` — ZERO hardware strings!) + Haptic `"Không hỗ trợ"` disabled state when `!state.isHapticSupported`.
  - `PlaylistMenuContent`: fine-pointer-only auto-focus (`isFinePointerDesktop`), `ScriptText`.
  - `LyricsMenuContent` & `LyricsEditorSubView`: 3-mode cycler (`Floating` scrollable spotlight + `Karaoke` + `Full`), 4-tier distance opacity + overlapping duet (`0.88f`) + `3dp` left bar + `+2dp` nudge, 60fps draw-phase `clipPath` word sweep reading `playbackClock.livePlaybackMs`, UI-only `Nhạc dạo · Xs` rows (`buildPresentationRows` + `lineIndexToPresentationRow` scroll mapping + leaf `Canvas` progress bar), 3.2s auto-resume scroll, `Alt+Click` instant Tap-to-Sync (`PointerEvent.keyboardModifiers.isAltPressed`), `"Spotify Metadata Ref"` (`MinkoiIcons.Spotify`), `"Đối chiếu dữ liệu cũ"` + Track 14 `"Xem transcript chưa xác minh bản audio"`, compact `"Màu chữ Zen"` picker row, `ScriptText`.
- [ ] **Step 4: Upgrade `DesktopHeader.kt`, `MinkoiDesktopLayout.kt`, `MobileHeader.kt`, `MobileSheets.kt`, `MinkoiMobileLayout.kt`:**
  - Leaf-isolated `DesktopClockPill`, `MobileClockSubRow` (non-shrinking `· HH:MM:SS` sibling `Text` + compact Zen icon fitting cleanly in `360–390dp`!), and `SeekTimeAndSliderSection` (fading `.time-display` to `0.18f` on scrub & desktop hover via `playbackClock.isScrubbingOrHovering`!).
  - Desktop in-flow `.is-scrolled` elevation (`scrollState.value > 12`), Play Hero alive pulse rim, global track counter (`globalIdx / 34`), inline `AudioErrorAlertBanner`, `FaIcon(FaceSmile)` bio pill, persona card `pointerEnter`/`pointerDown` banner warmup, `alwaysLiveBackdrop = (tier == High)` on Play Hero & `#zen-fab`, Mobile Visualizer `enableWindowDim = false`, Mobile social `↗` arrows, `preferLightRestingGlass = (tier == Smooth)` on `LiquidCategoryNavBar`.
- [ ] **Step 5: Upgrade `StudioRoot.kt`:**
  - Full 5.5 persistence + exact legacy migration (`minkoi_persona_index`, `minkoi_player_volume` mute-safe, `minkoi_player_track_idx` 0-based `MinkoiCatalog.tracks`, `minkoi_interaction_sounds` default OFF, `minkoi_haptic_feedback`, `minkoi_lyrics_offsets_v2`, `minkoi_lyrics_custom_v2` with `null` vs `""` guard, non-clobbering boot persona restore, `minkoi_perf_mode`, `minkoi_zen_lyric_color/custom_hex/harmony`).
  - Non-interrupting Persona↔Filter coupling + `MinkoiCatalog.navigationListForFilter`.
  - `PlaybackClockState` isolation + 1Hz clock on BOTH Desktop & Mobile + 60fps interpolated `livePlaybackMs` (active ONLY while playing & Lyrics/Zen mounted).
  - `PerfTierEngine` + bounded 1.6s raw `rAF` probe (`idleProbesRemaining = 2`) + `CouiBlurredBackdropCache` (`LocalCouiPreBakedBackdrop`, rebuilt ONLY on `(bannerUrl, viewportBucketW, viewportBucketH, isDark)`) + stable-slot `FluidBackgroundShaderLayer` + decoupled `AdaptiveParticlesLayer` sibling + Zen cinematic drift (`24s`/`32s`, halted on reduced-motion/hidden).
  - 2-stage font loader + visibility-resume Stage 2 retry + RAM-aware LRU (`4/6/8`, protecting active + crossfade outgoing keys) + 64-entry Lyrics LRU (invalidated on edit/restore, never caching transient errors) + `SOURCE_TRACK_IDS` zero-404 fetch gate + connection-gated `>85%` audio prefetch & 1.25s idle/hover banner warmup.
  - `isZenPaletteOpen` (reset in `setZenModeEnabled(false)`), `isSliderFocused`, Playlist `Escape` clear-first, `document.title`, `<meta name="theme-color">`, `prefers-color-scheme`, `prefers-reduced-motion`, `ArrowLeft`/`ArrowRight` ±5s toast, `[-15f, +15f]` offset clamp across ALL 4 sites, generic `"Đã đóng hướng dẫn phát nhạc nền"` toast (ZERO `iQOO`!), and `restartForRepeatOne()`/`cancelPendingRepeatSeek()` wiring.
- [ ] **Step 6: Run full test suite & compile check, then commit:**
  - Run `.\gradlew :composeApp:wasmJsBrowserTest :composeApp:compileKotlinWasmJs --console=plain` (Expected: ALL tests PASS, 0 errors).
  - Commit on `feature/wasm-rewrite`: `feat(wasm): wire full 5.5 parity, PerfTierEngine, Zen colors, 60fps lyrics & leaf clock across shells`.

---

### Task 8: Webpack Bundle, Automated UI Brand/GPU Grep, Edge D3D11 Dual-Tier Benchmark (`Mượt` & `Cao`) & Visual Audit

**Files:**
- Verify (read-only): `minkoi-cmp/composeApp/src/` (brand/hardware grep + legacy diff check)
- Build: `minkoi-cmp/composeApp/build/kotlin-webpack/wasmJs/developmentExecutable/`
- Scratch verification script: `<artifactDir>/scratch/verify_core_upgrade/verify_core_upgrade.mjs`

**Interfaces:**
- Consumes: Final compiled `composeApp.js` + `.wasm` + new font bundle + `index.html`.
- Produces: Verified benchmark numbers (`rAF` idle/playing/Zen vs `116/132/83ms` baseline), visual audit screenshots across Desktop & Mobile (Dark & Light, `Mượt` & `Cao`), 0 console/page/404 errors, 0 legacy root 5.5 modifications, ready for Whole-Branch Final Review.

- [ ] **Step 1: Automated Scope & Zero-Brand-Name Gates:**
  - Run `git diff --name-only main` -> assert **0 files outside `minkoi-cmp/` and `docs/superpowers/`**.
  - Run PowerShell regex grep across `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/{ui,coui,liquid,miuix,effects}/` for user-visible strings containing `iQOO|HD 3000|Intel|NVIDIA|AMD|Radeon|Adreno|Mali|Snapdragon|SwiftShader` (excluding storage key constants `KEY_IQOO_*`) -> assert **0 matches**.
  - Verify `dev.minkoi.app.liquid.*` imports ZERO `dev.minkoi.app.coui` (except `CouiTheme`) and ZERO `dev.minkoi.app.ui.shared` packages.
- [ ] **Step 2: Build Webpack Development Bundle & Run Full Karma Suite:**
  - Run `.\gradlew :composeApp:wasmJsBrowserTest :composeApp:compileKotlinWasmJs :composeApp:wasmJsBrowserDevelopmentWebpack --console=plain` -> assert `BUILD SUCCESSFUL` with 0 failures.
- [ ] **Step 3: Run Edge D3D11 Playwright Dual-Tier Benchmark & E2E Audit (`verify_core_upgrade.mjs`):**
  - Verify ALL new fonts load (`BeVietnamPro`, `JetBrainsMonoNL`, `ZenMaruGothic` + 3 FA TTFs), 0 Lanyard requests, 0 console errors, 0 page errors, **0 HTTP 404s even after switching directly to instrumental tracks `7, 8, 9, 10, 11, 14, 15`**!
  - Measure `rAF` idle / playing / Zen in auto-detected `Mượt` mode (comparing directly against the `116ms / 132ms / 83ms` HD 3000 baseline!), AND explicitly toggle `Hiệu năng` -> `Cao` in `⋮ More` to verify zero `High`-tier regressions or SKSL recompile crashes!
  - Verify interactive parity: equipping Waifu #2 switches category filter without cutting playing audio; clicking category tab doesn't cut playing audio; Playlist Search auto-focuses on PC and first `Escape` clears query before second `Escape` closes; `s` -> `r` back-to-back toasts update immediately; Zen Mode opens palette, picks `Neon Cyan` & `Phân tầng dịu`, first `Escape` closes ONLY palette!
  - Capture & visually inspect via `read_file` screenshots across Desktop `1440×900` (Dark/Light, `Mượt`/`Cao`, translucent COUI glass, soft EN/VI/JP/Cyrillic typography, Zen `Tự động` / `Neon Cyan` / `Neon Sakura` / `Phân tầng dịu` / instrumental fallback, Lyrics `Floating` + `Nhạc dạo`, `More` `Hiệu năng`) and Mobile `390×844 @ 2x` (Dark/Light, Header Clock + Zen button, unobstructed Visualizer sheet `enableWindowDim = false`, Zen 2-row dock + palette).
- [ ] **Step 4: Whole-Branch Final Code Review + Cleanup + Restart Preview Server on `http://127.0.0.1:4220/`.**
