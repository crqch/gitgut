<img src="assets/icon.svg" width="72" height="72" alt="Gitgut icon">

# Gitgut

**GitHub contribution stats on your Android home screen.** Two small, polished widgets built with Kotlin, Jetpack Compose + Material 3, and Jetpack Glance: a tightly packed contribution graph and a big, auto-fitting number.

No accounts. No tokens. No ads or analytics. Public GitHub data only.

| App | Configuration | Custom colors |
| --- | --- | --- |
| ![Home screen](docs/screenshots/home.png) | ![Graph widget configuration](docs/screenshots/config-graph.png) | ![Custom colors](docs/screenshots/config-custom.png) |

| Fonts & elements | Number widget configuration | Widget showcase |
| --- | --- | --- |
| ![Fonts and elements](docs/screenshots/config-fonts.png) | ![Number widget configuration](docs/screenshots/config-number.png) | ![Widget showcase](docs/screenshots/widget-showcase.png) |

Actual Glance `RemoteViews` renders (captured from Robolectric native graphics in `GlanceWidgetRenderTest`):

| 4×1 graph (default) | 4×2 graph + month labels | Empty / offline state | 2×2 number |
| --- | --- | --- | --- |
| ![4x1 graph](docs/screenshots/widget-graph-4x1.png) | ![4x2 graph](docs/screenshots/widget-graph-4x2.png) | ![Empty state](docs/screenshots/widget-graph-empty.png) | ![Number widget](docs/screenshots/widget-number-2x2.png) |

### Promo images

| Feature graphic (1024 × 500) | Social preview (1280 × 640) |
| --- | --- |
| ![Feature graphic](docs/promo/feature-graphic.png) | ![Social preview](docs/promo/social-preview.png) |

| Promo 1 · Graph | Promo 2 · Number | Promo 3 · Customize |
| --- | --- | --- |
| ![Promo graph](docs/promo/promo-1-graph.png) | ![Promo number](docs/promo/promo-2-number.png) | ![Promo customize](docs/promo/promo-3-customize.png) |

---

## Features

### Widget 1 — Contribution graph
- **7 rows × 53 week columns** of uniform cells with uniform gaps, most recent week on the right — GitHub's rolling last-12-months window, not a calendar year.
- **Fills the whole widget with square cells:** cells are always square. The default 4×1 keeps all 53 week columns; when a widget is resized taller, the grid keeps filling the height by shrinking its width — showing fewer, most-recent week columns instead of stretching cells into tall bars or leaving dead space. Partial first/last weeks become empty cells and nothing clips, scrolls, or overflows. Resizing recomputes everything.
- **Compact adaptive header:** circular avatar (optional), exact `{name}'s contributions` title, and locale-formatted rolling-year total. Header height and font sizes shrink/grow with the widget; the title ellipsizes instead of pushing the total out.
- **Multiple users per widget:** new widgets start with **no prefilled usernames**; add up to 8 public usernames. Calendars are merged by summing daily counts, the total is the sum across users, and levels are recomputed from the merged daily counts. The first user is primary; the title uses the primary username or an editable custom label (`alice + bob` → `alice + bob's contributions`).
- **Sizes:** default 4×1 (the gc-like tightly packed look), resizable from 4×1 up to 4×5+. Every widget instance has its own settings.

### Widget 2 — Number only
- Same users, fonts, colors, and themes, but shows only the rolling-year total as a large, bold, **optically centred** number that auto-scales to fit any widget size.
- Optional tiny `contributions` caption.
- Works from **1×1 to 2×2** and beyond, fully resizable.

### Customization (per widget, with live preview)
- **Themes:** GitHub Light, GitHub Dark, GitHub Dark Dimmed, GitHub Dark High Contrast, **Material You** (Android 12+, follows system light/dark and the system accent/neutral palette), and **Custom** with color pickers for background, empty cell, levels 1–4, text, and accent.
- **Background:** AMOLED black (`#000000`), transparent background, and an adjustable opacity slider.
- **Fonts (bundled offline, SIL OFL 1.1):** Plus Jakarta Sans, Inter Tight, Inter, DM Sans, Manrope, JetBrains Mono, IBM Plex Mono, Space Mono, Fira Code. Each ships Regular + Bold subset to Latin glyphs (18 files, ~650 KB total) with previews in the picker and full license notices in-app (`assets/licenses/`).
- **Elements:** avatar, title, total, caption (number widget), optional month labels (off by default), editable title label.
- **Shape:** corner radius (0–32 dp) and padding (0–24 dp).
- **Live preview:** the configuration screen renders the widget with the *same* layout calculator, grid bitmap renderer, fonts, pixel sizes, and colors as the real Glance widget, pinned above the settings while you edit.
- **Refresh interval:** 1h / 3h / 6h (default) / 12h / 24h per widget.

### Data & reliability
- Fetches `https://github.com/users/{username}/contributions` and parses both current table markup (`td.ContributionCalendar-day` + `<tool-tip for=…>`) and legacy SVG `<rect data-count>` markup.
- Fetches avatars from `https://github.com/{username}.png?size=128`, centre-crops and caches them as 128×128 PNGs.
- Caches parsed calendars, avatars, and last-refresh status on disk.
- **Offline-first:** widgets always render from disk; a network error never blanks a widget. With no cache yet, both widgets show a friendly message instead of a fake zero.
- Handles 404/invalid usernames, rate limits (stops a multi-user refresh early and backs off), network failures, and GitHub markup changes (parse failure keeps cached data and reports the issue).
- **Refresh:** WorkManager periodic work per widget (network-constrained), immediate one-time refresh on widget tap and on save, midnight alarm + `DATE_CHANGED` / `TIME_SET` / `TIMEZONE_CHANGED` / `BOOT_COMPLETED` / `MY_PACKAGE_REPLACED` broadcasts, and a runtime configuration-change receiver for dark-mode/Material You changes.
- Tapping either widget enqueues an immediate refresh; cached data stays visible while it runs.

### App & configuration
- Compose Material 3 home screen explains setup, shows an interactive demo (graph/number toggle + light/dark toggle) using deterministic synthetic data for `@octocat`, and pins widgets with `AppWidgetManager.requestPinAppWidget`. A success callback opens the configuration screen right after pinning (the launcher does not do this for pin requests), and the app lists every live widget — including unconfigured ones with a **Configure** shortcut — with **Edit** for configured widgets.
- Material 3 configuration screen with theme tiles, custom HSV color picker (saturation/value pad, hue bar, hex input, theme swatches), horizontal font picker with live font previews, switches/sliders, and a pinned live preview.
- Per-widget settings are stored in `SharedPreferences` as versioned JSON under `widget_<appWidgetId>`; saving updates the widget immediately.
- Removing a widget deletes its settings, cancels its WorkManager jobs, removes its generated bitmaps, prunes caches for users no longer used by any widget, and cancels the midnight alarm when the last widget is removed.

---

## Architecture

```
app/src/main/java/com/crqch/gitgut/
├── GitgutApp.kt                 Application: configuration-change receiver → widget refresh
├── config/
│   ├── ColorSet.kt              Hex colors, theme presets, alpha helpers
│   ├── ThemeResolver.kt         Presets / Material You dynamic scheme / custom / AMOLED / opacity
│   ├── WidgetConfig.kt          @Serializable per-widget config, codec + sanitizer
│   ├── WidgetConfigStore.kt     SharedPreferences keyed by appWidgetId
│   ├── WidgetFont.kt            Nine bundled fonts (Compose FontFamily + RemoteViews layout + license)
│   └── ...
├── data/
│   ├── ContributionModels.kt    ContributionDay / Calendar / errors
│   ├── ContributionHtmlParser.kt Table + legacy SVG parser, entity decoding, strict failure on markup change
│   ├── ContributionMath.kt      Merge, quartile levels, 53-week grid, locale totals, title/possessive, username rules
│   ├── CalendarCache.kt         Parsed calendar JSON files (atomic writes)
│   ├── AvatarStore.kt           128×128 PNG avatar cache + circular crop
│   ├── StatusStore.kt           Last refresh outcome per user
│   ├── GitHubClient.kt          HttpURLConnection client (public HTML + avatar only)
│   ├── ContributionRepository.kt Refresh orchestration, fallback, pruning
│   └── DemoData.kt              Offline synthetic demo calendar (octocat, dates ending today)
├── widget/
│   ├── GridGeometry / WidgetLayout.kt  Pure pixel geometry + adaptive header/number layout math
│   ├── AndroidTextMeasurer.kt   Paint-based measurement with the chosen bundled font
│   ├── GridBitmapRenderer.kt    Grid + month labels + messages drawn to PNG; fallback avatar
│   ├── WidgetBitmapStore.kt     Atomic PNG storage + read-only ContentProvider for launcher images
│   ├── WidgetRenderData.kt      Everything needed to draw a widget
│   ├── WidgetDataLoader.kt      Cache-only loader (never touches the network)
│   ├── WidgetContent.kt         Glance composables: Box/Row/Column/Image + AndroidRemoteViews text
│   ├── ContributionGraphWidget.kt / NumberWidget.kt  GlanceAppWidget + receivers (SizeMode.Exact)
│   ├── RefreshWorker.kt         RefreshWorker + MaintenanceWorker
│   ├── WidgetRefreshScheduler.kt  WorkManager + midnight alarm + widget updates
│   ├── WidgetSystemReceiver.kt  Boot/date/time/timezone broadcasts + WidgetCleanup
│   ├── MidnightAlarmScheduler.kt
│   └── WidgetEvents.kt          In-process StateFlow tick so live Glance sessions reload
└── ui/
    ├── theme/Theme.kt           Material 3 app theme (dynamic colors on Android 12+)
    ├── widgetpreview/WidgetPreview.kt  Shared true-to-widget Compose preview canvas
    ├── components/              HSV color picker dialog, font license dialog
    ├── config/                  Config Activity, ViewModel, Material 3 screen
    └── home/HomeScreen.kt       MainActivity + home screen
```

### Data flow

```
GitHub (public HTML + avatar)
        │  HttpURLConnection on Dispatchers.IO
        ▼
ContributionRepository ──► CalendarCache (JSON) / AvatarStore (PNG) / StatusStore
        │                                   │
        │ WorkManager: RefreshWorker        │ disk only, never network
        ▼                                   ▼
WidgetEvents.tick ──► Glance session ──► WidgetDataLoader ──► WidgetRenderData
                                                                │
                    ┌───────────────────────────────────────────┴──────────────────┐
                    ▼                                                              ▼
        GraphWidgetContent (Glance)                                    NumberWidgetContent (Glance)
        ├─ header Row: Image(avatar) + AndroidRemoteViews title/total  ├─ auto-fit bold number
        ├─ Image(content://…/widget_<id>_<w>x<h>.png) for grid         └─ optional caption
        └─ optional message bitmap when no cache
```

### Rendering decisions

- **Glance for structure, `AndroidRemoteViews` for text.** Glance 1.2's `Text` can only use system font families, so each of the nine bundled fonts has a one-TextView RemoteViews layout (`widget_text_<font>.xml`) using `android:fontFamily="@font/…"`. Glance composes the widget (background, rounded corners, padding, row/column layout, images, click action, semantics) and embeds those TextViews at exact pixel sizes computed by shared layout math. This keeps fonts truly bundled and offline on every API 26+ device.
- **Grid as a PNG served by ContentProvider.** A 4×5 grid bitmap can exceed the ~1 MB RemoteViews binder limit if passed via `setImageViewBitmap`. Instead the grid (and month labels/messages) is drawn to `filesDir/widgets/widget_<id>_<w>x<h>.png` and referenced with `ImageProvider(contentUri)`; a tiny read-only provider serves only filenames matching `widget_\d+_\d+x\d+\.png`. This avoids binder crashes, keeps memory low (bitmap is compressed and recycled right after saving), and lets the launcher decode asynchronously.
- **Same renderer for preview and widget.** `WidgetPreview.kt` uses `WidgetLayoutCalculator`, `GridBitmapRenderer`, the same font resources and the same pixel font sizes as `WidgetContent.kt`; only the text drawing layer differs (Compose text vs RemoteViews TextViews). The grid image itself is byte-for-byte the same renderer output.
- **Pixel geometry.** `GridGeometryCalculator` always uses square cells with uniform gaps (gap ≈ 22% of the cell, tight and gc-like) and never overflows. It first tests all 53 week columns: if square cells fill at least 70% of both dimensions (the default 4×1 is close to the grid's natural 53:7 aspect ratio), the full rolling year stays visible. On taller resizes it searches the visible week-column count (1–53, always the most recent weeks) for the square-cell grid that fills the available rectangle most tightly in both width and height, centering the small integer-rounding remainder. Month labels follow the visible window. When the rectangle is too small for 1 px cells an empty geometry is returned.
- **Optical centring.** `NumberLayout` measures the digits' glyph bounds with the chosen bold typeface and computes the vertical shift needed to centre the ink rather than the font line box; both RemoteViews padding and the Compose preview apply the same shift.
- **Refresh lifecycle.** `RefreshWorker` (network-constrained) refreshes one widget or all; `MaintenanceWorker` updates all widgets from cache immediately (for midnight/boot/config changes) and then enqueues network refreshes. Glance sessions observe `WidgetEvents.tick` so a live session reloads without waiting for expiry. Periodic work uses unique names per widget (`refresh-widget-<id>`) with a 6 h default; removal cancels both periodic and one-time work.

### Title, merge, and parsing rules

- **Possessive:** ASCII apostrophe, `{label}'s contributions`. Names ending in `s` still take `'s` (`chris's contributions`). Labels already ending in `'s`, `’s`, `'`, or `’` are not doubled. Blank custom label → primary (first) username; empty user list → `GitHub's contributions`.
- **Merging:** counts are summed per date across calendars; a single calendar keeps GitHub's own parsed levels, while two or more calendars recompute levels from summed daily counts using rounded quartile thresholds (so max = 1 still yields level 1).
- **Rolling window:** the grid is anchored to the week containing the latest day in the data (or today if empty), showing the 53 weeks ending in that week. Missing days — including the empty slots of a partial first or last week — are drawn as level-0 cells. Total is the sum of all parsed days across users.
- **Parser resilience:** current `<td class="ContributionCalendar-day" data-date data-level id>` + `<tool-tip for=…>` markup and legacy `<rect data-count>` markup are supported. If cells or counts are missing, parsing throws and cached data is retained; the widget shows the cache and the config screen shows a clear message.
- **Number formatting:** totals use `NumberFormat.getIntegerInstance(Locale.getDefault())` (`2,924` in en-US, `2.924` in de-DE) in widgets, previews, and content descriptions.

### Accessibility & privacy

- Both widget roots expose a content description containing the formatted title and total (e.g. `octocat's contributions, 2,439 contributions`), plus empty-state text, missing-user notes, and demo markers where applicable.
- Preview canvases carry the same content description.
- No login, OAuth, tokens, analytics, ads, or third-party SDKs. Only `INTERNET`, `ACCESS_NETWORK_STATE`, and `RECEIVE_BOOT_COMPLETED` are declared (plus WorkManager/Glance library permissions). The image provider serves only generated public contribution-grid PNGs and rejects any other path.
- All network calls run on `Dispatchers.IO`; cache reads are local and synchronous. Avatars are decoded/centre-cropped to 128×128 (~64 KB in memory); widget grid bitmaps are recycled after PNG compression.

---

## Build

Requirements: JDK 17+ (built with JDK 21), Android SDK with platform **37.2** (Android 17 QPR2) and build-tools 37.0.0. `compileSdk = 37` with `compileSdkMinor = 2`, `targetSdk = 37`, `minSdk = 26`.

```bash
# Point Gradle at your Android SDK (local.properties is gitignored)
echo "sdk.dir=$HOME/Android/Sdk" > local.properties

./gradlew assembleDebug        # debug APK → app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest    # 74 JVM/Robolectric tests
./gradlew lintDebug            # Android lint (0 errors)
./gradlew assembleRelease      # R8-minified, resource-shrunk release APK
```

Toolchain: Gradle 9.9.4 (wrapper) · AGP 9.5.3 with built-in Kotlin · Kotlin 2.2.21 (Compose + serialization compiler plugins) · Compose BOM 2026.12.00 (Compose 1.13.1, Material 3 1.5.0) · Glance 1.2.0 · WorkManager 2.12.0 · kotlinx.serialization 1.9.0.

### Release signing

`assembleRelease` enables R8 minification and resource shrinking. Review builds are signed with the local Android debug keystore so the APK installs directly; replace `signingConfig` in `app/build.gradle.kts` with a private release keystore for distribution. R8 keep rules cover kotlinx.serialization models/serializers, WorkManager workers, Glance receivers, and manifest components. They also preserve WorkManager's generated Room database constructor (`WorkDatabase_Impl`) — which `androidx.startup` needs via reflection at app launch — and keep `ContributionGraphWidget` and `NumberWidget` as distinct named classes so Glance's class-name provider lookup never conflates them.

### Screenshots & tests

Screenshots are real Compose renders via Robolectric Native Graphics + Roborazzi (412 × 915 dp, xhdpi):

```bash
./gradlew :app:recordRoborazziDebug \
  --tests "com.crqch.gitgut.ui.ScreenshotTest" \
  --tests "com.crqch.gitgut.widget.GlanceWidgetRenderTest"
# PNGs land in app/build/outputs/roborazzi/
```

Test coverage (74 tests, all passing):

- **Parser:** current table markup, legacy SVG rects, entities/single-quoted attributes, count variants, duplicate dates, missing tooltips, markup change, empty page.
- **Math:** totals, multi-user merge and level recomputation, locale formatting, username validation, possessive/title edge cases, 53-week grid alignment, partial first/last weeks.
- **Geometry & layout:** 4×1 through 4×5, narrow/tall/compact shapes at densities 1–3×, square-cell fill of the widget (all 53 weeks on 4×1; fewer recent columns on taller resizes), uniform gaps, no overflow, month labels, tiny bounds, number auto-fit across 1×1–2×2 and 1–9 digit totals.
- **Config:** JSON round-trip, corrupt/unknown JSON, sanitization/clamping, hex colors, per-widget store isolation, theme resolution (presets, AMOLED, transparency, custom).
- **Data layer:** refresh success/failure with cache retention, 404/network/rate-limit/parse/invalid-username handling, avatar failure isolation, pruning, loader merge/empty/error states, ContentProvider PNG serving and path validation.
- **Widget lifecycle:** cleanup deletes only the removed widget's settings/work/files, prunes unused users, cancels the midnight alarm when the last widget is removed; periodic scheduling and next-midnight calculation.
- **Config ViewModel + Compose UI:** empty default user list, live preview updates for users/title/theme/font/colors/elements, validation errors, save persistence and WorkManager scheduling, cancel callback, and the widget-pin callback receiver opening the config activity with the new appWidgetId.
- **Real Glance render tests:** composes actual Glance `RemoteViews` and draws them through Robolectric native graphics for graph 4×1, graph 4×2 with month labels, number 2×2, and empty states; asserts title, total, grid, month-label, number, caption, and message pixels.

### Live data check

During development the real client was exercised against a live public GitHub profile (366 days, 53 week columns, avatar fetched and cached, 404 mapped for a nonexistent user). The committed test suite stays offline and deterministic; live network is not required to build or test.

---

## Notes & limits

- **Corner radius** uses Glance's `cornerRadius` modifier, which is applied through the system outline API on Android 12+ (the launcher clips the widget); on Android 8–11 launchers apply their own widget corner treatment.
- **Material You** is available on Android 12+; older devices fall back to GitHub Dark/Light for that theme option. In the app UI, Material 3 dynamic colors are used on Android 12+ with a GitHub-inspired fallback palette.
- **Grid fill on tall widgets:** a 53-column square grid is inherently wide (~7.5:1), so a tall widget cannot show all 53 columns as large squares without stretching cells or leaving dead space. Instead, cells always stay square: 4×1 keeps all 53 weeks, and taller resizes fill the height by showing fewer (most recent) week columns and shrinking the grid width. The header total always remains the full rolling-year total across all parsed days.
- **GitHub markup** is not a versioned API; the parser fails closed (keeps cache, reports the issue) if the page shape changes. `Accept-Language: en` is sent so tooltip counts remain parseable.
- **Fonts:** all nine families are licensed under the SIL Open Font License 1.1; full texts ship in `app/src/main/assets/licenses/` and are viewable in the app under **Font licenses**.

## Release 0.1.0

The repository is currently private while 0.1.0 is prepared for public release.

- GitHub release: [`v0.1.0`](https://github.com/crqch/gitgut/releases/tag/v0.1.0)
- APK asset: `gitgut-0.1.0-release.apk`
- Package: `com.crqch.gitgut` · versionName `0.1.0` · versionCode `3`
- Size: 2,776,823 bytes (2.78 MB) · SHA-256: `bfe01489a6997739c3932ea426c0ed33403e5f46bcf1c4e8e2eb01127d427720`
- R8-minified + resource-shrunk release build, APK Signature Scheme v2, signed with the local Android debug certificate (`852b7b25d065242be43d07ff495eee5db917969aebc8aba5d8fa770170c447d3`); minSdk 26, targetSdk 37, compileSdk 37.2. Replace the debug signing config with a private release keystore before store distribution.
- Not installed on physical hardware from this build environment; verified with `aapt2 dump badging`, `apksigner verify`, lint, 74 unit/Robolectric tests, and real Glance RemoteViews renders.

## Preparing for public release

- **Privacy:** Gitgut has no accounts, tokens, ads, analytics, or third-party SDKs; it fetches only public GitHub contribution HTML and public avatars, caches them locally, and sends no data anywhere else. See [Accessibility & privacy](#accessibility--privacy).
- **Promo assets:** `docs/promo/feature-graphic.png` (1024 × 500), `docs/promo/social-preview.png` (1280 × 640), and three 1080 × 1920 promo screenshots are ready for a GitHub social preview / store listing.
- **Repo metadata:** description and topics are configured on GitHub; the repository stays private until the public launch.
- **Before making the repository public:** replace the debug release signing config with a private keystore for any store upload and upload `docs/promo/social-preview.png` as the GitHub social preview image.

## License

Gitgut is free software licensed under the **GNU General Public License v3.0** (GPL-3.0). See [LICENSE](LICENSE) for the full license text.

The bundled font families are licensed separately under the SIL Open Font License 1.1; their notices ship in [`app/src/main/assets/licenses/`](app/src/main/assets/licenses/) and are viewable in the app under **Font licenses**.
