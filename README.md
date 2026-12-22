# Tinta

**Tinta** is a high-resolution Android wallpaper studio built with Kotlin, Jetpack Compose, and Material Design 3. It combines a procedural pattern engine, Bring-Your-Own-Key (BYOK) AI image generation and remixing, a curated wallpaper catalog, a non-destructive full-resolution wallpaper editor, and native Android integrations for Quick Settings, Home Screen widgets, and scheduled wallpaper rotation.

---

## Features

### 1. Create Studio
- **Build Mode**: Guided prompt builder with structured selectors for **Subject** (Liquid Glass, Alpine Peaks, Cosmic Nebula, Minimal Arches, etc.), **Palette**, **Lighting**, **Composition**, and custom details.
- **Prompt Mode**: Freeform prompt authoring with **Negative Prompt Presets** (`No Text`, `No Blur`, `No Clutter`, `No People`, `No Borders`) and reusable **Prompt Recipes**.
- **Remix Mode**: Import any photo from the Android Photo Picker (or load a curated/generated wallpaper) and restyle it using presets (*OLED Darkroom*, *Liquid Glass*, *Golden Hour*, *Oil Canvas*, *Frost & Mist*, *Midnight Neon*, *Editorial Flat*, *Silver Film*) or custom instructions, plus **9:16 Canvas Outpaint ("Expand to Fit")**.
- **Design (Procedural) Mode**: Generate crisp offline procedural wallpapers using 8 canvas engines (*Mesh*, *Aurora*, *Frost Glass*, *Pleated Silk*, *Halo Orb*, *Prism Beams*, *Contour*, *AMOLED Grid*) with customizable color stops, seed, grain, pattern scale, photo overlay blending, and shareable preset codes.
- **Paired Mode & Multi-Aspect Support**: Generate coordinated Lock Screen + Home Screen pairs (`9:16`, `3:4`, `1:1`, `16:9`) in `1K`, `2K`, or `4K`.

### 2. Explore
- Curated starter gallery bundled in `drawable-nodpi` alongside user creations.
- Instant search, style chips, mood/color-family filtering, sorting (*Newest*, *Title A–Z*, *Resolution*), and dominant palette extraction.

### 3. Full-Resolution Non-Destructive Editor
- **Presets & Custom Looks**: Built-in presets (*Original*, *Moody*, *Warm Film*, *Frost*, *Mono*, *Vibrant*, *OLED Boost*) plus user-saved custom looks that can be batch-applied to entire Collections.
- **Tone & Detail**: Brightness, Contrast, Saturation, Warmth, smooth hue-preserving **OLED Black Boost**, Vignette, Film Grain, Edge-Aware **Sharpness**, and **Gradient Debanding**.
- **Screen Readability**: Dim overlay, Gaussian-matched Blur, Top Clock Scrim, and Bottom Dock Scrim with one-tap screen-safe presets.
- **Framing**: Pinch-to-zoom, pan, `Top` / `Center` / `Bottom` crop alignment, 90° rotation, and horizontal flip.
- **Editor Workflow**: Undo/Redo history stack, hold-to-compare original, non-destructive **Save** (per-wallpaper edit config), **Copy** (renders full-resolution edited copy), multi-aspect export, and direct apply to **Home**, **Lock**, **Both**, or **Paired Mode**.

### 4. Library, Backup & Android Integrations
- **Collections & Multi-Select**: Organize wallpapers into collections and batch-favorite, add to collections, or delete creations.
- **Applied History & Storage Manager**: Track past applied wallpapers, inspect storage usage, clear share cache, and export/import local ZIP backups (`LocalBackupManager`).
- **Automated Wallpaper Rotation**: WorkManager-powered rotation (`WallpaperRotateWorker`) supporting fixed intervals or Solar/day-night schedules (`SolarScheduleHelper`).
- **System Surfaces**: Quick Settings Shuffle Tile (`KromellShuffleTileService`), Home Screen Widget (`KromellWidgetProvider`), and Launcher App Shortcuts (`shortcuts.xml`).
- **Adaptive Theming**: Light / Dark / System appearance, Material You dynamic color, Accent Palettes (*Iris*, *Coral*, *Jade*, *Ocean*), and optional AMOLED pure black surfaces.

---

## Tech Stack

- **Language**: Kotlin (`2.4.21`)
- **UI**: Jetpack Compose + Material Design 3 + Compose BOM (`2026.06.01`)
- **Persistence**: Room (`2.7.0`, KSP) + DataStore Preferences (`1.1.7`)
- **Background Work**: AndroidX WorkManager (`2.12.0`)
- **Networking & Image Loading**: OkHttp (`4.10.0`), Coil Compose (`2.7.0`)
- **Build System**: Gradle `9.3.1` (Kotlin DSL) + AGP `9.1.1`
- **Testing**: JUnit 4, Robolectric (`4.16.1`), Kotlinx Coroutines Test
- **SDK Targets**: `minSdk 24` · `targetSdk 37` · `compileSdk 37` · JDK 17+

---

## Project Structure

```text
.
├── .github/workflows/
│   ├── pr-dev.yml              # PR checks targeting dev (unit tests + debug APK build)
│   ├── prepare-release.yml     # Manual release prep (SemVer bump + tests + PR into main)
│   └── release.yml             # Main merge release (builds APK artifact + PR main -> dev)
├── app/
│   ├── build.gradle.kts        # App Gradle configuration (reads version.properties)
│   └── src/
│       ├── main/java/com/example/
│       │   ├── MainActivity.kt
│       │   ├── ai/             # BYOK AI image client & repository (Gemini, OpenAI, Together, xAI, Custom)
│       │   ├── data/           # Room DB/DAOs, repositories, renderer, backup, palettes, models
│       │   ├── ui/             # PrismWallViewModel, Compose screens, components, M3 theme
│       │   └── work/           # WorkManager auto-rotate worker, QS Tile, Home Widget
│       └── test/java/com/example/
│           ├── ExampleUnitTest.kt
│           └── ExampleRobolectricTest.kt
├── gradle/
│   ├── libs.versions.toml      # Version catalog
│   └── wrapper/
├── version.properties          # Single source of truth for VERSION_NAME & VERSION_CODE
└── README.md
```

---

## Versioning

Project versioning is managed in root `version.properties` using Semantic Versioning (`MAJOR.MINOR.PATCH`) and an auto-incrementing Android `VERSION_CODE`:

```properties
VERSION_NAME=1.0.0
VERSION_CODE=1
```

`app/build.gradle.kts` reads `VERSION_NAME` and `VERSION_CODE` via Gradle's configuration-cache-safe file provider API so every local and CI build shares the exact version metadata.

---

## GitHub Actions CI/CD Workflows

The repository uses a `dev` → `main` release branching workflow backed by three workflows in `.github/workflows/`:

1. **`pr-dev.yml` — PR Check (`dev`)**
   - **Trigger**: Any `pull_request` targeting `dev`.
   - **What it does**: Runs `:app:testDebugUnitTest` (unit + Robolectric tests) and `:app:assembleDebug` to guarantee everything compiles and passes before merging into `dev`, uploading HTML test reports as an artifact.

2. **`prepare-release.yml` — Prepare Release**
   - **Trigger**: Manual `workflow_dispatch` from the GitHub Actions tab.
   - **Inputs**:
     - `bump_type`: `patch`, `minor`, or `major` (default `patch`)
     - `custom_version`: Optional explicit `MAJOR.MINOR.PATCH` override (e.g., `1.2.0`)
     - `source_branch`: Source branch (default `dev`)
   - **What it does**: Bumps `VERSION_NAME` and increments `VERSION_CODE` in `version.properties`, runs `:app:testDebugUnitTest`, commits to `release/v<version>`, and opens (or updates) a Pull Request into `main` with a commit summary.

3. **`release.yml` — Release**
   - **Trigger**: `push` to `main` (such as merging the release PR).
   - **What it does**:
     1. Compares `version.properties` against `HEAD~1` to check whether the version changed.
     2. If the version changed: builds the signed release APK (`Tinta-v<version>-c<code>-release.apk`) when signing secrets are configured (or a debug-signed fallback APK if signing secrets are not yet set), uploads it as a downloadable workflow artifact, and tags `v<version>`.
     3. Creates (or updates) a sync Pull Request from `main` back into `dev` so `dev` stays aligned with the released version.

---

## Required GitHub Secrets

Configure these under **GitHub Repository → Settings → Secrets and variables → Actions**:

| Secret Name | Required? | Purpose | How to Create / Obtain |
| --- | --- | --- | --- |
| `ANDROID_KEYSTORE_BASE64` | Required for signed release APKs | Base64-encoded `.jks` upload keystore (with key alias `upload`) | Encode your `.jks` file (see commands below). |
| `STORE_PASSWORD` | Required for signed release APKs | Password for the release `.jks` keystore | Chosen when creating the keystore. |
| `KEY_PASSWORD` | Required for signed release APKs | Password for key alias `upload` | Chosen when creating the keystore. |
| `GH_PAT` | Optional (Recommended) | Personal Access Token used to create PRs & tags | Fine-grained PAT with **Contents (Read & Write)** and **Pull requests (Read & Write)**. Enables `prepare-release` and `release` PRs to trigger downstream PR checks automatically. Falls back to `GITHUB_TOKEN` if omitted. |

> **Note on AI / Developer API Keys:** Tinta does **not** require any developer API keys in `.env` or GitHub Secrets. Users supply their own AI provider keys (Gemini, OpenAI, Together AI, xAI, or custom OpenAI-compatible endpoints) directly inside the app's AI Settings sheet.

### Generating & Encoding a Release Keystore

1. Generate an upload keystore with alias `upload` (matching `app/build.gradle.kts`):
   ```bash
   keytool -genkeypair -v \
     -keystore my-upload-key.jks \
     -keyalg RSA -keysize 2048 -validity 10000 \
     -alias upload
   ```
2. Base64-encode the keystore (single-line output) and copy it into `ANDROID_KEYSTORE_BASE64`:
   ```bash
   # Linux / macOS
   base64 -w 0 my-upload-key.jks
   # macOS (if -w is unavailable)
   base64 -i my-upload-key.jks | tr -d '\n'
   ```
3. In GitHub **Settings → Actions → General → Workflow permissions**, ensure **Read and write permissions** and **Allow GitHub Actions to create and approve pull requests** are enabled if you do not configure `GH_PAT`.

---

## Local Development

### Prerequisites
- JDK 17+
- Android SDK (`compileSdk 37`)

### Common Commands

```bash
# Run all unit & Robolectric tests
./gradlew :app:testDebugUnitTest

# Build debug APK
./gradlew :app:assembleDebug

# Build signed release APK (requires keystore env vars)
KEYSTORE_PATH=/path/to/my-upload-key.jks \
STORE_PASSWORD=your_store_password \
KEY_PASSWORD=your_key_password \
./gradlew :app:assembleRelease
```
