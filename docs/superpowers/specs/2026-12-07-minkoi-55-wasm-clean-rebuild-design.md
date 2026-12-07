# MINKOI 5.5 Hybrid Wasm — Clean Rebuild Design Spec (Hướng 2)

**Date:** 2026-12-07
**Branch:** `feature/wasm-rewrite` (isolated inside `minkoi-cmp/`; `main` & live production `https://pro5-waifu-minkoi.vercel.app/` MUST NEVER be modified)
**Status:** Approved by User (2026-12-07) — Implementation Plan ready in `docs/superpowers/plans/2026-12-07-minkoi-55-wasm-clean-rebuild.md`

---

## 1. Intent & Why

MINKOI 5.5 (`main`) is a personal Waifu Music Archive & Profile Card with 8 Waifu personas, 34 tracks, synchronized trilingual lyrics, 4-mode audio visualizer, WebGL fluid background, 5-theme particle system, Zen Mode, and separated PC vs Mobile layouts.

The user wants to elevate MINKOI 5.5's visual materiality and tactile motion from CSS/JS approximations into a **100% compiled Kotlin/Compose Multiplatform Wasm** application combining three authentic Android UI systems — **without losing a single 5.5 feature, without sacrificing PC ergonomics/multitasking, and without feeling "plastic / stiff / AI-generated"**.

The previous `minkoi-cmp/` attempt accumulated architectural drift and band-aid patches (30fps root recomposition causing lag, 28 redundant full-screen GPU backdrop passes per frame, giant dimmed modals blocking PC multitasking, missing 5-band vertical EQ sliders & Crossfade, missing PC scrollbar, missing hover lyric seekbar tooltip, missing shortcuts/Discord Lanyard/Wake Lock). Rather than patching further, we will **wipe `minkoi-cmp/composeApp/src/` and rebuild cleanly from scratch** against the exact MINKOI 5.5 specification.

---

## 2. Goals, Non-Goals & Anti-Goals

### Goals
1. **100% MINKOI 5.5 Feature Parity (Zero Cuts):** Every control, visual layer, shortcut, persistence key, audio DSP filter, lyrics feature, and micro-interaction present in `main` is faithfully ported.
2. **Strict 3-Library Pure Separation (Zero Physics Cross-Mixing):**
   - **Pure `AndroidLiquidGlass`** (`io.github.kyant0:backdrop:2.0.1` + `io.github.kyant0:shapes:1.2.1`): `#audio-category-nav` (gliding optical lens pill + dual drag), all interactive buttons (`LiquidButton`), all sliders (`Seek`, `Volume`, 5 vertical `EQ` bands, `Visualizer Intensity/Reactivity`), and `#zen-mini-dock`. Zero COUI springs injected into Liquid Glass.
   - **Pure `COUI 17`** (`suqi8/coui` port): Global Header, `#main-card`, floating Desktop popovers & Mobile sheets (`CouiMaterialBlur` + G2 `CouiSquircleShape`), Whole-Sheet Rubber Elasticity (`couiOverScrollVertical` + `couiRubberSheetStretch` with high-Hz RK4 fix), and 8 Waifu Collection cards (`CouiButton` with pure `couiTouchMotion`).
   - **Pure `Miuix`** (`top.yukonga.miuix.kmp:miuix-ui:0.9.5-rc02`): `Scaffold`, anchored non-blocking Desktop popovers with anchor-origin spring morph open/close, Mobile swipe-dismiss `OverlayBottomSheet`, `Crossfade` Switch, and 3-phase Zen Mode enter/exit transition.
   - Legacy `Frosted / Liquid` switcher removed: this Hybrid material system is the single unified default.
3. **True Desktop (`>= 861dp`) vs Mobile (`< 861dp`) Architectural Separation:**
   - Desktop uses compact, anchored, non-blocking popovers (no fullscreen dimmed blockers), `PointerIcon.Hand` cursors everywhere interactive, real right-edge interactive vertical scrollbar, hover-to-preview seekbar lyric tooltip, and `pc/*.webp` banners.
   - Mobile uses ergonomic full-width Miuix Bottom Sheets with swipe handles, compact header, horizontal 3-capsule social row, 2-col (1-col `< 360dp`) Waifu grid, floating `#zen-fab`, 2-row Zen dock, and `phone/*.webp` banners.
4. **Native High-Refresh-Rate Support (60Hz / 90Hz / 120Hz / 144Hz / 240Hz+):**
   - Zero artificial 60fps cap; all animations, Web Audio FFT sampling, COUI RK4 springs, and particles run synchronized to the browser's native VSync (`withFrameNanos`) with strict `dt` normalization (`0.002f..0.05f`).
5. **Clean Zero-Lag Architectural Foundation:**
   - Zero root-level recompositions during audio playback (`AudioReactivityStore` isolated to draw scopes).
   - Quarter-scale (`0.28×`) SKSL Fluid background matching 5.5 `js/fluid-bg.js`, paused in Zen Mode.
   - Smart `Backdrop` budget (avoiding 22+ idle full-screen blur FBO passes inside `#main-card`).
   - `FilterQuality.High` (Skia mipmap + bicubic) on **every** `Image(...)` (zero jagged edges).

### Non-Goals (Explicitly Deferred to Later Phases)
- **Kawaii 8-Waifu Loading Screen + Anti-Bot Shield:** Deferred until the user approves this core PC + Mobile UI ("ruột").
- **Smart Auto GPU / CPU / Driver Tiering Engine:** Deferred per user's instruction (`"phần tối ưu mình cũng sẽ nói kĩ sau"`). Only clean baseline zero-lag architecture is included now.
- **Production Deployment / Touching `main`:** Legacy 5.5 files (`index.html`, `css/`, `js/`, `assets/`, `music/`) remain 100% untouched.

### Anti-Goals (Failure Conditions Even If Code Compiles)
- Mixing COUI rubber bounce onto AndroidLiquidGlass elements (creates artificial/plastic feel).
- Showing giant centered dimmed modals on PC for EQ, Playlist, Sleep, Visualizer, or More (destroys PC multitasking).
- Showing any blur box, translucent pill, or dark background rectangle behind Zen Mode floating lyrics (`ZenInkText` owns only glyphs + crisp outline stroke + drop shadow directly on the wallpaper).
- Putting Mobile drag handles (`—`) on Desktop popups or losing the right-edge PC vertical scrollbar.
- Truncating Waifu names (`"Shiina Mahi..."`) or losing Kiểu 2 free drag/wheel scrolling on `#audio-category-nav`.
- Allowing `AudioFrameStats` mutations to recompose the UI tree at 30–240Hz.

---

## 3. Approaches Considered

| Approach | Summary | Trade-offs | Decision |
| :--- | :--- | :--- | :--- |
| **Hướng 1: Native 5.5 DOM + 3 Web Hybrid Engines** | Keep HTML/CSS/JS 5.5 DOM; add SVG `feDisplacementMap` + TS/Wasm math. | Ultra-light (<500KB), native browser text/scroll, but cannot use real Kotlin `kyant0:backdrop` / `miuix-ui` / `coui` libraries directly. | Not chosen (user preferred authentic Kotlin optical refraction seen in Video 2). |
| **Hướng 2: Clean-From-Scratch 100% Kotlin/Compose Multiplatform Wasm** | Wipe patched `minkoi-cmp/` sources; architect cleanly from day 1 for 100% 5.5 parity, anchored PC popovers, PC scrollbar, hover lyric tooltip, 60–240Hz VSync, and zero-lag isolation. | ~20–27MB Wasm/Skiko bundle; requires explicit Compose implementations for PC scrollbar, hover tooltips, cursors, and anchored popovers; delivers 100% authentic `kyant0:backdrop` + `coui` + `miuix-ui` refraction & shaders. | **SELECTED by User** |

---

## 4. Complete MINKOI 5.5 Parity Specification

### 4.1 Platform-Separated Layout & Popups (`>= 861dp` Desktop vs `< 861dp` Mobile)

| Control | Desktop (`>= 861dp`) — Compact Non-Blocking Anchored Popover (Miuix spring morph from trigger, NO dimmed fullscreen scrim) | Mobile (`< 861dp`) — Native Miuix `OverlayBottomSheet` (swipe handle `—`) |
| :--- | :--- | :--- |
| **Header `More ⋮`** | Anchored below `⋮` (`240dp`): Sao chép liên kết, Chia sẻ hồ sơ, Chụp ảnh thẻ (PNG 1200×675), Âm thanh tương tác (Bật/Tắt), Rung khi chạm (Bật/Tắt). | Bottom Sheet with all 5 items. |
| **Header `1.0X` Speed** | Direct click cycles 7 presets (`0.5x → 0.75x → 1.0x → 1.25x → 1.5x → 1.75x → 2.0x`) + toast (matches 5.5 `js/music.js:1500`). | Same direct 1-tap cycle + toast. |
| **Sleep Timer (`🕒`)** | Anchored below `🕒` (`280dp`): `Tắt hẹn giờ`, `15 phút`, `30 phút`, `45 phút`, `60 phút`, **`Hết bài hiện tại`**. Gentle **5-second linear gain fade-out** before pausing. | Bottom Sheet with all 6 options. |
| **Studio 5-Band EQ (`🎚`)** | Anchored below `🎚` (`330dp`): **5 vertical interactive AndroidLiquidGlass sliders** (`60Hz`, `250Hz`, `1kHz`, `4kHz`, `12kHz`, `-12dB..+12dB` with live `+XdB` labels) + scrollable **Presets** list + **Chuyển bài êm dịu (Crossfade 1.0s)** Miuix Switch (`0.48s` fade-out + `0.52s` fade-in via Web Audio `GainNode`). | Bottom Sheet containing the same 5 vertical Liquid sliders + Presets + Crossfade Switch. |
| **Playlist (`☰`)** | Anchored below `☰` (`350dp`, max-height `520dp`): Header (`ALL TRACKS` / Waifu name + `×`), **Now Playing Mini-Header (`NOW` badge)**, real-time Search input + clear `×`, scrollable track rows with `FilterQuality.High` thumbnails & per-track Heart `♥`. | Bottom Sheet with Now Playing Mini-Header, Search, and Track rows. |
| **Visualizer (`Visualizer`)** | **Side Popover (`344dp`) anchored right beside Avatar Stage** (`left = avatarStage.right + 12dp`, fallback left/below) — NEVER covers the live Avatar Visualizer! 2×2 COUI style cards with SVG mini previews (`Aurora Crown`, `Spectral Halo`, `Manga Soundwave`, `Kinetic Orbit`) + 2 AndroidLiquidGlass sliders (`Độ nổi bật 55–140%`, `Bám nhạc 45–145%`). | Compact Bottom Sheet keeping Avatar artwork visible above sheet on short screens (`js/visualizer-menu.js:79`). |
| **Lyrics V2 (`❞`)** | Compact non-blocking floating popover (`440dp × min(540dp, 76vh)`) anchored neatly over the right Audio Suite column near `❞` — **NO darkened fullscreen scrim and NEVER covers the left Avatar + live Visualizer stage!** Click outside or press `Esc` closes smoothly via Miuix spring morph back toward `❞`. Contains 100% of 5.5 Lyrics V2: `LIVE LYRICS`, sync badge (`LINE SYNC` / `WORD` / `SYLLABLE` / `PLAIN`), `Toàn bài / Focus`, compact anchored **`Hiển thị lời`** 6-layer dropdown (`Nhật+Romaji+Việt`, `Nhật+Việt`, `Nhật+Romaji`, `Chỉ Nhật`, `Chỉ Romaji`, `Chỉ Việt`), 5 offset buttons (`-1s`, `-0.2s`, `0.0s`, `+0.2s`, `+1s`), floating `Theo lời` recenter button, **full 5.5 `Editor`** (view/copy/import **LRC / ELRC / TTML / 3-layer JSON**, file upload `.json/.ttml/.xml/.lrc/.elrc/.txt`, Diagnostics check, restore original), exact 5.5 **`Tap to Sync`** (computes & persists per-track `userOffsetSec`), and exact 5.5 **Track 14 (`ひとひら`) instrumental policy guard** (treated as instrumental in player/Zen Mode, reference viewable inside Editor). | Bottom Sheet with identical full Lyrics V2 engine. |

*(Only one popover/sheet is open at a time via a central `OverlayCoordinator` matching `js/ui/components.js:157`; clicking outside or pressing `Esc` closes smoothly with interruptible Miuix spring.)*

### 4.2 Desktop-Specific Ergonomics (Previously Missing)
1. **Interactive Right-Edge Vertical Scrollbar:**
   - Custom Compose PC scrollbar pinned to the right edge (`10dp` hit zone, `6dp` translucent pill thumb widening to `8dp` on hover/drag, theme-adapted light/dark accent tint, `PointerIcon.Hand`).
   - Supports pointer drag-to-scroll, track click jump, smooth mouse-wheel scrolling, and keyboard `PageUp`/`PageDown`/`Home`/`End`. Auto-hides cleanly when `pageScroll.maxValue == 0`.
2. **Seek Bar Hover & Scrub Lyric Preview Tooltip (`#seek-tip`):**
   - Hovering pointer anywhere along the Seek `LiquidSlider` on PC (even without pressing!) displays a floating pill tooltip anchored above the hovered X position (clamped inside bar bounds) showing:
     - Monospace timestamp (`1:20`) in accent ink
     - Synchronized lyric line at that exact timestamp (`この部屋から見えてる景色を全部`) if lyrics exist for the active track (`peekLineAt(previewSec)`).
   - While actively scrubbing, tooltip stays visible and tracks the refractive glass thumb smoothly.
3. **Full PC Pointer Cursors (`PointerIcon.Hand`):**
   - Applied to every button, tab, slider, scrollbar thumb, Waifu card, Avatar click zone, social link, track category tag, playlist row, heart button, lyric line, and close icon.

### 4.3 Category Nav (`#audio-category-nav`) — Pure `AndroidLiquidGlass`
- Natural per-tab full widths measured via `onPlaced` (zero `"..."` truncation for `"Shiina Mahiru 10"`, `"Waguri Kaoruko 4"`, `"Konohana Hinako 2"`).
- Dynamic gliding Liquid Glass capsule interpolating both `translationX` and `width` across fractional index, with real `kyant0:backdrop` optical refraction + chromatic dispersion on press/drag (`1.15x` swell).
- Soft horizontal edge alpha-fade (`CompositingStrategy.Offscreen` + `BlendMode.DstIn`) on left/right whenever off-screen tabs exist (concentric `4dp` rest inset).
- **Dual-drag restored:**
  - **Kiểu 1:** Grab & drag the active glass pill → 1:1 pixel tracking, optical swell, edge auto-pan, snap on release.
  - **Kiểu 2:** Free drag/swipe anywhere outside the active pill (PC mouse OR touch) with `6dp` slop, click cancellation on pan, inertial `exponentialDecay` fling + PC mouse wheel horizontal scroll.

### 4.4 Audio, Visualizer, Background, Zen Mode & Missing 5.5 Micro-Features
- **Web Audio Pipeline (`WebMediaBridge.kt`):** `AudioContext(latencyHint='playback')` → `MediaElementSource` → `GainNode` (drives **1.0s Crossfade** & **5s Sleep Fade-Out**) → 5 Biquad EQ filters (`60Hz lowshelf`, `250Hz peaking`, `1000Hz peaking`, `4000Hz peaking`, `12000Hz highshelf`) → `AnalyserNode(fftSize=2048, minDecibels=-95, maxDecibels=-15, smoothingTimeConstant=0.25)` → destination.
- **Audio Reactivity (`js/audio-reactivity.js` exact port):** 48 logarithmic frequency bands (`40..14000Hz`), 75th-percentile rolling AGC, spectral flux onset/kick detector, zero-crossing aligned 64-pt PCM waveform, sampled on **VSync (`withFrameNanos`)** into an isolated `@Stable AudioReactivityStore` (zero Compose layout recompositions!).
- **Avatar Stage (`Minkoi55AvatarStage`):**
  - Click anywhere on Avatar (excluding `Visualizer` button) cycles to next available Waifu persona (`js/avatar.js:660`).
  - Clicking active Waifu card cycles non-repeating **Banner Shuffle Bag** (`banner-shuffle.js` + `banner-masters.js`).
  - 4 live modes (`Aurora Crown`, `Spectral Halo`, `Manga Soundwave`, `Kinetic Orbit`) with analytic `dt`-normalized spring oscillators, fading cleanly to subtle resting arcs when paused (no static gear).
- **Zen Mode:**
  - 3-phase interruptible Miuix spring morph (`cardFade`, `headerFade`, `bannerScale 1.018`, `dockSlide`) matching `js/features.js:179`.
  - **Borderless `ZenInkText` lyrics directly over wallpaper (ZERO blur box / ZERO background rectangle)** with breathing enter/exit fade.
  - Pure `AndroidLiquidGlass` `#zen-mini-dock` (1-row Desktop, 2-row Mobile) with live optical refraction + interactive `tanh` fluid drag swell.
  - **Screen Wake Lock API** (`navigator.wakeLock.request('screen')`) while in Zen Mode.
- **Additional 5.5 Details Included:**
  - Keyboard shortcuts: `Space`, `Esc`, `Z`, `M`, `J`, `K`, `S`, `R`, `←/→` (`±5s` or `Shift+←/→` prev/next), and **Number keys `1`–`8`** for instant Waifu switching.
  - **Discord Live Status (Lanyard API):** Mirrors `main` (`js/config.js:20`) with `discordId = ""` by default (poller stays dormant with zero HTTP requests/404s, displaying pulsing emerald `AVAILABLE`); whenever a valid 18-digit `discordId` is configured, polls `api.lanyard.rest/v1/users/<id>` every 30s for `ONLINE / IDLE / DND / SPOTIFY`.
  - **All 16 bundled real fonts** (`Space Grotesk`, `Plus Jakarta Sans`, `Fira Code`, `M PLUS 1p`, `Font Awesome 6.5.1 Solid/Regular/Brands`).
  - **Snapshot Card PNG (1200×675 Retina)**, **OS MediaSession**, **localStorage** persistence for all preferences, **iQOO audio optimization dismissible notice**, and Warm Alabaster Light / Obsidian Aether Dark theme tokens.

---

## 5. High Refresh Rate (60Hz–240Hz+) & Clean Baseline Performance Architecture

### Native Refresh Rate Scaling (PC 60–240Hz+ & Mobile LTPO / LTPS)
- Compose Multiplatform Wasm (`withFrameNanos`) automatically synchronizes 1:1 with the display's browser VSync (`requestAnimationFrame`), so 120Hz/144Hz phones and 144Hz/240Hz PC monitors run at full native Hz with zero hardcoded 60fps cap.
- **Mobile LTPO & LTPS Optimization (Built into Core Loops):**
  - **LTPO (1Hz–120/144Hz variable panels, e.g., iQOO/OriginOS, flagship OLED):** Never keep unnecessary 120fps `withFrameNanos` loops spinning while music is paused & screen is idle! When `isPlaying == false` and visualizer `sceneOpacity < 0.005f`, the Visualizer physics loop parks cleanly (0 idle wakeups) so LTPO drops down to 1Hz–10Hz to save battery and stay cool; the moment playback starts or the user touches/drags, it ramps seamlessly back to 120/144Hz. Background `document.hidden` pauses all `withFrameNanos` loops completely.
  - **LTPS (stepped 60Hz/90Hz/120Hz panels):** Zero root recomposition + reduced mobile particle count + `0.28×` fluid shader prevent thermal frame drops that force LTPS phones down from 120Hz to 60Hz.
- **5 High-Hz Safety Invariants enforced in code:**
  1. **Universal `dt` Normalization:** Every physics loop (`VisualizerPhysicsState`, `AdaptiveParticlesLayer`, `FluidBackgroundShaderLayer`, `CouiOverScroll`) advances strictly by `dt = ((now - lastNanos) / 1e9f).coerceIn(0.002f, 0.05f)` (up to 500Hz safe; tab-switch explosion-proof).
  2. **COUI RK4 High-Hz Clamp Fix:** `CouiReboundOverScroller.update` uses `max(0.002f, frameDeltaSec)` instead of `0.008f` so spring-back speed on 144Hz/240Hz matches 60Hz identically.
  3. **VSync-Locked FFT Sampling:** `AudioReactivityStore` samples `WebMediaBridge` inside `withFrameNanos` (NOT `delay(33L)`) so visualizer motion has zero 30Hz step-jitter on 120–240Hz panels.
  4. **Zero-Recomposition Frame Loop:** `AudioReactivityStore` exposes a primitive `frameTick` read **only inside `Canvas` draw scopes** — the Compose widget tree never recomposes on audio ticks.
  5. **Smart `Backdrop` & Quarter-Res Shader Budget:**
     - `FluidBackgroundShaderLayer` renders via SKSL at `0.28×` internal resolution (matching 5.5 `scale = 0.25`) and halts in Zen Mode.
     - `LiquidButton` inside `#main-card` renders lightweight crisp glass rim + cursor-tracking specular sheen at rest (0 extra GPU FBO blur passes) and smoothly activates full `kyant0:backdrop` optical lens refraction whenever hovered/pressed (`pressProgress > 0.01f`).
     - `#audio-category-nav` gliding pill, `#zen-mini-dock`, active `LiquidSlider` thumbs, `#main-card`, Header, and open Popups maintain full live GPU backdrop effects.

*(Advanced dynamic hardware/GPU/driver auto-tiering is intentionally left out of this phase and reserved for the user's dedicated Optimization Pass afterward.)*

---

## 6. Clean Package Architecture (Replacing Patched `minkoi-cmp/composeApp/src/`)

```text
minkoi-cmp/composeApp/src/
  commonMain/kotlin/dev/minkoi/app/
    bridge/        # MinkoiMediaBridge interface, AudioReactivityStore (zero-recompose), LyricLine
    data/          # MinkoiCatalog (8 Waifus, 34 tracks, 7 speed presets, 5-band EQ presets, banner shuffle bag)
    coui/          # Pure COUI 17: Theme, Squircle, MaterialBlur, Button, RK4 OverScroll (240Hz-safe), RubberSheet
    liquid/        # Pure AndroidLiquidGlass: Motion/DampedDrag, LiquidButton (smart backdrop), LiquidSlider (H+V + hover tooltip), LiquidCategoryNav
    miuix/         # Pure Miuix: OverlayCoordinator, DesktopAnchoredPopover, MobileBottomSheet, CrossfadeSwitch
    effects/       # FluidBackground (expect), AdaptiveParticles, AvatarVisualizerStage (4 modes), VinylPlatter, MiniEqBars
    ui/
      desktop/     # MinkoiDesktopLayout (>=861dp), DesktopHeader, DesktopScrollbar, DesktopPopovers (EQ 5-band, Sleep, Playlist, Visualizer side, Lyrics)
      mobile/      # MinkoiMobileLayout (<861dp), MobileHeader, MobileSheets (EQ, Sleep, Playlist, Visualizer, Lyrics, More), ZenFab
      shared/      # Shared widgets (WaifuCard, NewPersonaCard, IqooNotice, Footer, Icons, Toast)
      zen/         # ZenModeOverlay (3-phase morph, borderless ZenInkText, Desktop 1-row & Mobile 2-row Liquid Dock)
      StudioRoot.kt
  wasmJsMain/kotlin/
    Main.kt
    dev/minkoi/app/bridge/WebMediaBridge.kt      # Web Audio (Crossfade + 5-band EQ + 2048 FFT), Lanyard, WakeLock, Snapshot, MediaSession, Fonts
    dev/minkoi/app/effects/FluidBackgroundActual.kt # 0.28x SKSL FBM Fluid Shader
```

---

## 7. Calls Made by Architect (Confirmed / Final Check)

1. **Lyrics panel on PC (`440dp × min(540dp, 76vh)`):** Compact non-blocking floating popover anchored neatly over the right Audio Suite area near `❞` — zero dark fullscreen scrim, left Avatar + live Visualizer stays 100% uncovered, keeps exact 5.5 `Hiển thị lời` 6-layer dropdown.
2. **Inside EQ popover:** 5 vertical sliders use pure vertical `AndroidLiquidGlass` sliders; `Crossfade` toggle uses pure `Miuix` Switch. *(Approved by user)*
3. **Baseline 60–240Hz & LTPO/LTPS smooth budget:** Idle small buttons inside `#main-card` use zero-FBO glass rim and promote to live `kyant0:backdrop` optical lens on hover/press; paused idle loops park cleanly for LTPO phones; deeper GPU/CPU/driver auto-tiering deferred to next phase. *(Approved by user)*

---

## 8. Verification Plan (Post-Build)

Every rebuilt feature will be verified via automated Edge D3D11 Playwright checks AND direct visual screenshot inspection across PC Dark/Light (`1440×900`) and Mobile Dark/Light (`390×844 @ 2x`):
- Zero console errors, zero HTTP 404s, all 16 fonts loaded.
- PC anchored non-blocking popovers verified visually (EQ 5 vertical sliders + Crossfade, side Visualizer next to dancing Avatar, Playlist with NOW header & search, Sleep with "Hết bài hiện tại").
- PC right-edge scrollbar visible & draggable; Seekbar mouse-hover lyric tooltip (`1:20 + lyric line`) verified visually without clicking.
- `PointerIcon.Hand` verified on Shadow DOM `<canvas>` for all controls; `FilterQuality.High` verified on close-ups.
- Category Nav full labels + edge fade + both Kiểu 1 & Kiểu 2 verified.
- Zen Mode borderless `ZenInkText` (zero blur box) + elastic Liquid Dock verified on PC & Mobile.
- Frame timing (`rAF` delta) measured during active playback to confirm zero recomposition stutter.
