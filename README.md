# Tinta

![PR Check](https://github.com/Deityhub/tinta/actions/workflows/pr-dev.yml/badge.svg)
![Release](https://github.com/Deityhub/tinta/actions/workflows/release.yml/badge.svg)
![License](https://img.shields.io/badge/license-MIT-green)

**Tinta** is a high-resolution Android wallpaper studio built with Kotlin, Jetpack Compose, and Material Design 3. It combines a procedural pattern engine, Bring-Your-Own-Key (BYOK) AI image generation, remixing, outpainting and variations, a 23-edition curated wallpaper catalog with a persisted rotating featured spotlight, a full-resolution non-destructive editor, a library with collections and local ZIP backup, and native Android integrations for Quick Settings, Home Screen widgets, and scheduled wallpaper rotation.

---

## Table of Contents

- [Tinta](#tinta)
  - [Table of Contents](#table-of-contents)
  - [Screenshots](#screenshots)
  - [Features](#features)
    - [1. Create Studio](#1-create-studio)
    - [2. Explore](#2-explore)
    - [3. Full-Resolution Non-Destructive Editor](#3-full-resolution-non-destructive-editor)
    - [4. Library, Backup \& Android Integrations](#4-library-backup--android-integrations)
  - [Tech Stack](#tech-stack)
  - [Project Structure](#project-structure)
  - [Versioning](#versioning)
  - [GitHub Actions CI/CD Workflows](#github-actions-cicd-workflows)
    - [`pr-dev.yml` — PR Check (`dev`)](#pr-devyml--pr-check-dev)
    - [`prepare-release.yml` — Prepare Release](#prepare-releaseyml--prepare-release)
    - [`release.yml` — Release](#releaseyml--release)
  - [Required GitHub Secrets](#required-github-secrets)
    - [Generating \& Encoding a Release Keystore](#generating--encoding-a-release-keystore)
  - [Local Development](#local-development)
    - [Prerequisites](#prerequisites)
    - [Setup](#setup)
    - [Common Commands](#common-commands)
  - [AI Provider Setup](#ai-provider-setup)
  - [Contributing](#contributing)
  - [License](#license)
  - [Troubleshooting](#troubleshooting)

---

## Screenshots

<p align="center">
  <img src="screenshots/studio.jpg" width="200" alt="Studio Build Mode" />
  <img src="screenshots/design.jpg" width="200" alt="Studio Design Mode" />
  <img src="screenshots/explore.jpg" width="200" alt="Explore Catalog" />
</p>

<p align="center">
  <img src="screenshots/editor.jpg" width="200" alt="Wallpaper Editor Sheet" />
  <img src="screenshots/wallpaper-colors.jpg" width="200" alt="Wallpaper Colors Sheet" />
  <img src="screenshots/wallpaper-details.jpg" width="200" alt="Wallpaper Details and Actions" />
</p>

<p align="center">
  <img src="screenshots/library.jpg" width="200" alt="Library Creations" />
  <img src="screenshots/ai-engine.jpg" width="200" alt="AI Engine and BYOK" />
  <img src="screenshots/rotation.jpg" width="200" alt="Auto-Rotate and Day/Night" />
</p>

---

## Features

### 1. Create Studio
- **Four Studio Modes**: Switch between **Build**, **Prompt**, **Remix**, and **Design** from the mode pills, with Reset and Surprise actions for the active mode.
- **Build Mode**: Guided prompt builder with 12 subjects (*Liquid Glass*, *Alpine Peaks*, *Cosmic Nebula*, *Minimal Arches*, *Frosted Leaves*, *Sand Dunes*, *Liquid Chrome*, *Aurora Shore*, *Pleated Silk*, *Misty Forest*, *Solar Eclipse*, and *Calm Pool*), 8 color palettes (*Obsidian*, *Sunset*, *Arctic*, *Emerald*, *Champagne*, *Aurora*, *Rose*, *Mono*), 6 lighting/atmosphere presets, 5 compositions (including *Clock Friendly* for lock-screen readability), optional custom details, AI **Enhance**, and **Edit text** handoff to Prompt mode.
- **Prompt Mode**: Freeform prompt authoring with AI prompt enhancement, inspiration ideas, **Negative Prompt Presets** (*No Text*, *No Blur*, *No Clutter*, *No People*, *No Borders*), custom negative instructions, and a **Prompt Recipe Book** for saving, loading, and deleting reusable prompt + style + negative-rule recipes.
- **Remix Mode**: Import a photo from the Android Photo Picker or start from any wallpaper with **Remix This Image**; restyle using 8 presets (*OLED Darkroom*, *Liquid Glass*, *Golden Hour*, *Oil Canvas*, *Frost & Mist*, *Midnight Neon*, *Editorial Flat*, *Silver Film*) or custom edit instructions. Requires a configured BYOK AI provider.
- **Design (Procedural) Mode**: Generate crisp wallpapers fully offline using 8 pattern engines (*Mesh*, *Aurora*, *Frost Glass*, *Pleated Silk*, *Halo Orb*, *Prism Beams*, *Contour*, *AMOLED Grid*), 6 curated palette presets, editable color stops with color picker/paste-hex, seed shuffle, grain and pattern-scale controls, an optional base photo with overlay/blur/dim blending, **Match Colors** from the base photo, **Grab Colors** from any wallpaper, and shareable/importable preset codes (`TINTA1:` or JSON).
- **Art Styles & Output Controls**: Choose from *Abstract 3D*, *Photography*, *Architecture*, *Botanical*, *OLED Dark*, and *Cosmic* styles, with aspect ratios (`9:16`, `3:4`, `1:1`, `16:9`) and fidelity tiers (`1K`, `2K`, `4K`).
- **Cohesive Lock + Home Pair**: Enable pair mode to generate a hero Lock Screen wallpaper plus a calm matching Home Screen companion (including live Design previews) and apply both together.
- **Preview Before Saving**: Opening a generated AI result or live Design preview never adds it to the Library automatically. Tap **Save to Library** (or **Save to Collection** / favorite) when you want to keep it.
- **Live Design Preview & Save/Apply**: Live procedural preview, save to Library, download to gallery, or apply to **Home**, **Lock**, **Both**, or **Paired Mode**.

### 2. Explore
- **23 Curated Editions + Studio Prints**: Bundled catalog of 23 curated wallpapers in `drawable-nodpi` — including 12 additional editions (*Midnight Ink Bloom*, *Obsidian Tides*, *Noir Glass*, *Ember Veil*, *Iridescent Fold*, *Porcelain Drift*, *Jade Cascade*, *Violet Terrain*, *Cloud Sea*, *Basalt Coast*, *Dune Silence*, *Frost Fjord*) — combined with user-generated and imported wallpapers. Favorite state is shared across the catalog.
- **Persisted Featured Spotlight**: The featured hero rotates every 60 seconds through a pool of user-generated/imported wallpapers first, followed by curated editions. The active wallpaper ID and elapsed progress are persisted in DataStore (every 5 seconds and when pausing) so the spotlight resumes where it left off after relaunch, and pauses while the screen isn't resumed.
- **Search, Filters & Sorting**: Search titles, styles, and prompts; filter by style chips; sort by *Newest*, *Title A–Z*, or *Resolution*; see active Home/Lock/Active badges and favorite hearts. Empty states link directly back to Studio.
- **Preview Entry**: Tap any wallpaper or the featured hero to open the full-screen preview, where you can swipe between wallpapers from the current list.

### 3. Full-Resolution Non-Destructive Editor
- **Material Bottom-Sheet Editor**: Open the editor from the preview Adjust button. It includes **Presets**, **Tone**, **Screen**, and **Frame** tabs, undo/redo history, Reset edits, **Save Look**, and footer **Save** / **Copy** actions.
- **Presets & Custom Looks**: Built-in *Original*, *Moody*, *Warm Film*, *Frost*, *Mono*, *Vibrant*, and *OLED Boost* presets, plus user-saved custom looks. Custom looks can be managed (view/delete) and batch-applied to entire Collections.
- **Tone & Detail**: Brightness, Contrast, Saturation, Warmth, hue-preserving **OLED** black boost, Vignette, Film Grain, edge-aware **Sharpness**, and **Gradient Debanding**.
- **Screen Readability**: Dim overlay, Gaussian-matched Blur, Top Clock Scrim, and Bottom Dock Scrim with screen-safe presets.
- **Framing**: Pinch-to-zoom, pan, `Top` / `Center` / `Bottom` crop alignment, 90° rotation, and horizontal flip.
- **Save, Copy & Apply**: **Save** stores a per-wallpaper non-destructive edit config (rendered consistently across cards, collection covers, and previews); **Copy** renders and saves a full-resolution edited copy into Creations; **Download** exports the original or edited image to the gallery; **Set Wallpaper** applies to Home, Lock, Both, or Paired Mode, with multi-size export and system wallpaper picker options.
- **Wallpaper Colors Sheet**: Extract a wallpaper's dominant palette with gradient preview and tap-to-copy hex swatches, then use **Use Colors in Design View** to load those tones into Design color stops. A searchable **Grab Wallpaper Colors** picker is also available in Design mode.
- **Wallpaper Details & Actions Sheet**: View the prompt, style, aspect ratio, resolution, pixel dimensions, and dominant palette; copy hex codes; use colors in Design; **Remix This Image**; **Expand to Fit (9:16 Outpaint)**; **Generate Variations (2 Takes)**; **Use Prompt in Studio**; remove from existing collections; or **Save to Collection**. Preview also supports hold-to-compare original, favorite, share, and reset edits.

### 4. Library, Backup & Android Integrations
- **Control Hub**: Tap the Tune icon in the top bar to open a hub showing the current Home/Lock active wallpapers and shortcuts to **Auto-Rotate & Day/Night**, **Applied History**, **AI Engine & BYOK**, and **Storage & Local Backup**. A dot indicates active automation or AI configuration.
- **Library Tabs & Collections**: **Creations**, **Favorites**, and **Collections** tabs with created/liked/collection counts; import photos into the library; create, rename, and delete collections; remove wallpapers from collections; search, filter by style, and sort.
- **Share to Tinta**: Share one or multiple images from another app to Tinta to import them into **Creations** automatically, with a snackbar reporting imported and skipped items.
- **Collection Packs & Sharing**: Export any collection to a `.tinta-pack.zip` archive with its wallpapers, images, and edit settings; share the pack with other apps; import a pack to create a renamed collection, reusing wallpapers already on the device.
- **Multi-Select & Batch Actions**: Long-press or select all to batch-favorite, add to collections, or delete creations. Individual generated creations can be deleted, active badges appear on grid cards, and saved edits render consistently in grids and collection covers.
- **Applied History & Active Tracking**: Tracks active Home/Lock wallpapers and applied history; restore the previous wallpaper in one tap, re-apply history entries, or clear history.
- **Auto-Rotate & Day/Night**: WorkManager-powered rotation with Scheduled Rotation, Day/Night Switching, Rotate on Unlock, Separate Home & Lock Pools, and **AI Rotation**. Choose an interval (`1h`, `6h`, `12h`, `24h`), source pool (*Favorites*, *Creations*, *Curated*, *Collection*, or *OLED Dark*), manual day/night hours or zero-permission approximate solar sunrise/sunset by latitude band, and apply target (*Home*, *Lock*, *Both*, or *Paired*). When AI Rotation is on, every scheduled run follows the selected interval (and every day/night transition when Day/Night is on): it plans a fresh style-specific prompt (optionally refined by your configured Prompt Engine), generates a new 9:16 2K AI wallpaper, and applies it. Source pools, Separate Home & Lock Pools, and Skip Current are hidden in AI mode, and a failed AI generation fails the run instead of rotating an old wallpaper. **AI Rotation guardrails** let each run wait for Wi-Fi only, charging, and/or battery-not-low conditions; the settings sheet shows last-run status and the next run time, and scheduled failures post a notification (with Android 13+ notification permission requested when AI Rotation is enabled). **AI Rotation Style Playlist** is an optional toggle that cycles through a selected list of styles on each AI generation; users are responsible for their own provider credits, and no daily/weekly generation cap is applied. **Auto-clean old AI wallpapers** keeps the latest 14 by default while favorites, applied wallpapers, and collection members are always protected; library rotation also includes **Rotate Now**, **Skip Current**, and **Reset Skipped**.
- **Storage & Local Backup**: Inspect generated storage/count and share cache stats, clear share cache, prune unfavorited creations, and export/import local ZIP backups containing wallpapers, collections, collection references, and edit configs (`tinta_manifest.json` + images).
- **System Surfaces**: Quick Settings Shuffle Tile (`TintaShuffleTileService`), Home Screen Widget (`TintaWidgetProvider`) with Shuffle and Skip actions, and Launcher App Shortcuts (`shortcuts.xml`) for Shuffle, Studio, and Library.
- **Appearance**: Light / Dark / System mode, Material You dynamic color (Android 12+), 10 curated accent palettes (*Iris*, *Coral*, *Jade*, *Ocean*, *Rose*, *Amber*, *Teal*, *Indigo*, *Sage*, *Crimson*), optional AMOLED pure-black surfaces, and a Dialog Style choice (*Default* or *Material You*). The top-bar mode/OLED chip opens the Appearance sheet.

---

## Tech Stack

- **Language**: Kotlin (`2.4.21`)
- **UI**: Jetpack Compose + Material Design 3 + Compose BOM (`2026.06.01`) + Material Icons Extended
- **Persistence**: Room (`2.7.0`, KSP) + DataStore Preferences (`1.1.7`)
- **Background Work**: AndroidX WorkManager (`2.12.0`)
- **Networking & Image Loading**: OkHttp (`4.10.0`), Coil Compose (`2.7.0`), Kotlin Coroutines (`1.10.2`)
- **Security**: Android Keystore AES-256-GCM for encrypting BYOK API keys at rest
- **Build System**: Gradle `9.6.0` (Kotlin DSL), AGP `9.5.3`, Secrets Gradle Plugin (`2.0.1`)
- **Testing**: JUnit 4, Robolectric (`4.16.1`), Compose UI Test, Kotlinx Coroutines Test
- **SDK Targets**: `minSdk 24` · `targetSdk 37` · `compileSdk 37` · JDK 17 for CI/builds

---

## Project Structure

```text
.
├── .github/workflows/
│   ├── pr-dev.yml              # PR checks targeting dev (unit tests + debug APK build)
│   ├── prepare-release.yml     # Manual release prep (SemVer bump + tests + PR into main)
│   └── release.yml             # Main merge release (builds APK, GitHub Release, syncs main -> dev)
├── app/
│   ├── build.gradle.kts        # App Gradle config, signing, secrets plugin, dependencies
│   └── src/
│       ├── main/
│       │   ├── java/com/example/
│       │   │   ├── MainActivity.kt      # Compose shell, top bar, navigation dock, sheet wiring
│       │   │   ├── ai/                  # BYOK REST client & AI wallpaper repository
│       │   │   ├── data/                # Room DB/DAOs, repositories, procedural engine, edit renderer,
│       │   │   │                        #   palette extractor, local backup, solar schedule, models/catalog
│       │   │   ├── ui/                  # PrismWallViewModel, Compose components, screens, M3 theme
│       │   │   │   ├── components/      # Studio controls, editor panel, bottom sheets, cards
│       │   │   │   ├── screens/         # Create (Studio), Explore, Library, Preview/Editor
│       │   │   │   └── theme/           # Material You / Material 3 theming
│       │   │   └── work/                # WorkManager rotation worker, QS tile, Home widget
│       │   └── res/
│       │       ├── drawable-nodpi/      # Bundled curated wallpaper assets (23 editions)
│       │       └── xml/                 # Launcher shortcuts, widget metadata, backup rules
│       ├── test/java/com/example/
│       │   ├── ExampleUnitTest.kt
│       │   └── ExampleRobolectricTest.kt
│       └── androidTest/java/com/example/
│           └── ExampleInstrumentedTest.kt
├── gradle/
│   ├── libs.versions.toml      # Version catalog
│   └── wrapper/
├── screenshots/                # App screenshots used by this README
├── version.properties          # Single source of truth for VERSION_NAME & VERSION_CODE
├── .env.example                # Optional local Gradle properties placeholder (no developer keys required)
├── LICENSE                     # MIT License
└── README.md
```

---

## Versioning

Project versioning is managed in root `version.properties` using Semantic Versioning (`MAJOR.MINOR.PATCH`) and an auto-incrementing Android `VERSION_CODE` (currently `1.3.0` / `4`):

```properties
VERSION_NAME=1.3.0
VERSION_CODE=4
```

`app/build.gradle.kts` reads `VERSION_NAME` and `VERSION_CODE` via Gradle's configuration-cache-safe file provider API so every local and CI build shares the exact version metadata.

> **Note:** The app's `applicationId` is configured as `com.tinta.wallpaper` in `app/build.gradle.kts`.

---

## GitHub Actions CI/CD Workflows

The repository uses a `dev` → `main` release branching workflow backed by three workflows in `.github/workflows/`:

| Workflow | Trigger | Purpose |
|---|---|---|
| `pr-dev.yml` — PR Check | Any `pull_request` targeting `dev` | Ensures a debug keystore, runs unit + Robolectric tests, assembles a debug APK, and uploads HTML test reports. |
| `prepare-release.yml` — Prepare Release | Manual `workflow_dispatch` | Bumps `version.properties`, runs tests, pushes a `release/v<version>` branch, and opens/updates a PR into `main` with a changelog. |
| `release.yml` — Release | `push` to `main` | Detects version changes, builds a signed release APK (or debug-signed fallback), uploads the artifact, tags `v<version>`, creates/updates a GitHub Release with the APK asset, and syncs `main` back into `dev`. |

### `pr-dev.yml` — PR Check (`dev`)
- **Trigger**: Any `pull_request` targeting `dev`.
- **What it does**: Generates a `debug.keystore` if missing, runs `:app:testDebugUnitTest --stacktrace`, then `:app:assembleDebug --stacktrace`, and uploads the HTML test report as a workflow artifact (14-day retention).
- **Concurrency**: Cancels in-progress runs for the same PR.

### `prepare-release.yml` — Prepare Release
- **Trigger**: Manual `workflow_dispatch` from the GitHub Actions tab.
- **Inputs**:
  - `bump_type`: `patch`, `minor`, or `major` (default `patch`)
  - `custom_version`: Optional explicit `MAJOR.MINOR.PATCH` override (e.g., `1.2.0`)
  - `source_branch`: Source branch (default `dev`)
- **What it does**: Bumps `VERSION_NAME` and increments `VERSION_CODE` in `version.properties`, runs `:app:testDebugUnitTest`, commits the version bump to `release/v<version>` (force-with-lease push), and creates or updates a Pull Request into `main` with a commit summary and changelog.

### `release.yml` — Release
- **Trigger**: `push` to `main` (such as merging the release PR).
- **What it does**:
  1. Compares `version.properties` against `HEAD~1` to check whether the version changed.
  2. If the version changed: builds the signed release APK (`Tinta-v<version>-c<code>-release.apk`) when signing secrets are configured, or a debug-signed fallback (`Tinta-v<version>-c<code>-debug.apk`) otherwise; uploads it as a downloadable workflow artifact (90-day retention).
  3. Creates and pushes tag `v<version>` if it doesn't already exist.
  4. Generates release notes since the previous tag, creates or updates the GitHub Release, and publishes the APK as a release asset.
  5. Creates or updates a sync Pull Request from `main` back into `dev` so `dev` stays aligned with the released version (even when no version change was detected, the sync PR step still runs).

---

## Required GitHub Secrets

Configure these under **GitHub Repository → Settings → Secrets and variables → Actions**:

| Secret Name | Required? | Purpose | How to Create / Obtain |
|---|---|---|---|
| `ANDROID_KEYSTORE_BASE64` | Required for signed release APKs | Base64-encoded `.jks` upload keystore (with key alias `upload`) | Encode your `.jks` file (see commands below). |
| `STORE_PASSWORD` | Required for signed release APKs | Password for the release `.jks` keystore | Chosen when creating the keystore. |
| `KEY_PASSWORD` | Required for signed release APKs | Password for key alias `upload` | Chosen when creating the keystore. |
| `GH_PAT` | Optional (Recommended) | Personal Access Token used to push release branches/tags and create PRs & GitHub Releases | Fine-grained PAT with **Contents (Read & Write)** and **Pull requests (Read & Write)**. Enables downstream workflow triggers. Falls back to `GITHUB_TOKEN` if omitted. |

> **Note on AI / Developer API Keys:** Tinta does **not** require any developer API keys in `.env` or GitHub Secrets. Users supply their own AI provider keys (Gemini, OpenAI, Together AI, xAI, or custom OpenAI-compatible endpoints) directly inside the app's **AI Engine & BYOK** sheet. Keys are encrypted at rest with Android Keystore and are never committed to the repository.

### Generating & Encoding a Release Keystore

1. Generate an upload keystore with alias `upload` (matching `app/build.gradle.kts`):
   ```bash
   keytool -genkeypair -v \
     -keystore my-upload-key.jks \
     -keyalg RSA -keysize 2048 -validity 10000 \
     -alias upload
   ```
2. Base64-encode the keystore as a single line and copy it into `ANDROID_KEYSTORE_BASE64`:
   ```bash
   # Linux / macOS
   base64 < my-upload-key.jks | tr -d '\n'
   ```
3. In GitHub **Settings → Actions → General → Workflow permissions**, ensure **Read and write permissions** and **Allow GitHub Actions to create and approve pull requests** are enabled if you do not configure `GH_PAT`.

---

## Local Development

### Prerequisites
- JDK 17+
- Android SDK (`compileSdk 37`)
- Android Studio (or your preferred IDE)

### Setup

1. Clone the repository:
   ```bash
   git clone https://github.com/Deityhub/tinta.git
   cd tinta
   ```
2. Open the project in Android Studio and let Gradle sync. No developer secrets are required; `.env.example` is only a placeholder for the Secrets Gradle Plugin, and AI provider keys are configured inside the app.
3. Run the tests:
   ```bash
   ./gradlew :app:testDebugUnitTest
   ```
4. Build a debug APK:
   ```bash
   ./gradlew :app:assembleDebug
   ```

### Common Commands

```bash
# Run all unit & Robolectric tests
./gradlew :app:testDebugUnitTest

# Build debug APK
./gradlew :app:assembleDebug

# Run Android lint checks
./gradlew :app:lintDebug

# Build signed release APK (requires keystore path/env vars)
KEYSTORE_PATH=/path/to/my-upload-key.jks \
STORE_PASSWORD=your_store_password \
KEY_PASSWORD=your_key_password \
./gradlew :app:assembleRelease
```

---

## AI Provider Setup

Tinta uses a Bring-Your-Own-Key (BYOK) model for AI image features. Users enter their own provider keys inside the app's **AI Engine & BYOK** sheet — no developer keys are stored in the repository or CI secrets. **Design (procedural) Mode works fully offline** without an AI provider.

Supported providers (configured in `com.example.ai`):
- **Gemini API** (Google AI Studio; recommended) — generate, remix, expand, and refine.
- **OpenAI** — `gpt-image-1` / DALL·E 3 generation and remixing.
- **Together AI (FLUX)** — FLUX generation and Kontext edits.
- **xAI (Grok)** — Grok Imagine generation and edits.
- **Custom Endpoint** — any OpenAI-compatible HTTPS image & chat API, with support for multiple named key profiles (profile name, base URL, API key, model).

To add a key:
1. Open the app and tap the **Tune** icon in the top bar → **AI Engine & BYOK** (or tap **Setup AI** from the Studio banner).
2. Select a provider card, paste your API key, and test/fetch available models. Choose the image model, and adjust the text model if needed.
3. Optionally choose a separate **Prompt Engine** provider for prompt enhancement/refinement, or leave it on **Auto** to use the active provider.
4. Tap **Save**.

Key handling notes:
- API keys are encrypted at rest using **Android Keystore AES-256-GCM** and stored locally in DataStore Preferences.
- Keys are sent only to the provider you select when making requests.
- Custom endpoints must use an `https://` base URL; add multiple profiles to switch between compatible services quickly.

---

## Contributing

Contributions are welcome! Here's how to get started:

1. **Fork** the repository and create a feature branch from `dev`:
   ```bash
   git checkout -b feat/your-feature-name dev
   ```
2. **Make your changes** and ensure tests pass:
   ```bash
   ./gradlew :app:testDebugUnitTest
   ./gradlew :app:lintDebug
   ```
3. **Commit** using conventional commit style (e.g., `feat:`, `fix:`, `chore:`).
4. **Push** your branch and open a Pull Request targeting `dev`.
5. CI will run tests and assemble a debug APK automatically. Once green, a maintainer will review and merge.

All PRs should target `dev`. Releases are cut from `main` via the `prepare-release` and `release` workflows.

---

## License

This project is licensed under the MIT License. See the [LICENSE](LICENSE) file for details.

---

## Troubleshooting

| Issue | Solution |
|---|---|
| `debug.keystore` missing | The CI workflow auto-generates it. Locally, run `keytool -genkeypair -v -keystore debug.keystore -storepass android -alias androiddebugkey -keypass android -dname "CN=Android Debug,O=Android,C=US" -keyalg RSA -keysize 2048 -validity 10000`. |
| Signing secrets not set | `release.yml` falls back to a debug-signed APK (`Tinta-v<version>-c<code>-debug.apk`). Set `ANDROID_KEYSTORE_BASE64`, `STORE_PASSWORD`, and `KEY_PASSWORD` for signed release builds. |
| No APK or GitHub Release after merging to `main` | `release.yml` only builds/tags/releases when `version.properties` changes. Run **Prepare Release** to bump the version and open a release PR into `main`. |
| Gradle sync fails | Ensure you're using Gradle `9.6.0+` and AGP `9.5.3+`. Check `gradle/libs.versions.toml` and `gradle/wrapper/gradle-wrapper.properties`. |
| Tests don't run | Ensure `version.properties` exists with `VERSION_NAME` and `VERSION_CODE`. |
| AI generation or Remix unavailable | Configure a provider in **Tune → AI Engine & BYOK** (or Studio → **Setup AI**), verify the API key by testing/fetching models, and check your network connection. Design (procedural) Mode works offline. |
| Custom Endpoint rejected | Use an `https://` base URL that implements an OpenAI-compatible image/chat API, and confirm the model ID is available on that endpoint. |
| Auto-rotate not triggering | Confirm **Scheduled Rotation** is enabled and the source pool has available wallpapers, then check that Android battery optimizations aren't restricting WorkManager background work. |
