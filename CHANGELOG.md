# Changelog

All notable changes to the **MinKoi Studio** project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

---

## [Unreleased]

### Added
- **Wasm Studio 5.6**: Kotlin/Wasm + Compose Multiplatform client with matte boot archive intro, Liquid Glass/COUI/Miuix surfaces, Zen mode, live visualizers, elastic controls and the resting chibi kaomoji strip.
- **Persona & archive expansion**: 12 personas (including Hoshino Ruby, Yanami Anna, Kano Chinatsu and Kubo Nagisa) and 117 tracks with 4K PC/phone banners and 36 synced trilingual lyric files (track 35–67 and 86, 87, 91).
- **Kubo Nagisa (Kubo-san wa Mob wo Yurusanai)**: 27 PC + 11 phone banners, chibi avatar/boot-art cut from a 1080p TV anime episode-5 chibi frame (colour-based cutout, no AI repaint), 32 tracks (10 singles + 22 OST, IDs 86–117) from official anime site art with per-asset credit manifest, plus 3 synced lyric files (tracks 86, 87, 91), Zen ink pair, quote and boot line.
- **Kubo catalog parity**: `MinkoiCatalog` routes tracks 86/87/91 to `lyrics/track-<id>.json`; `BannerFraming` ships face bounds for all 38 banners and `BannerShuffleBag` pairs same-master PC/phone variants.

### Changed
- Boot archive portraits now exist for all 12 personas, generated from the existing non-AI avatar art, and the fallback quote keeps the selected persona's portrait.
- Playlist search folds Vietnamese diacritics, case, combining marks and full-width Latin input, and matches every query token across title, artist, version and persona.

### Fixed
- Initial theme now matches the boot `data-theme`: a stored dark/light choice wins, otherwise the system `prefers-color-scheme` decides; the in-app toggle updates `html[data-theme]` together with the theme-color meta, and live OS scheme changes apply while no explicit choice is stored.
- Player volume is restored from `minkoi_player_volume` on reload instead of always starting at 45%.

---

## [3.5.0] - 2026-11-14

### Fixed
- **Critical Mobile Liquid Glass Recovery (P0 Resolved)**:
  - Completely resolved the issue where the category indicator was invisible on real mobile devices across Eco, Balanced, and High quality tiers.
  - Eliminated `-webkit-mask-image` and `mask-image` on `.audio-category-nav` scroll container, preventing WebKit / Android WebView hardware-accelerated compositing layer drops and offscreen buffer isolation.
  - Removed `mix-blend-mode: overlay` from `.liquid-glass-shimmer` which triggered WebKit layer discarding inside scrollable contexts.
  - Introduced robust solid/RGBA fallback properties before all `color-mix()` declarations, ensuring full visual rendering on mobile browsers with partial or legacy CSS Color 5 engines.
  - Re-architected **Eco Mode** with a vibrant, high-contrast, saturated accent pill (`#0284c7` to `#0369a1` gradient with glowing aura and 2px border) that is immediately visible without GPU blur overhead.
  - Refined **High & Balanced Modes** with multi-stop luminous glass, top specular bevel highlight (`inset 0 1.5px 2px rgba(255, 255, 255, 0.75)`), bottom rim shadow, and glowing accent halo.
  - Polished **Light Mode** porcelain-glass capsule with crisp borders and high-contrast `#0f172a` active text.
  - Added `.has-liquid-nav` state management with graceful fallback styling for `.cat-tab.active` to ensure zero flash of unstyled/invisible tabs.
  - Added `document.fonts.ready` lifecycle listener in `js/ui/components.js` to synchronously re-measure tab dimensions when web fonts finish loading.

### Added
- **Multi-Viewport Automated QA Suite**: Created `scripts/qa/verify-v3-5.ps1` testing 9 viewport sizes (320x720, 360x800, 375x812, 390x844, 393x873, 412x915, 430x932, 768x1024, 1440x900), persona switching, auto-centering scroll position, and zero console errors.
- **Cache-Busting Update**: Bumped asset cache versions to `?v=35.0` across all CSS and JavaScript references in `index.html`.

---

## [3.4.0] - 2026-11-14

### Added
- **Miuix Tactile Controls**: Interactive button press physics (`scale(0.91-0.93)`) with cubic-bezier bounce recovery for playback buttons, hero play control, and quick action icons.
- **Automated QA Verification Suite**: Standalone test runners (`scripts/qa/verify-assets.ps1` and `scripts/qa/verify-lyrics.ps1`) for non-interactive dependency and regression checks.

### Fixed
- **Mobile Luminous Glass Capsule Hotfix**: Redesigned `.liquid-glass-indicator` with dual-stop luminous gradient, elevated `z-index: 1`, high-contrast specular reflections, and glowing active text, eliminating the washed-out/flat appearance on mobile screens under Balanced and Eco quality tiers.
- **Zero-Lag Gesture Engine**:
  - Eliminated the ~1 second drag freeze and abrupt jump during edge auto-scrolling by synchronizing indicator transform updates in the exact same `requestAnimationFrame` step as container scrolling.
  - Resolved mobile layout thrashing by caching tab geometry in memory during drag, avoiding `getBoundingClientRect` calls during `pointermove`.
  - Added gesture disambiguation to smoothly yield to native vertical page scrolling when `dy > dx`.
  - Shielded `ResizeObserver` from resetting active springs mid-drag.
- **Lyrics Engine Integrity**: Verified 15/15 regression unit tests pass with zero failures.

---

## [3.3.0] - 2026-11-13

### Added
- **Shared-Element Morphing Player**: Continuous visual transition when opening the playlist flyout, connecting the now-playing track art and title seamlessly with the player dock.
- **Tactile Volume Slider V2**: Dynamic accent gradient fill bar with interactive scrub state and enlarged thumb feedback.
- **Touch Hit-Target Expander**: Expanded seek bar touch interaction zone to 42px via `::before` pseudo-element without increasing visible track height.

### Fixed
- Tooltip timestamp clamping at 0% and 100% boundary positions on seek bar scrub.

---

## [3.2.0] - 2026-11-13

### Added
- **Liquid Navigation V2**: Continuous drag tracking with Miuix rubberband boundary resistance and edge auto-scrolling.
- **Waifu Adaptive Ambient Lighting**: Audio visualizer reactivity with dynamic disc halo pulse and reactive avatar aura.
- **ListPopup Spring Physics**: Spring-driven popup opening and closing transitions with state machine generation tracking.

---

## [3.1.0] - 2026-11-12

### Added
- **Miuix iOS-Like Liquid Glass Navigation**: Integrated floating liquid indicator underneath the `STUDIO AUDIO SUITE` header with stretch and squash deformation.
- **Overlay Trapping & Accessibility**: Escape key handling, backdrop dismiss, and focus trapping for modal dialogs.

---

## [3.0.0] - 2026-11-12

### Added
- **HyperOS Miuix Architecture**: Integration of analytical spring physics engine (`js/ui/spring.js`) and squircle border calculation (`js/ui/squircle.js`).
- **Modular Lyrics Engine V2**: Decoupled multi-file architecture with TTML/LRC parsers, continuous sweep animation, and line-level fallbacks.
- **Quality Tiers**: Automatic hardware profiling and manual selection between High (full GPU blur), Balanced (reduced blur), and Eco (solid contrast).

---

## [2.0.0] - 2026-11-04

### Added
- **8 Persona Roster**: Alya Kujou, Shiina Mahiru, Waguri Kaoruko, Sakura Miku, Shinobu Uzuki, Konohana Hinako, Asanagi Umi, and Nakano Miku.
- **Studio Audio Suite**: 31-track audio library with instant persona filtering and non-interrupting playback.
- **Dual Responsive Wallpapers**: Non-repeating random crossfade between desktop and mobile aspect ratio banners.
- **Zen Mode**: Distraction-free listening experience with auto-dimming dock controls and Screen Wake Lock API.
