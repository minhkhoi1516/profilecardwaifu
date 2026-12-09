# MINKOI 5.5 Wasm Core Polish, Full Parity, Typography, Zen Colors & Smart GPU/Cache Engine — Design Spec (Rev 3 — Final Hardened)

- **Date:** 2026-12-09
- **Branch:** `feature/wasm-rewrite` (base: `main`, clean rebuild baseline HEAD: `e2c57e6`)
- **Status:** Final Hardened Spec (Builder Check 9/9 + Doubt Cycle 1 17/17 + Doubt Cycle 2 11/11 reconciled) — Ready for User Approval
- **Supersedes / Extends:** `docs/superpowers/specs/2026-12-07-minkoi-55-wasm-clean-rebuild-design.md`

---

## 1. Intent, Goals, Non-Goals & Hard Constraints

### Intent & Why Now
The clean-slate Kotlin/Compose Multiplatform Wasm rebuild on `feature/wasm-rewrite` now has a solid, independently reviewed 3-library pure architecture (`COUI 17` + `AndroidLiquidGlass` + `Miuix`) and separated Desktop/Mobile shells. Before tackling the Kawaii 8-Waifu Loading Screen or merging to `main`, this phase perfects the **core application ("ruột") across 5 pillars**:

1. **100% MINKOI 5.5 Feature Parity (Zero Cuts):** Restore every missing or subtly divergent feature identified in the forensic parity audit against legacy 5.5, with one explicit user refinement: replace all `iQOO`-specific notice and toast copy with clean, device-agnostic background-playback guidance.
2. **Luminous Translucent COUI 17 Glass:** Eliminate the opaque/muddy slate feel of `#main-card`, headers, popovers, and the Zen exit hint pill by calibrating true translucent ColorOS 17 / COUI 17 material blur so anime wallpapers glow naturally through frosted glass while preserving crisp text contrast.
3. **Soft, Harmonious EN / VI / JP / Cyrillic Typography:** Replace stiff `Space Grotesk`, Vietnamese-broken `Fira Code` (missing 92/134 Vietnamese accented glyphs), and heavy 3.44 MB `M PLUS 1p` with `Be Vietnam Pro` + **subsetted** `Zen Maru Gothic` (covering JP + CJK punctuation + Cyrillic + `♪` in `<= 1.5 MB`) + `JetBrains Mono NL` (100% Vietnamese), per-script `AnnotatedString` rendering in a pure leaf package, 2-stage progressive loading, and multi-weight `@font-face` registration (including JP) for Snapshot PNG export.
4. **Customizable Borderless Zen Mode Lyrics Colors:** Restore real WCAG 10th-percentile wallpaper contrast sampling via a `40×14` Skia offscreen crop (`zen-ink.js` algorithm) as the `Tự động` default, plus a compact color-palette trigger on the Zen Liquid Dock (and synced in Lyrics settings) offering curated high-readability Neon/Waifu/Ivory presets, custom color picking, and optional gentle per-layer color harmony (`Đồng bộ` / `Phân tầng dịu`) — strictly **ZERO blur box / ZERO backdrop card**.
5. **Smart Auto GPU / CPU / Driver & Memory/Cache Engine (ZERO Visual/Feature Cuts):** Deliver dramatically smoother frame times and lower RAM on weak/old GPUs (e.g., 2011 Intel HD 3000 D3D11 baseline `116–132ms/frame`) and LTPO/LTPS phones **without disabling any organic visual effect, elasticity, or color** — through zero-waste rendering, pre-baked Skia COUI wallpaper blur caching on `Smooth` tier (true 0 blur FBOs/frame!), silent hardware/runtime auto-tiering with monotonic high-Hz latch & anti-ping-pong pinning, in-Skia viewport-capped image downscaling, and hardened browser Cache Storage + LRU caching.

### Non-Goals & Out of Scope (Explicitly Deferred)
- **Kawaii 8-Waifu Loading Screen + Anti-Bot Shield:** Deferred to the next phase after core approval.
- **Legacy `Frosted / Liquid` nav switcher:** Permanently removed (unified Hybrid is the single experience).
- **Merging / Deploying to `main`:** Out of scope for this spec; all work stays on `feature/wasm-rewrite`.

### Hard Constraints (Anti-Goals)
1. **ZERO legacy root 5.5 files modified:** Never touch `index.html`, `css/`, `js/`, `assets/`, `music/` at repo root (`git diff --name-only main` stays 100% inside `minkoi-cmp/` and `docs/superpowers/`).
2. **Strict 3-library pure separation preserved:** `dev.minkoi.app.coui.*` (pure COUI 17), `dev.minkoi.app.liquid.*` (pure AndroidLiquidGlass — zero COUI/ui.shared physics imports; only `CouiTheme.fonts` and pure leaf `dev.minkoi.app.text` allowed), `dev.minkoi.app.miuix.*` (pure Miuix).
3. **ZERO device / GPU / brand names on UI:** Never display `iQOO`, `Intel HD 3000`, `RTX`, `Adreno`, `Mali`, driver strings, or phone model names anywhere in user-facing UI text or toasts (including fixing the existing `"Đã đóng hướng dẫn iQOO"` toast at `StudioRoot.kt:1516` + automated grep over UI packages before sign-off). Hardware telemetry stays strictly internal to `perf/` and `bridge/`.
4. **ZERO visual/feature cuts on weak GPUs:** Fluid shader, ambient particles, translucent COUI glass blur, elastic Liquid Glass buttons/sliders/nav, 4-mode audio visualizer, 60fps karaoke word sweep, and Zen wallpaper drift remain visibly active on every tier.
5. **ZERO blur box behind Zen lyrics:** Zen lyrics render strictly via borderless opaque ink fill + adaptive contrast outline stroke + soft drop/neon shadow.
6. **Desktop (`>= 861dp`) vs Mobile (`< 861dp`) separation & `FilterQuality.High` + `PointerIcon.Hand` invariants preserved.**
7. **Zero console errors, zero page errors, zero HTTP 404s** (including gating repository lyrics JSON fetches strictly on the 27 existing `SOURCE_TRACK_IDS`).

---

## 2. Approaches Considered & Selected

### Approach 1 (Selected by User): Zero-Waste + Pre-Baked `Smooth` COUI Blur + Per-Script Progressive Subsetted Fonts + Hardened Dual-Layer Cache
- Eliminates wasted resting slider FBOs and per-frame shader/brush allocations, moves raw 48-band + 3-macro + 64-pt wave extraction to JS (eliminating the 2,048-call `timeBuf` loop while keeping 100% of stateful AGC/flux/reactivity/delay math in ONE tested Kotlin `AudioReactivityEngine` + `AudioReactivityStore`), isolates high-frequency playback/clock state into leaf composables, uses a pre-baked offscreen Skia blurred+blended wallpaper cache on `Smooth` tier for genuine **0 blur FBOs/frame**, downscales oversized wallpapers inside Skia Wasm (zero raw RGBA bridge stalls), adopts `Be Vietnam Pro` + subsetted `Zen Maru Gothic` + `JetBrains Mono NL` with pure leaf per-script `AnnotatedString`, adds WCAG-scored adaptive/neon/custom borderless Zen lyric colors, and restores 100% of missing 5.5 parity features.
- **Why selected:** Only approach that achieves silky-smooth performance on old/weak GPUs *without* cutting organic visual effects or colors, while solving font softness/glyph coverage and glass translucency at the root.

### Approach 2 (Rejected): In-Place Alpha/Font Tweaks Only
- Leaves Skiko running 7–14 live Gaussian blur FBO passes every animated frame on weak GPUs and keeps the 5.19 MB eager font download.
- **Why rejected:** Cannot overcome the Intel HD 3000 116ms bottleneck without disabling blur or shader effects.

---

## 3. Pillar 1 — Luminous Translucent COUI 17 Glass Calibration

### Root Cause of Current "Muddy / Opaque" Look
Currently in `CouiMaterialBlur.kt`, `CardDark` stacks `mixColor` (`0x52`, 32%) + `blendColor` (`0x5E`, 37% Overlay) + `surfaceTint` (`0xAD`, 68%) over `StudioRoot.kt`'s `0x4A..0x5A` veil (~85% combined opacity in Dark; ~93% in Light). Similarly, `ZenModeOverlay.kt:233` paints `Color(0x6E10141E)` over the Zen exit hint pill.

### Calibrated COUI 17 Translucent Material Tokens (`CouiMaterialBlur.kt`)
Retain pure ColorOS 17 `COUIMaterialBlend` SKSL shader + specular top crest + 155° diagonal glass sheen + G2 squircle rim, with calibrated translucent tokens:

| Surface | Mode | `blurRadiusPx` (Kawase input) | `mixColor` | `blendColor` (Mode) | `surfaceTint` | Target Visual Feel |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Card** | Dark | `88f` | `0x24141822` (14%) | `0x2A10141C` (Overlay) | `0x5C151922` (36%) | Luminous obsidian crystal glass; wallpaper hues & contours glow smoothly through with crisp white/accent text contrast |
| **Card** | Light | `88f` | `0x40F5F2EA` (25%) | `0x16EBE6DA` (ColorDodge) | `0x7DF5F2EA` (49%) | Luminous warm alabaster frosted glass; bright anime tones breathe cleanly behind the card |
| **Header** | Dark | `78f` | `0x22141822` (13%) | `0x2410141C` (Overlay) | `0x52151922` (32%) | Light floating glass bar; `.is-scrolled` sharpens rim +6% & deeper shadow without recreating backdrop |
| **Header** | Light | `78f` | `0x3CF5F2EA` (24%) | `0x14EBE6DA` (ColorDodge) | `0x78F5F2EA` (47%) | Matching luminous warm alabaster header with `.is-scrolled` elevation |
| **Dialog / Popover / Toast** | Dark | `116f` | `0x34191E28` (20%) | `0x36121620` (Overlay) | `0x8A181C26` (54%) | Higher readability over busy card controls while staying visibly frosted COUI glass |
| **Dialog / Popover / Toast** | Light | `116f` | `0x52F8F5ED` (32%) | `0x1EECE8DF` (ColorDodge) | `0xA6F8F5ED` (65%) | Crisp readable alabaster popover with luminous edge |
| **Zen Top Exit Hint Pill** | Dark | `64f` (`CouiMaterialBlurDefaults.zenHint(true)`) | `0x2010141E` | `0x1E0D111A` (Overlay) | `0x4210141E` | Translucent dark COUI blur pill (`cornerRadius = CouiSquircleDefaults.FullRadius`) with snow text `Color(0xFFF3F5FA)` & `CouiTheme.colors.accentInk` icon |
| **Zen Top Exit Hint Pill** | Light | `64f` (`CouiMaterialBlurDefaults.zenHint(false)`) | `0x30F5F2EA` | `0x12EBE6DA` (ColorDodge) | `0x64F5F2EA` | Translucent alabaster COUI blur pill (`cornerRadius = CouiSquircleDefaults.FullRadius`) with **dark ink text `Color(0xFF1F242C)`** & **`CouiTheme.colors.accentInk`** icon (WCAG >= 7:1 contrast!) |

### Atmospheric Veil, Inner Surface & Keyed Brush Cache
- Lighten `StudioRoot.kt` readability veil behind `#main-card`:
  - Dark: `0x28090B12` → `0x1C090B12` → `0x3407090F` (easing cleanly to `0f` in Zen Mode).
  - Light: `0x24F4F1E8` → `0x16F4F1E8` → `0x2CEAE6DC` (easing cleanly to `0f` in Zen Mode).
- Calibrate `CouiTheme.cardInnerSurface` to `0x5E121620` (Dark) / `0x70FFFFFF` (Light) while keeping >= 7:1 primary and >= 4.5:1 secondary text contrast.
- Cache diagonal sheen and top crest `Brush` objects inside a keyed LRU cache holder in `CouiMaterialBlur.kt` (matching `CouiGeometryCache`), eliminating per-draw gradient allocations.

---

## 4. Pillar 2 — Soft Harmonious EN / VI / JP / Cyrillic Typography & Progressive Loading

### Bundled Font Replacement (`wasmJsMain/resources/fonts/`)
Remove `SpaceGrotesk-*.ttf`, `PlusJakartaSans-*.ttf`, `FiraCode-*.ttf`, and `MPLUS1p-*.ttf` (5.19 MB total). Bundle official open-source OFL TTFs (keeping existing 3 FA TTFs):

| Role | Font Family | Weights & Size Budget | Coverage & Purpose |
| :--- | :--- | :--- | :--- |
| **Display & Body (`display`, `sans`)** | **Be Vietnam Pro** (OFL) | `400`, `500`, `600`, `700`, `800` (~420–450 KB total) | Purpose-built for Vietnamese diacritics; soft humanist warmth & crisp legibility at every size |
| **Japanese / CJK + Cyrillic + Symbols (`jp`)** | **Zen Maru Gothic** (OFL, **subsetted via `pyftsubset`**) | `500`, `700` (**`<= 1.5 MB` combined** — lighter than `M PLUS 1p`'s 3.44 MB!) | Soft rounded Japanese gothic ("maru") subsetted to: all Hiragana/Katakana + full JIS Level 1 + every Kanji/symbol in `MinkoiCatalog.kt`, all 28 existing `track-*.json` files, and all Kotlin UI literals + CJK punctuation `U+3000..303F`, `U+FF00..FFEF` + **Cyrillic `U+0400..04FF`** (Alya's `"Было бы неплохо..."`) + musical/typographic symbols (`♪` `U+266A`, `♫` `U+266B`, `→`, `←`, `·`, `•`, `—`, `–`, `…`, `×`, `✓`, `♥`, `☆`, `✦`) |
| **Monospace (`mono`)** | **JetBrains Mono NL** (OFL) | `500`, `600`, `700` (~650–800 KB total) | Soft geometric monospace with **100% Vietnamese Latin Extended coverage** (eliminates all 92 missing Vietnamese glyphs from `Fira Code`!) |
| **Icons (`faSolid`, `faRegular`, `faBrands`)** | Font Awesome 6 (existing) | `900`, `400`, `400` (~665 KB) | Already verified clean across all icons; add `MinkoiIcons.FaceSmile` (`\uF118`) and `MinkoiIcons.Spotify` (`\uF1BC`) + `FallbackVectorGlyph` |

- **Zero Tofu / Zero Missing Glyph Gate (Per-Script Routed Audit!):**
  1. Replace raw `"✨"` (`U+2728`) in `StudioRoot.kt:1172` with clean text (toast already renders `MinkoiIcons.Sparkles` FA icon).
  2. Replace `"☺"` (`U+263A`) in the bio pill (`MinkoiDesktopLayout.kt`, `MinkoiMobileLayout.kt`) with inline `FaIcon(MinkoiIcons.FaceSmile, fonts.faRegular)`.
  3. Run a build-time Python `fontTools` audit script that simulates `ScriptText`'s exact run routing and asserts **0 missing codepoints against the EXACT font assigned to each run** across: all 134 Vietnamese accented letters in `Be Vietnam Pro` & `JetBrains Mono NL`, all Kotlin UI string literals across `minkoi-cmp/composeApp/src/`, all strings in `MinkoiCatalog.kt`, and all 28 existing `js/lyrics/data/track-*.json` files!

### Pure Leaf Per-Script Mixed Text Rendering (`dev.minkoi.app.text`)
- Place `buildMinkoiScriptText` and `ScriptText` in a **zero-dependency leaf package** `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/text/ScriptText.kt` (zero `coui`/`liquid`/`miuix`/`ui.shared` imports — zero circular dependencies or library boundary violations!).
- **Exact Segmentation Rules (Zero Leading/Trailing Punctuation Tofu!):**
  - **Primary JP/Secondary Script Class (`isSecondaryScriptChar`)** routes directly to `jpFont`: Hiragana/Katakana/CJK (`U+3040..30FF`, `U+4E00..9FFF`, `U+3400..4DBF`, `U+3005..3007`), **ALL fullwidth & CJK punctuation** (`U+3000..303F`, `U+FF00..FFEF` — including `「」`, `（）`, `？`, `！`, `・`, `〜`, `～` even at string start/end!), **Cyrillic** (`U+0400..04FF`), and musical/special symbols missing from `Be Vietnam Pro` (`♪` `U+266A`, `♫` `U+266B`, `☆`, `♥`, `✦`).
  - **Intra-JP bridge coalescing:** ASCII spaces and simple ASCII punctuation (`~`, `-`, `'`, `!`, `?`, `,`, `.`) strictly sandwiched between two `isSecondaryScriptChar` codepoints stay inside the JP run so line-height & line-wrapping never jitter.
  - Everything else (Latin, Vietnamese accented characters, digits) stays in `latinFont` (`Be Vietnam Pro` / `JetBrains Mono NL`).

### 2-Stage Progressive Font Loading + In-Session Retry + Snapshot `@font-face`
1. **Stage 1 (Critical Core Pack):** Fetch `BeVietnamPro-{400..800}`, `JetBrainsMonoNL-{500..700}`, and 3 FA TTFs in parallel via hardened `fetchCachedBytes()` and publish immediately via `onCoreFontsReady(pack)`.
2. **Stage 2 (Background JP/Cyrillic Pack):** Immediately stream subsetted `ZenMaruGothic-{500,700}` asynchronously in background and publish updated `MinkoiFontPack(jp = zenMaruFamily, isJpLoaded = true)`.
   - **Bounded In-Session Retry:** Never lock in a failed Stage 2 pack; if Stage 2 fails transiently, retry once after 2.5s and again on `visibilityEpoch` resume while `!fonts.isJpLoaded`.
   - **Category Nav Re-center on Font Swap:** Key `LiquidCategoryNavBar`'s selection centering on `metrics.revision` (guarded against active user Kiểu 2 drag/scroll) so pill bounds & horizontal scroll stay aligned after Stage 1 & Stage 2 settle.
3. **Snapshot PNG 2D Canvas `@font-face` (`wasmJsMain/resources/index.html` + `WebMediaBridge.kt`):**
   - Declare `@font-face` rules for `"Be Vietnam Pro"` (`400..800`), `"JetBrains Mono"` (`500..700`), and `"Zen Maru Gothic"` (`500, 700`) in `wasmJsMain/resources/index.html`.
   - Every Canvas `ctx.font` declaration uses `"Be Vietnam Pro", "Zen Maru Gothic", sans-serif` (or `"JetBrains Mono", "Zen Maru Gothic", monospace`) so Alya's Cyrillic quote and JP titles render crisply without fallback!
   - Refactor `jsCaptureSnapshotPng` to `async` with a bounded `1500ms` `Promise.all` of explicit weight `document.fonts.load(...)` calls (`500`, `600`, `700`, `800` for Be Vietnam Pro; `500`, `700` for JetBrains Mono & Zen Maru Gothic), remove synthetic `italic` on missing italic TTF, and invoke `onResult(success: Boolean, message: String)` on ALL success/error/taint paths!

---

## 5. Pillar 3 — Customizable Borderless Zen Mode Lyrics Colors

### True WCAG 10th-Percentile Wallpaper Contrast Sampling (Skia `40×14` Offscreen Crop)
- **Zero second JS decode, zero CORS taint, 2.2 KB memory:** Whenever a wallpaper `ImageBitmap` loads or swaps (or viewport aspect bucket / Desktop↔Mobile changes), sample the exact lyric band directly from the already-decoded `ImageBitmap` via a tiny `40×14` offscreen Skia `Surface` (`Surface.makeRasterN32Premul(40, 14)` — single `drawImageRect` of the `ContentScale.Crop`-mapped lyric band -> `readPixels` of 560 pixels = **2.2 KB**, closing surface/pixmap immediately in `finally`!).
- **Exact Lyric Band Coordinates:**
  - Desktop (`>= 861dp`): `x: 26%..74%`, `y: 78%..89%` (matching `widthIn(max = 680.dp)` right above the 1-row Zen Dock).
  - Mobile (`< 861dp`): `x: 6%..94%`, `y: 66%..80%` (matching `widthIn(max = 356.dp)` right above the 2-row Zen Dock).
- Port the exact `js/lyrics/zen-ink.js:34-46` scoring algorithm in pure Kotlin (`ZenLyricTheme.kt`):
  - For all 560 pixels, compute ITU-R BT.709 relative linear luminance `L` (with sRGB gamma linearization) + `stdDev` (visual busyness).
  - Score both **Light Ink (`#FAFBFF`)** and **Dark Ink (`#151924`)** by **10th-percentile worst-case WCAG contrast ratio** and **fraction of samples achieving >= 4.5:1** -> producing `WallpaperInkSample(preferDarkInk, lightP10Contrast, darkP10Contrast, avgLuminance, stdDev)`.
  - Cache results by `(bannerUrl, isMobile, aspectBucket)` (<= 16 entries — 0 per-frame cost!).

### Borderless Color Presets, 100% Opaque Unsung/Sung Sweep Pairs & Optional Layer Harmony (`ZenLyricTheme.kt`)
Every color mode renders strictly via **borderless 100%-opaque ink fill + adaptive contrast outer stroke + dual-pass grounding shadow/neon glow** (**ZERO blur box, ZERO card background**):
- **CRITICAL STROKE & OPAQUE FILL DISCIPLINE:**
  - Because Compose `TextStyle(drawStyle = Stroke(width))` is **centered** on glyph paths (50% inside, 50% outside):
    1. **Unsung colors MUST be 100% opaque (`alpha = 1.0f`)** softened/desaturated shades (NEVER semi-transparent `alpha = 0.55f`, which would expose the dark inner stroke half and turn glyphs muddy!).
    2. Use Compose `Stroke` width **`2.4dp..3.4dp`** (scaled by `stdDev`), yielding a crisp **`1.2dp..1.7dp` visible outer rim** even on `1×` displays!
    3. Place the **dark grounding contrast drop shadow** on the unclipped **stroke pass** (ensuring legibility on bright skies), and place the optional **neon outer glow `Shadow`** on the **fill pass**!
    4. For `Line`-sync tracks (all 27 bundled repository tracks), render at full `sung` color without fabricating fake sub-word sweeps; smooth 60fps geometric sweep runs cleanly on `Word`/`Syllable`-sync tracks (ELRC/TTML).

| ID | Vietnamese Label | Sung JP Color (Opaque) | Unsung JP Color (100% Opaque, Word-Sync) | Stroke & Glow Calibration |
| :--- | :--- | :--- | :--- | :--- |
| `auto` *(default)* | **Tự động** | `#FAFBFF` (dark scene) / `#151924` (bright scene, per `preferDarkInk`) | `#B4BCCB` (dark scene) / `#556074` (bright scene) | Dark rim (`#0F131D`, `2.5–3.3dp`) + grounding shadow on dark scenes; warm alabaster rim (`#FAF8F2`, `2.6–3.4dp`) when `preferDarkInk == true` |
| `waifu` | **Theo Waifu** | Active persona accent lifted to perceptual lightness `>= 0.76` | Same hue softened/desaturated (`L ≈ 0.58`, opaque) | Deep charcoal rim (`2.6–3.4dp`) + grounding shadow + subtle persona glow on fill |
| `neon_cyan` | **Neon Cyan** | `#64F4FF` | `#72B4C2` (opaque) | Deep navy-black rim (`#07141F`, `2.6–3.4dp`) + grounding shadow + cyan neon halo on fill |
| `neon_sakura` | **Neon Sakura** | `#FF82DD` | `#C78BB8` (opaque) | Deep plum-black rim (`#1C0818`, `2.6–3.4dp`) + grounding shadow + sakura neon halo on fill |
| `neon_gold` | **Neon Vàng nắng** | `#FFDC73` | `#CBB577` (opaque) | Deep espresso-black rim (`#1B1205`, `2.7–3.4dp`) + grounding shadow + warm golden halo on fill |
| `neon_mint` | **Neon Mint** | `#6BFFBF` | `#77BF9F` (opaque) | Deep forest-black rim (`#061B13`, `2.6–3.4dp`) + grounding shadow + mint aurora halo on fill |
| `ivory` | **Trắng ngà** | `#FAF6EC` | `#C2BEB4` (opaque) | Crisp cinema dark rim (`#0D1017`, `2.5–3.2dp`) + grounding shadow |
| `custom` | **Tùy chỉnh** | User-chosen swatch / hue (opaque, luminance-guarded) | Opaque desaturated companion shade (`S*0.52, L*0.76`) | Auto-calibrated rim (`2.6–3.4dp`) + grounding shadow + matching glow on fill |

- **Optional Layer Harmony (`ZenLyricLayerHarmony`):**
  - `Unified` (`Đồng bộ`, default): JP = full `sung`/`unsung` color, Romaji = crisp opaque harmonious soft tint, VI = crisp opaque warm ivory `#F4F6FA` (or deep ink `#1E2433` when `auto && preferDarkInk`).
  - `Layered` (`Phân tầng dịu`): JP = chosen main color, Romaji = opaque soft complementary pastel (`+35°` shifted / lifted persona accent), VI = crisp luminous `#F7FAFF` (or subtle complementary tint).
- **Zen Dock Palette UI & Safe Dismiss Hierarchy:**
  - Compact circular color-swatch `LiquidButton` next to `CC` on both Desktop 1-row & Mobile 2-row Zen Docks.
  - Tapping opens a compact COUI-blurred floating palette strip **inside the bottom `Column` right above the dock** (`height <= 136dp` so it never collides with lyrics or top hint pill on `390×844`).
  - **Safe dismiss & cleanup (`isZenPaletteOpen` hoisted to `StudioRoot`):** Tapping outside the palette or pressing first `Escape` closes **ONLY** the palette strip; second outside tap or `Escape` exits Zen Mode. `setZenModeEnabled(false)` ALWAYS resets `isZenPaletteOpen = false` (covering `Z` key and Dock exit button).
  - Also synced with a compact `"Màu chữ Zen"` selector row inside Lyrics settings.
  - Persisted in `localStorage`: `minkoi_zen_lyric_color`, `minkoi_zen_lyric_custom_hex`, `minkoi_zen_lyric_harmony`.

---

## 6. Pillar 4 — Smart Auto GPU / CPU / Driver & Dual-Layer Cache Engine (ZERO Cuts)

### Layer A — Universal Zero-Waste Engine (Always Active, 0% Visual Change)
1. **Zero-FBO Resting `LiquidSlider` & `LiquidVerticalSlider` Thumbs (`LiquidSlider.kt`):**
   - Hoist `rememberCombinedBackdrop(backdrop, trackBackdrop)` unconditionally OUTSIDE the resting/live branch.
   - Gate `drawBackdrop` strictly on `val isLiveThumb by remember { derivedStateOf { dampedDragAnimation.pressProgress > 0.01f } }`.
   - **Preserve `backdrop:2.0.1` lens sampling matrix:** Keep `scaleX`/`scaleY`/`velocity` inside `drawBackdrop(layerBlock = ...)` when `isLiveThumb == true`, and apply the identical `scaleX`/`scaleY`/`velocity` inside a resting `.graphicsLayer { ... }` ONLY when `!isLiveThumb` (matching resting capsule `Shadow(5.dp)` so switching at `pressProgress == 0.01f` is seamless and full `~450ms` bounce wobble finishes smoothly at 0 FBO cost!).
   - Gate `.layerBackdrop(trackBackdrop)` on `isLiveThumb` so resting playback seek updates don't re-record track FBOs 4×/sec!
   - Transpose vertical `rememberBackdrop(trackBackdrop)` scale axes when `isVertical == true`.
2. **Packed 116-Float JS FFT Extraction + Single Kotlin `AudioReactivityEngine` & `AudioReactivityStore` (`WebMediaBridge.kt` + `PlatformMediaBridge.kt`):**
   - Eliminate the **2,048-call `timeBuf` JS↔Wasm loop**: JS computes in pre-allocated typed arrays and exposes 1 packed `Float32Array` of **`116` floats**:
     - `[0..47]`: 48 raw log-spaced band squared-energy sums,
     - `[48..50]`: 3 raw macro frequency band energies (`rawBass` 40–220Hz, `rawMid` 220–4000Hz, `rawTreble` 4000–14000Hz — integrated directly from raw FFT bins so overlapping low-band bins never distort macro energy!),
     - `[51..114]`: 64 raw un-gained zero-crossing decimated PCM wave bin averages,
     - `[115]`: raw PCM RMS.
   - Keep **100% of stateful DSP math** (75th-percentile AGC, onset/kick flux, **pre-compression `vizReactivity` sensitivity**, PCM AGC gain + `dt` smoothing) in ONE tested `commonMain` `AudioReactivityEngine`!
   - Store the **timestamped 16-slot `bands48` ring buffer (`history[16 * 48]` + `historyTimes[16]`) + `delayed(bandIdx, delaySec)`** directly on **`AudioReactivityStore`** (populated by `AudioReactivityEngine`, cleared on `resetToIdle()` and track switch!) so `AvatarVisualizerStage`'s `VisualizerPhysicsState.step()` consumes it directly in `commonMain` with zero extra bridge calls!
   - Update `sampleAudioReactivityInto(store, nowMs, reactivity)` and **remove** the duplicate post-compression `* visualReactivity` multiplier at `AvatarVisualizerStage.kt:254`.
   - Also expose a lightweight `audioStatus` field (`IDLE`, `BUFFERING`, `PLAYING`, `SUSPENDED`) on `AudioReactivityStore` (read in draw/caption without root recomposition!).
3. **Cached Sprite Atlas for `AdaptiveParticlesLayer` (`AdaptiveParticlesLayer.kt`):**
   - Pre-bake soft glow orbs, stardust sparkles, twilight fireflies, and both primary + glow variants for `sakura` petals and `snow` flakes into small cached `ImageBitmap` sprites (keyed on `(particleTheme, accentColor, isDark)`). Keep `ocean` bubbles as crisp vector strokes (0 gradient allocs).
   - Wire `prefers-reduced-motion` cleanly (pauses continuous motion, rendering calm ambient constellation!).
4. **Cached Brushes & Paths (`VinylPlatter.kt`, `AvatarVisualizerStage.kt`, `CouiMaterialBlur.kt`, `MinkoiSharedWidgets.kt`):**
   - `VinylPlatter`: draw grooves & 9-stop conic sheen once in `drawWithCache`, rotating via `graphicsLayer { rotationZ = angle }`.
   - `AvatarVisualizerStage`: hoist constant angle/harmonic arrays to `companion object` / `private val`; cache 24-step quantized brushes (`visualizer.js:138-150`).
   - `CouiMaterialBlur`: cache diagonal sheen & top crest brushes in a keyed cache holder.
   - `NewPersonaPlaceholderCard`: cache dashed squircle `Path` in `drawWithCache`.
5. **Leaf-Isolated `PlaybackClockState` (`MinkoiUiContract.kt`, `StudioRoot.kt`, Desktop/Mobile Layouts):**
   - Extract `currentTimeSec`, `durationSec`, `clockText`, `isScrubbingOrHovering`, and 60fps interpolated `livePlaybackMs` (active ONLY while playing AND Lyrics panel or Zen lyrics are visibly mounted; parked on pause/hidden!) into `@Stable class PlaybackClockState`.
   - **Strict Leaf Read Discipline:** Read `playbackClock.*` ONLY inside isolated leaf `@Composable`s (`SeekTimeAndSliderSection`, `DesktopClockPill`, `MobileClockSubRow`, `LyricsLiveList`, `LyricsInterludeBar`, `ZenAmbientLyricsBand`) — ZERO reads in `MinkoiStudioRoot`, `DesktopRightColumn`, or `MinkoiMobileLayout`!

### Layer B — True 0-FBO-Per-Frame `Smooth` COUI Glass + Stable Fluid Slot + Monotonic Anti-Ping-Pong `PerfTierEngine`
1. **True Pre-Baked Offscreen Skia Blurred+Blended Wallpaper Cache (`CouiBlurredBackdropCache` in `coui/`):**
   - Add `expect/actual` Skia helper:
     `createPreBlurredWallpaper(source: ImageBitmap, viewportW: Int, viewportH: Int, isDark: Boolean, blurRadiusPx: Float): ImageBitmap?`
   - Renders into `Surface.makeRasterN32Premul(scaledW, scaledH)` (`0.35×` viewport capped at `<= 720px` wide) in ONE pass:
     1. Draws `ContentScale.Crop`-fitted `source` wallpaper,
     2. Draws the exact mode-specific (`isDark`) atmospheric readability veil gradient,
     3. Applies `ImageFilter.makeBlur(sigma = kawaseSigma * 0.35f, tileMode = FilterTileMode.CLAMP)` (zero dark border vignettes!) + `COUIMaterialBlend` card tone parity (`mixColor` + `blendColor` calibrated to `High` parity!),
     4. Snapshots to `ImageBitmap` and closes temporary `Surface`/`Paint`/`ImageFilter`/`Image` immediately in `finally`!
   - Rebuilt **ONLY** when `(displayedBanner.url, viewportBucketW, viewportBucketH, isDark)` changes. Graceful fallback to solid COUI fallback surface tint while `displayedBanner.bitmap == null`.
   - **Proper `ModifierNodeElement` + Squircle Clipping in `CouiMaterialBlur.kt`:**
     - Implement `Smooth` blurred wallpaper crop sampling via a proper `ModifierNodeElement` implementing `GlobalPositionAwareModifierNode` + `DrawModifierNode` so root coordinates NEVER reset to `Rect.Zero` on recomposition!
     - **ALWAYS clip** the blurred wallpaper crop AND surface tint/sheen to the exact `CouiSquircleShape` / `Capsule` outline `Path` (`clipPath(outlinePath)`) so zero rectangular blur bleeds past squircle corners on Card, Header, Popovers, Sheets, or Zen Hint Pill!
     - Account cleanly for draw-phase `graphicsLayer` transforms (e.g., Zen morph `alpha` fades the card smoothly; popovers & sheets sample from root bounds cleanly).
2. **One Stable Composition Slot for `FluidBackgroundShaderLayer` (`StudioRoot.kt` + `FluidBackgroundActual.kt`):**
   - Remove the early `if (isZenMode) return` above `remember { RuntimeEffect.makeForShader(...) }` and `DisposableEffect` in `FluidBackgroundActual.kt:151` — keep `RuntimeEffect` & `FluidOffscreenSurfaceCache` alive in ONE fixed composition slot across Zen toggles and `High <-> Smooth` switches, simply skipping the draw/Canvas when `isZenMode == true`!
   - Move `AdaptiveParticlesLayer` into a clean sibling layer *above* `.layerBackdrop(stageBackdrop)` and *behind* `#main-card`/Zen Dock so particles NEVER trigger `stageBackdrop` invalidation in `High` mode either.
3. **Pure `dev.minkoi.app.liquid` Smart Resting Budget on `Smooth` Tier:**
   - Keep `LiquidCategoryNavBar` **100% pure `dev.minkoi.app.liquid`** (ZERO COUI imports!).
   - Pass `preferLightRestingGlass: Boolean` (`tier == PerfTier.Smooth`):
     - Keep the active gliding pill `Box` and its Kiểu 1 `dampedDragAnimation.modifier` **unconditionally mounted** (never drops active tab highlight or Kiểu 1 drag!); at rest on `Smooth` tier, both outer trough and active pill render crisp `drawWithCache` crystal glass (`0` FBO passes!), promoting live optical lens refraction during active hover/press/drag!
     - Keep the hidden `tabsBackdrop` `Row` mounted cleanly without mid-drag composition hitches, skipping its blur FBO when `!preferLiveLens`.
     - Gate `CompositingStrategy.Offscreen` DstIn edge-fade mask on `scrollState.maxValue > 0` so zero offscreen layer is allocated when all tabs fit.
   - Pass `alwaysLiveBackdrop = (tier == PerfTier.High)` to `Play Hero`, Mobile `#zen-fab`, and the 5 inner Zen Dock buttons (they stay live optical glass on hover/press while eliminating 6–7 redundant idle FBOs/frame!).
4. **Silent Hardware Probe & Monotonic Anti-Ping-Pong Hysteresis (`PerfTierEngine`):**
   - **Safe WebGL Probe (`WebMediaBridge.probeHardwareProfile()`):** Creates a tiny temporary WebGL context, safely checks `WEBGL_debug_renderer_info` (handling `null` on Firefox/Safari without crashing!), extracts internal capability flags (`isLegacyOrWeakGpu` for SM4 / D3D11 `vs_4_*` / Intel HD 2000–4000 / SwiftShader / llvmpipe / low-end Mali-4xx/Adreno-3xx), **immediately calls `gl.getExtension('WEBGL_lose_context')?.loseContext()`**, and reads `hardwareConcurrency`, `deviceMemory`, `connection.saveData`/`effectiveType`, and reactive `prefers-reduced-motion`. **Zero hardware/brand names ever leave `perf/`/`bridge/` into UI text!**
   - **Monotonic High-Hz Latch + Strictly Separated Hysteresis + Bounded Idle Probes:**
     - Measures active raw `rAF` deltas in bounded `1.6s` windows; when idle/paused, runs at most `idleProbesRemaining = 2` windows then stops polling (zero endless idle probes, matching `js/perf-engine.js:29`).
     - **Monotonic High-Hz Latch:** Once `p10 < 10.0ms` is ever observed, latch `detectedHighHz = true` for the session (never flips back to 60Hz under load!).
     - **60Hz thresholds (`!detectedHighHz`):** Demote `High → Smooth` on `heavyStreak >= 2` (`avg > 26ms || p95 > 42ms`); Promote `Smooth → High` on `healthyStreak >= 2` (`avg < 19.2ms && p95 < 30ms`).
     - **High-Hz thresholds (`detectedHighHz`):** Demote on `heavyStreak >= 2` (`avg > 14ms || p95 > 24ms`); Promote on `healthyStreak >= 2` (`avg < 10.5ms && p95 < 16ms`) — strictly below demotion, zero inversion!
     - **Zero Ping-Pong Guarantee:** Under `PerfMode.Auto`, if `hardwareProfile.isLegacyOrWeakGpu == true`, pin `Auto` ceiling at `Smooth` (user can still select `Cao` manually!). On modern GPUs, after `2` session demotions, lock `Auto` at `Smooth` for the session.
   - **Generic UI Selector in `⋮ More`:** 1 row **`Hiệu năng`** cycling `Tự động` *(default)* → `Cao` → `Mượt` (persisted in `minkoi_perf_mode`; badge displays strictly `Tự động` / `Cao` / `Mượt` — ZERO hardware/GPU strings!).

| Parameter | `High` Tier | `Smooth` Tier (Auto on Weak/Old GPU or User `Mượt`) |
| :--- | :--- | :--- |
| **COUI Glass Blur (`Header`/`Card`/`Popovers`)** | Live `drawBackdrop(stageBackdrop)` Kawase `78–116f` | **Pre-baked Skia blurred+blended wallpaper cache (`CouiBlurredBackdropCache`, clipped to squircle) — TRUE 0 blur FBOs/frame!** |
| **Fluid Background Shader** | Offscreen cap `240,000 px`, `60Hz` (same stable slot, never disposed in Zen) | Offscreen cap `100,000 px`, `24fps` (same stable slot — zero recompile!) |
| **`LiquidCategoryNavBar` & Hero/Zen Buttons** | Always-live optical backdrop + lens | Smart `drawWithCache` crystal glass at rest (pill & Kiểu 1 gestures always mounted); full live optical refraction on hover/press/drag |
| **Ambient Particles** | Full count (PC up to 42 / Mobile 16–24), cached sprites, outside `stageBackdrop` | PC 28 / Mobile 16, cached sprites, outside `stageBackdrop` |
| **4-Mode Avatar Visualizer & 60fps Lyrics** | Full native VSync (`60–240Hz+`), 64 Halo rays, cached brushes | Full native VSync (`60–240Hz+`), 48 Halo rays, cached brushes |
| **Interactive Springs (COUI RK4, Liquid, Miuix)** | Full native Hz (`60–240Hz+`) | Full native Hz (`60–240Hz+`) |

### Layer C — In-Skia Viewport-Capped Decode + Hardened Cache Storage + Smart Prefetch
1. **In-Skia Viewport-Capped Downscaling + Safe Deduplication (`WebMediaBridge.loadImageBitmap`):**
   - Transfer **compressed WebP/PNG bytes** (zero raw RGBA bridge freeze!).
   - Inside Skia Wasm (`Image.makeFromEncoded(bytes)`): if natural dimensions exceed `maxPhysicalPx = min(ceil(max(viewportW, viewportH) * dpr * 1.15f), 2048)` (or `384px` for avatars), draw once onto a downscaled `Surface.makeRasterN32Premul` with high-quality cubic/mipmap sampling, snapshot to `ImageBitmap`, and immediately `close()` full-res `Image` + temporary `Surface` in `finally`!
   - Key `bannerBitmapCache` & `inflightImages` by **`(url, sizeBucketPx)`** (`sizeBucketPx` rounded up to 256px step).
   - **Cancellation-Safe `inflightImages`:** Run shared image fetches inside a dedicated `SupervisorJob` coroutine scope owned by `WebMediaBridge` (NEVER a caller's `LaunchedEffect` scope, so cancelling a hover prefetch never cancels an active banner load!), removing `inflightImages[key]` in `invokeOnCompletion` only if `inflightImages[key] === deferred`.
   - **RAM-Aware Eviction Protection:** Cap LRU dynamically by `deviceMemory` (`4` for `<= 4GB`/mobile, `6` for `<= 8GB`, `8` for `> 8GB`), explicitly excluding BOTH `displayedBanner.url` AND any active 520ms Crossfade outgoing URL!
2. **Hardened Browser Cache Storage (`minkoi-assets-v2`) + Invalidated 64-Entry Lyrics LRU:**
   - Guard `typeof window.caches !== 'undefined'`; on boot, purge obsolete `minkoi-assets-*` caches (keeping `minkoi-assets-v2`).
   - Cache-first for fonts, avatars, wallpapers; **network-first with cache fallback** for lyrics JSONs.
   - **Zero Body-Already-Used Bug & Zero Cache Poisoning:** Read `bytes`/`text` first, validate `res.status === 200 && res.type !== 'opaque'`, reject `text/html` SPA fallback responses, verify magic bytes (`0x00010000`/`OTTO`/`wOF2` for fonts; WebP/PNG/JPEG headers for images; valid JSON for lyrics), and **THEN construct `new Response(bytesOrText, { status: 200, headers: { 'Content-Type': ct } })` for `cache.put(url, syntheticResponse)`**! Swallow ALL Cache API / `QuotaExceededError` / Firefox Private Browsing `SecurityError` rejections via `.catch(() => {})` — **ZERO console errors!** Prune cached wallpaper entries when exceeding 24 entries.
   - **64-Entry In-Memory Lyrics LRU (`StudioRoot`):** Invalidate `track.id` entry immediately on `onApplyLyricsDraft` and `onRestoreDefaultLyrics`, and **never cache** transient network-error `Unavailable` fallback documents!
3. **Connection-Gated Smart Prefetching:**
   - Gate on `!saveData && effectiveType !in ['slow-2g', '2g', '3g']`:
     - **Next-Track Audio Prefetch (`>85%` progress):** Reuse one `<link id="minkoi-next-prefetch" rel="prefetch" as="fetch">` element (matching `js/music.js:424`; skipped when offline or missing valid audio URL).
     - **Idle Neighbor & Hover Banner Warmup:** 1.25s after persona settle, warm next persona's wallpaper; warm on persona card `pointerEnter` / `pointerDown`.

---

## 7. Pillar 5 — 100% MINKOI 5.5 Feature Parity Restoration (Every Gap Resolved)

### 7.1 Playback, Persona Coupling & Exact Legacy 5.5 Persistence Migration
1. **Non-Interrupting Persona ↔ Category Filter Coupling & `navList` Semantics:**
   - Interactively equipping a Waifu persona switches `activeFilter` to that persona **WITHOUT interrupting current playback**.
   - Clicking a category tab in `LiquidCategoryNavBar` filters the queue **WITHOUT interrupting current playback**.
   - When pressing Next/Prev while `currentTrack` is NOT inside a persona-specific `activeFilter`, fall back cleanly to `MinkoiCatalog.displayPlaylist` (matching `js/music.js:722-732`) rather than blindly jumping to index 0!
   - Boot persona restore from `minkoi_persona_index` restores `currentPersona` **WITHOUT clobbering** saved `minkoi_player_filter` (`js/music.js:1000-1002`), and boot restores `currentTrack` from `MinkoiCatalog.tracks.getOrNull(savedTrackIdx)`!
2. **Exact Legacy 5.5 `localStorage` Persistence & Migration (`StudioRoot.kt`):**
   - `minkoi_persona_index`: 0-based index into `MinkoiCatalog.personas`.
   - `minkoi_player_volume`: 0–100 integer; **never overwrite with `0` while muted** (`js/music.js:790-792`).
   - `minkoi_player_track_idx`: **0-based index into `MinkoiCatalog.tracks`** (matching `js/music.js:436-440`).
   - `minkoi_interaction_sounds` (`"on"/"off"`, default **OFF** if neither new nor legacy key exists) ↔ `minkoi_sfx`.
   - `minkoi_haptic_feedback` (`"on"/"off"`, capability-gated via `navigator.vibrate`) ↔ `minkoi_haptic`.
   - `minkoi_lyrics_offsets_v2`: parse legacy JSON object looking up composite key `"v2::${track.id}::${track.version}::${track.filePath}"` first, then `"${track.id}"`.
   - `minkoi_lyrics_custom_v2`: parse legacy JSON object looking up composite key `"v2::${track.id}::${track.version}::${track.filePath}"` first, then `"${track.id}"`, extracting `rawText` from `{ schemaVersion, trackId, rawText, format, updatedAt }` (or string). **Distinguish `null` (absent -> migrate from legacy) vs `""` (explicitly reset to default -> do NOT resurrect legacy!).**
3. **Browser, OS & Audio Resilience Parity:**
   - `prefers-color-scheme: light` initial fallback when no saved theme exists.
   - Dynamic `<meta name="theme-color">` update on dark/light + persona accent change.
   - Dynamic `document.title = "▶ ${track.name} · MinKoi"` while playing, restoring `"MINKOI — Personal Waifu Music Archive"` when paused.
   - MediaSession `seekbackward` (`-10s`) and `seekforward` (`+10s`) handlers.
   - Dynamic share/copy URL using `window.location.href` (falling back to `PROFILE_PUBLIC_URL` on `file://`, `127.0.0.1`, `localhost`, or `[::1]`).
   - **WebKit Repeat-One EOS Fix:** Expose explicit `restartForRepeatOne()` / `cancelPendingRepeatSeek()` on `MinkoiMediaBridge` — seek to `0`, immediately check `!audio.seeking` before attaching `'seeked'` + `150ms` timer (`js/music.js:1127`), and cancel pending repeat-seek timer on `pause()`, `loadTrack()`, and `StudioRoot.cycleRepeat()`!
   - Keyboard `ArrowLeft`/`ArrowRight` ±5s shows `"-5s"` / `"+5s"` toast.
   - **Race-Free Audio Error Alert + Auto-Retry:** Guard `<audio>` `'error'` listener with a monotonic `loadGeneration` counter AND non-empty `audio.getAttribute('src')` (so async errors from `removeAttribute('src')` never misfire!), auto-retry once with unencoded raw URL ONLY if `rawUrl != encodedUrl` (using Kotlin-tracked intended `autoPlay`), and on persistent failure show inline `#audio-alert` banner with error code + **`Thử lại`** and **`Bài khác`** buttons (auto-clearing on `'canplay'`).
   - **Device-Agnostic Background-Playback Notice (Zero Brand Names!):** Replace `IqooNoticeBanner` copy (`MinkoiSharedWidgets.kt:518`) AND dismiss toast (`StudioRoot.kt:1516`) with generic text: `"Nếu nhạc bị ngắt khi khóa màn hình, hãy tắt giới hạn pin nền cho trình duyệt."` / `"Đã đóng hướng dẫn phát nhạc nền"` (preserving legacy `minkoi_iqoo_dismissed` / `minkoi_hide_iqoo_tip` storage keys silently!).

### 7.2 Audio Visualizer, Avatar, Header & Shell Parity
4. **4-Mode Visualizer Exact Parity (`Aurora Crown`, `Spectral Halo`, `Manga Soundwave`, `Kinetic Orbit`):** Pre-compression `vizReactivity` + timestamped 16-slot `store.delayed(bandIdx, delaySec)` wave propagation into `positions` & `crownTgt` + no post-compression double-scaling.
5. **Soundstage Breath Specular Filament & Caption Suffix:** Audio-reactive top specular glow filament on `TrackMetaStage` + `#soundstage-caption` audio state suffix driven by `AudioReactivityStore.audioStatus` (`"· CHỜ ÂM THANH"` / `"· ĐANG TẢI"`).
6. **Per-Persona Chibi Optical Scale + Desktop-Only Hover Lift + `"MK"` Monogram:**
   - Exact legacy optical scale per persona (`sakuramiku`: `182.dp / -8.dp`, `nakanomiku`: `167.dp / -6.dp`, `hinako`/`kaoruko`: `150.dp / 0.dp`, others: `148.dp / 2.dp`, scaled cleanly on Mobile).
   - Desktop hover lift (`PointerType.Mouse` ONLY — ignore `PointerType.Touch`!) on Avatar (`scale 1.06f, translateY -4.dp`) and Vinyl chibi (`scale 1.12f, translateY -6.dp`).
   - Crisp `"MK"` monogram badge inside Avatar stage while `avatarBitmap == null`.
7. **Header, Play Hero, Seekbar & Mobile/Desktop Parity:**
   - Keep `DesktopHeader` in-flow (`position: relative`, matching legacy `css/style-card.css:78`) with `.is-scrolled` border & elevation shadow sharpening when `scrollState.value > 12`.
   - Play Hero subtle alive pulse rim while `isPlaying` (draw-scope animated, parked on pause/Zen/reduced-motion).
   - Global track counter (`globalIdx / 34`) matching 5.5; `TrackMetaStage` shows `${track.artist} · ${track.versionLabel}` + compact-disc icon + subtle `.is-dim` strictly when **`activeFilter != "all" && activeFilter != trackOwner.key`** (matching `js/music.js:400`!).
   - **`LiquidSlider` Seekbar Keyboard Accessibility & Scrub/Hover Time Fade:** Track `isSliderFocused` cleanly so global `keydown` defers ONLY unshifted `ArrowLeft`/`ArrowRight`/`Home`/`End` (NEVER deadlocking `Space`/`Z`/`M`/`J`/`K`/`1-8` or `Shift+Arrow`!); fade `.time-display` to `0.18f` alpha via `PlaybackClockState.isScrubbingOrHovering` during BOTH scrubbing AND Desktop seekbar hover so `#seek-tip` never overlaps timestamps!
   - **Mobile Shell Parity (360–390dp Overflow-Safe!):** Enable 1Hz Live Clock ticker on Mobile too (when `!isZenMode && !isDocumentHidden()`); in `MobileHeader`'s left sub-row render `· HH:MM:SS` as a **separate non-shrinking sibling `Text`** beside the ellipsizable status label (so long Discord presence labels never clip off the clock!) + compact Zen button; add external `↗` arrows on Mobile social buttons; set `enableWindowDim = false` on Mobile **Visualizer** bottom sheet!
   - Haptic capability detection (`mediaBridge.isHapticSupported()`): disable toggle and display `"Không hỗ trợ"` badge when `navigator.vibrate` is unavailable.
   - Desktop Playlist Search: auto-focus ONLY on fine-pointer non-touch devices (`!isCoarsePointer && maxTouchPoints == 0`); first `Escape` clears non-empty `playlistSearchQuery` before second `Escape` closes the popover!

### 7.3 Lyrics V2 & Zen Mode Full Parity
8. **Zero-404 Repository Fetch Gate (`SOURCE_TRACK_IDS`):**
   - Only fetch `js/lyrics/data/track-${track.id}.json` when `track.id in MinkoiCatalog.lyricsSourceTrackIds` (exact 27 tracks with JSON files: `1..6, 12, 13, 16..34`). Instrumental/missing tracks (`7..11, 14, 15`) resolve directly to curated `Instrumental` / `Unavailable` fallback documents with **ZERO HTTP 404 network requests**!
   - Track 14 inside `LyricsEditorSubView` keeps the explicit `"Xem transcript chưa xác minh bản audio"` button fetching `track-14.json` into the textarea while preserving the instrumental playback guard.
   - `"Đối chiếu dữ liệu cũ"` in `LyricsEditorSubView` loads the repository baseline into the textarea with status `"Đang xem bản gốc để đối chiếu; chỉ thay đổi khi bấm Áp dụng."` (or `"Bài này chưa có dữ liệu gốc để đối chiếu."` without firing any 404 fetch).
9. **60fps Draw-Phase Multi-Line Geometric Sub-Word Karaoke Sweep (`onTextLayout` + `clipPath`):**
   - Measure line/token bounding boxes ONCE in `onTextLayout` (clamping all character offsets safely to `0 until text.length` so empty/whitespace tokens never crash `MultiParagraph.getBoundingBox`!), then read `PlaybackClockState.livePlaybackMs` strictly in the draw phase (`drawWithContent` / `Canvas`) building a reusable per-line union `Path` (`clipPath`) to sweep active tokens smoothly left-to-right across wrapped lines — keeping unclipped dark grounding shadow on the stroke pass so neon halos are NEVER hard-sliced mid-character! **ZERO 60Hz recomposition & ZERO 60Hz Skia paragraph re-shaping!**
10. **Lyrics Panel & Zen Mode Complete Parity:**
    - 3-mode cycler (`Floating` → `Karaoke` → `Full`): in `Floating` mode, keep the full list scrollable (never breaking `Tap to Sync` or manual seek!) while spotlighting active + `±1` lines (falling back cleanly to first 3 / upcoming lines when `activeLineIndex == -1`, and full opacity when `isTapSyncMode` / user-scrolled / `Plain` lyrics!).
    - 4-tier distance opacity (`active 1.0`, `±1 0.76`, `±2 0.58`, `distant 0.40`, overlapping duet `0.88`) + `3dp` left accent bar + `+2dp` active nudge.
    - Auto-resume auto-scroll cleanly after `3,200ms` of scroll idle.
    - **UI-Only Instrumental Interludes (Pure `doc.lines` + Mapped `LazyColumn` Index + Leaf Draw-Phase Progress!):** Compute `longGaps` (`>= 14s`) on `LyricsDiagnosticsResult` and render as UI-only divider rows (skipping if adjacent line is already natively `isInterlude == true` like `track-32.json:23`!). Map `activeLineIndex -> presentationRowIndex` before `LazyColumn.animateScrollToItem`! Render interlude progress bar (`>= 6s` gaps) inside a leaf `Canvas` reading `PlaybackClockState.livePlaybackMs` (0Hz list recomposition!).
    - Raise offset clamp to **`[-15f, +15f]s`** across ALL 4 sites (`StudioRoot.kt:786, 1271, 1313` + `LyricsEngine.kt:582`) and update existing tests!
    - `Alt+Click` instant Tap-to-Sync via `PointerEvent.keyboardModifiers.isAltPressed` (preserving `LazyColumn` scrolling, with `window.blur` reset guard).
    - Auto-select `.elrc` filename extension when exporting word/syllable-synced docs (`.lrc` otherwise).
    - Add `spotifyUrl` metadata to `MinkoiCatalog` tracks and show `"Spotify Metadata Ref"` button (`MinkoiIcons.Spotify`) on unavailable tracks.
    - Zen Mode non-timed / instrumental / plain / empty-layer fallback ink text (`"Bản không lời"`, `"Lời chưa có thời gian · xem toàn bài trong Lyrics"`, `"Chưa có lời cho bài này"`, `"Tầng lời đã chọn chưa có nội dung"` + track title) so Zen Mode never displays blank!
    - Zen subtle cinematic wallpaper drift (`24s` desktop / `32s` mobile gentle slow pan+scale in `graphicsLayer`, halted on `prefers-reduced-motion` or hidden tab).

---

## 8. File Map & Module Boundaries

- **New pure leaf / domain modules:**
  - `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/text/ScriptText.kt` — Pure leaf per-script `buildMinkoiScriptText` & `ScriptText` (zero `coui`/`liquid`/`miuix` imports).
  - `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/perf/PerfTierEngine.kt` — Hardware capability profile, `PerfMode` (`Auto`/`High`/`Smooth`), `PerfTierConfig`, 60Hz/high-Hz monotonic anti-ping-pong hysteresis controller (zero hardware strings in UI labels).
  - `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/ui/zen/ZenLyricTheme.kt` — Pure Kotlin WCAG 10th-percentile wallpaper contrast scorer + 8 presets + custom color + `Unified`/`Layered` harmony + 100% opaque sung/unsung sweep pairs.
  - `minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/coui/CouiBlurredBackdropExpect.kt` & `wasmJsMain/.../coui/CouiBlurredBackdropActual.kt` — Pre-baked offscreen Skia blurred+blended wallpaper cache (`CLAMP`, `0.35×` raster surface) + `40×14` Skia Zen contrast crop sampler.
- **Updated core modules:**
  - `wasmJsMain/resources/fonts/` — `BeVietnamPro-{400..800}.ttf`, subsetted `ZenMaruGothic-{500,700}.ttf` (`<= 1.5 MB`), `JetBrainsMonoNL-{500,600,700}.ttf`, existing 3 FA TTFs (+ automated per-script `cmap` audit script).
  - `wasmJsMain/resources/index.html` — Multi-weight `@font-face` for Be Vietnam Pro, JetBrains Mono, Zen Maru Gothic + `<meta name="theme-color">`.
  - `commonMain/.../data/MinkoiCatalog.kt`, `LyricsEngine.kt` — `lyricsSourceTrackIds` (27 exact IDs), `spotifyUrl`, `longGaps` on `LyricsDiagnosticsResult`, `activeInterlude`, overlapping duet lines, `[-15f, +15f]` offset range, `.elrc` extension helper.
  - `commonMain/.../bridge/PlatformMediaBridge.kt` & `wasmJsMain/.../bridge/WebMediaBridge.kt` — Packed 116-float JS FFT extraction feeding single Kotlin `AudioReactivityEngine` + `AudioReactivityStore` (`vizReactivity`, timestamped 16-slot `delayed(bandIdx, delaySec)`, `audioStatus`); hardened Cache Storage (`minkoi-assets-v2`, synthetic validated `Response` puts, obsolete cache purge); in-Skia viewport-capped image downscaling + `SupervisorJob`-owned `inflightImages`; 2-stage progressive font loader + in-session retry; `loadGeneration`-guarded `<audio>` error auto-retry; `restartForRepeatOne()`/`cancelPendingRepeatSeek()`; `document.title`, `theme-color`, `prefers-color-scheme`, `prefers-reduced-motion`, `isHapticSupported`, `window.location.href`, MediaSession `seekbackward`/`seekforward`, async Snapshot PNG with multi-weight font load & callback, safe `loseContext()` hardware probe, `<link id="minkoi-next-prefetch" rel="prefetch" as="fetch">`.
  - `commonMain/.../coui/CouiMaterialBlur.kt`, `CouiTheme.kt` — Calibrated translucent COUI 17 tokens + `zenHint` style + keyed sheen/crest brush cache + `ModifierNodeElement` squircle-clipped `Smooth` pre-baked wallpaper crop rendering.
  - `commonMain/.../liquid/LiquidSlider.kt`, `LiquidCategoryNav.kt` — Zero-FBO resting slider thumbs preserving live `layerBlock` & full resting bounce, gated `trackBackdrop`, vertical backdrop axis fix, keyboard focus semantics, pure `liquid/` `preferLightRestingGlass` nav budget with unconditionally mounted pill + gated `Offscreen` FBO, `dev.minkoi.app.text.ScriptText`.
  - `commonMain/.../effects/` — Cached particle sprite atlas (`AdaptiveParticlesLayer`), cached vinyl & 24-step visualizer brushes, per-persona chibi optical scale + PC-only hover lift + `"MK"` monogram + caption suffix + removed double-reactivity multiplier + stable-slot `FluidBackgroundShaderLayer` (no early return above `remember`/`DisposableEffect`).
  - `commonMain/.../ui/shared/`, `ui/zen/`, `ui/desktop/`, `ui/mobile/`, `ui/StudioRoot.kt` — `PlaybackClockState` leaf isolation, `MinkoiIcons.FaceSmile`/`Spotify`, generic background-playback notice & toast, audio error alert, soundstage breath filament, borderless Zen color palette (`isZenPaletteOpen` safe dismiss/reset) + 60fps `clipPath` draw-phase sweep + fallback ink text + Zen drift, 3-mode scrollable `Floating/Karaoke/Full` lyrics + mapped-index UI-only `Nhạc dạo` rows + 4-tier opacity + 3.2s auto-resume + `Alt+Click` + `"Đối chiếu dữ liệu cũ"` + `"Spotify Metadata Ref"`, Mobile header non-shrinking clock + Zen button + `enableWindowDim = false` Visualizer sheet + social `↗` arrows, Desktop `.is-scrolled` header + `Hiệu năng` in `More` + Haptic `"Không hỗ trợ"` + fine-pointer Playlist search auto-focus & Escape clear-first, full 5.5 persistence + exact legacy key migration + non-interrupting Persona↔Filter coupling & `displayPlaylist` nav fallback.

---

## 9. Verification & Acceptance Criteria

1. **Automated Unit & Wasm Karma Tests (`:composeApp:wasmJsBrowserTest`):**
   - All existing 49 tests updated cleanly (including `±15f` offset range) PLUS new comprehensive tests:
     - `PerfTierEngineTest`: 60Hz `19.2ms/30ms` promotion & `26ms/42ms` demotion, monotonic high-Hz latch (`10.5ms/16ms` vs `14ms/24ms`), legacy-GPU `Smooth` ceiling lock, 2-demotion session anti-ping-pong lock, bounded idle probe count, zero hardware names in UI labels.
     - `ZenLyricThemeTest`: WCAG 10th-percentile bright vs dark wallpaper scoring, outline width scaling by `stdDev`, all 8 presets + custom luminance clamping, `Unified` vs `Layered` harmony, 100% opaque unsung/sung pairs.
     - `ScriptTextAndFontTest`: `buildMinkoiScriptText` leading/trailing fullwidth JP punctuation (`「」`, `？`, `〜`), Cyrillic, `♪`, VI/EN segmentation + Python per-script `cmap` audit verifying **0 missing glyphs** across all UI strings, `MinkoiCatalog.kt`, and all 28 `track-*.json` files.
     - `ParityBehaviorTest`: non-interrupting Persona↔Filter coupling + `displayPlaylist` fallback, exact legacy `localStorage` key migration (`v2::id::version::file` custom objects & offsets, `null` vs `""` reset guard, `MinkoiCatalog.tracks` 0-based `track_idx`, mute volume guard), `SOURCE_TRACK_IDS` zero-404 guard, UI-only `longGaps` (`>= 14s`) + `activeLineIndex -> presentationRowIndex` mapping leaving `doc.lines` pure, `[-15f, +15f]` offset clamp, `.elrc` export format, Kotlin `AudioReactivityEngine` pre-compression `vizReactivity` + `AudioReactivityStore` timestamped 16-slot `delayed(bandIdx, delaySec)`.
2. **Real Browser Edge D3D11 Visual, Parity & Perf Benchmark Audit (BOTH `Mượt` & Manual `Cao`!):**
   - Measure `rAF` idle / playing / Zen frame times on the exact same 2011 Intel HD 3000 (`D3D11`) machine in auto-detected `Mượt` mode and verify **dramatic improvement** vs the `116ms / 132ms / 83ms` baseline while keeping fluid shader, particles, translucent COUI glass, elastic liquid controls, visualizer, and Zen drift visibly active; **ALSO explicitly switch `Hiệu năng` to `Cao`** and inspect screenshots/switching to guarantee zero `High`-tier regressions or SKSL recompile stalls!
   - Automated grep across UI packages (`minkoi-cmp/composeApp/src/commonMain/kotlin/dev/minkoi/app/ui/` + `coui/` + `liquid/` + `miuix/` + `effects/`) confirming **0 user-visible device/brand/GPU names** (`iQOO`, `HD 3000`, `Intel`, `NVIDIA`, `Adreno`, `Mali`, etc.).
   - Visually inspect screenshots across Desktop (`1440×900` Dark & Light) and Mobile (`390×844 @ 2x` Dark & Light):
     - Luminous translucent COUI 17 glass on Card, Header, Popovers, and Zen Hint Pill (verifying crisp squircle clipping + Light & Dark text contrast),
     - Soft `Be Vietnam Pro` + subsetted `Zen Maru Gothic` + `JetBrains Mono NL` typography with 0 dropped Vietnamese accents & 0 tofu boxes (including Alya's Cyrillic quote & Track 32 `♪~`),
     - Zen Mode lyrics over bright & dark wallpapers across `Tự động`, `Neon Cyan`, `Neon Sakura`, `Phân tầng dịu`, and non-timed instrumental fallback (confirming opaque legible strokes & ZERO blur box!),
     - Generic background-playback notice + `⋮ More` `Hiệu năng` (`Tự động / Cao / Mượt`), Mobile Visualizer sheet unobstructed Avatar (`enableWindowDim = false`), Mobile Header non-shrinking Clock + Zen button, Lyrics `Floating` mode + `Nhạc dạo` rows, and **0 console errors / 0 page errors / 0 HTTP 404s** (including switching directly to instrumental tracks 7–11 & 15)!
