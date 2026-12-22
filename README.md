<p align="center">
  <img src="assets/icon.svg" width="80" height="80" alt="Gitgut icon">
</p>

<h1 align="center">Gitgut</h1>

<p align="center">
  <strong>Your GitHub contributions, right on your Android home screen.</strong><br>
  A clean contribution graph widget and a bold, auto-scaling number widget, customizable down to every color and font.
</p>

<p align="center">
  No accounts &middot; No tokens &middot; No ads or tracking &middot; Public GitHub data only
</p>

<p align="center">
  <img src="docs/promo/feature-graphic.png" alt="Gitgut banner" width="100%">
</p>

---

## Screenshots

| Home | Customize a graph | Custom colors |
| --- | --- | --- |
| ![Home screen](docs/screenshots/home.png) | ![Graph widget configuration](docs/screenshots/config-graph.png) | ![Custom colors](docs/screenshots/config-custom.png) |

| Fonts & layout | Number widget | Widgets in action |
| --- | --- | --- |
| ![Fonts and layout](docs/screenshots/config-fonts.png) | ![Number widget configuration](docs/screenshots/config-number.png) | ![Widget showcase](docs/screenshots/widget-showcase.png) |

| 4×1 graph | 4×2 graph with months | 2×2 number |
| --- | --- | --- |
| ![4x1 graph](docs/screenshots/widget-graph-4x1.png) | ![4x2 graph](docs/screenshots/widget-graph-4x2.png) | ![Number widget](docs/screenshots/widget-number-2x2.png) |

---

## Features

### Two home screen widgets
- **Contribution Graph:** Shows GitHub's rolling last 12 months as a tightly packed grid of square cells, with the most recent week on the right. Fits cleanly from **4×1** up to **4×5+** without clipping or scrolling: at 4×1 you see all 53 weeks, and taller sizes enlarge the squares to fill the height by focusing on your most recent weeks. Includes an optional circular avatar, title, rolling-year total, and month labels.
- **Number Only:** Displays your rolling-year total as a big, bold, centered number that automatically scales to fit anything from **1×1** to **2×2** and beyond, with an optional `contributions` caption.

### Track one or many accounts
- Add up to **8 public GitHub usernames** to a single widget to see combined daily contributions and totals.
- Every widget on your home screen has its own independent users, look, and refresh schedule.
- Use the default `{username}'s contributions` title or set a custom label (for example, `alice + bob`).

### Customize everything with a live preview
- **Themes:** GitHub Light, GitHub Dark, GitHub Dark Dimmed, GitHub Dark High Contrast, **Material You** (Android 12+), or **Custom** with color pickers for the background, empty cells, all 4 contribution levels, text, and accent.
- **Backgrounds:** AMOLED pure black, transparent, or any opacity you like.
- **9 offline fonts:** Plus Jakarta Sans, Inter Tight, Inter, DM Sans, Manrope, JetBrains Mono, IBM Plex Mono, Space Mono, and Fira Code, bundled inside the app with live previews.
- **Layout & elements:** Show or hide the avatar, title, total, caption, and month labels. Adjust corner radius (0–32 dp) and padding (0–24 dp).
- **What you see is what you get:** The live preview updates as you tweak every option before saving.

### Reliable & offline-friendly
- Automatically refreshes in the background every **1, 3, 6 (default), 12, or 24 hours** per widget, and updates at midnight.
- **Tap a configured widget** to refresh it right away.
- Saves your stats and avatars on your device so widgets stay visible offline and never go blank if GitHub is slow, rate-limited, or unreachable.

---

## Getting Started

**Requirements:** Android 8.0 or newer. (Material You colors and custom corner rounding require Android 12+.)

1. **Install Gitgut:** Grab the latest APK from [Releases](https://github.com/crqch/gitgut/releases) and install it on your device.
2. **Add a widget:** Open Gitgut and tap **Add contribution graph** or **Add number widget** (the setup screen opens automatically once placed). You can also long-press your home screen → **Widgets** → **Gitgut**.
3. **Pick your users & style:** Add one or more public GitHub usernames, customize the theme, font, and layout using the live preview, and tap **Save**.
4. **Edit or refresh anytime**
   - Tap a **configured widget** on your home screen to refresh its data.
   - Tap an **unconfigured widget** to finish setting it up.
   - Open Gitgut and find your widgets under **On your home screen** to tap **Edit** or **Configure**.

---

## Privacy

- No GitHub login, OAuth, API tokens, ads, or analytics.
- Gitgut only downloads public contribution graphs and avatars from GitHub and caches them locally on your device.
- Removing a widget cleans up its settings and unused cached data.
- Widgets include screen-reader descriptions with the widget title and contribution total.

---

## Good to know

- **Public contributions only:** Private repository contributions aren't shown because Gitgut doesn't sign in to your GitHub account.
- **Resizing the graph widget:** Because a full 53-week grid of squares is naturally wide, resizing taller keeps the cells square and fills the space by showing fewer, more recent weeks. The total in the header always reflects the full rolling year.
- **Android 8–11:** Material You falls back to GitHub Light/Dark, and widget corners follow your launcher's default rounding.
- **If GitHub changes its page layout:** Gitgut keeps showing your last saved data instead of wiping your widget.

---

<details>
<summary><strong>Building from source (for developers)</strong></summary>

Requirements: JDK 17+, Android SDK platform **37.2** and build-tools **37.0.0** (`minSdk = 26`, `targetSdk = 37`).

```bash
echo "sdk.dir=$HOME/Android/Sdk" > local.properties

./gradlew assembleDebug        # Debug APK
./gradlew testDebugUnitTest    # Unit & Glance render tests
./gradlew lintDebug            # Android lint
./gradlew assembleRelease      # R8-minified, resource-shrunk release APK
```

Stack: Kotlin, Jetpack Compose + Material 3, Jetpack Glance, WorkManager, kotlinx.serialization. Note that `assembleRelease` is currently signed with the debug keystore for sideloading. Replace `signingConfig` in `app/build.gradle.kts` with your own keystore for store distribution.

</details>

---

## License

Gitgut is free software licensed under the **GNU General Public License v3.0** (GPL-3.0). See [LICENSE](LICENSE) for the full text.

Bundled fonts are licensed separately under the **SIL Open Font License 1.1**. Notices are included in [`app/src/main/assets/licenses/`](app/src/main/assets/licenses/) and viewable inside the app under **Font licenses**.
