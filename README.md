# Test Yourself

**Current Version:** `v1.1.0` (build `2`) · **Min Android:** 7.0 (API 24) · **Target/Compile SDK:** 37

**Test Yourself** is a lightweight, offline-first Android exam practice app built with Kotlin, Jetpack Compose, and Material 3. Scan one page from a book, note, newspaper, or PDF, extract readable **Bengali or English** text on-device, review and approve the text, convert it into validated multiple-choice questions (MCQs) via OpenRouter AI, save them locally, and take timed exams with detailed results.

---

## Download & Install (From Your Phone)

1. Open this repository's **Releases** tab on GitHub.
2. Under the latest release (for example **Test Yourself v1.1.0 (build 2)**), download:
   - `Test-Yourself-v1.1.0-build2.apk`
   - Optional checksum file: `Test-Yourself-v1.1.0-build2.apk.sha256`
3. Open the downloaded `.apk` file on your Android phone and allow installing from your browser/files app if prompted.

> Debug-signed APKs are built directly by GitHub Actions so you can install and test updates without needing a PC or Play Store signing key.

---

## Core Sections

1. **Home** — Dashboard with Test Yourself branding, quick actions (*Start Exam*, *Scan New Page*, *My Questions*), saved question count, completed exams, and latest result.
2. **Scanner** — Camera capture, Gallery Photo Picker (JPEG/PNG/WebP), PDF page import, rotation, cropping, OCR language & contrast controls, zoomable original-image comparison, editable text box, and mandatory approval gate before MCQ generation.
3. **My Questions** — Search, filter, inspect, edit, and delete saved MCQs stored offline in Room.
4. **Exam** — Configure question count, timer, marks per correct answer, and negative marking; take timed exams and view detailed results.
5. **Exam History** — Review past exam attempts, scores, percentages, and per-question answer breakdowns.
6. **Settings** — Switch between 3 dark themes (*Black + White*, *Black + Lavender*, *Dark Baby Pink*), save default exam rules, check AI Worker connectivity, manage local data, and view live app version info.

---

## OCR Engine & Language Support

Google ML Kit does **not** support Bengali script. To keep recognition honest and reliable without manual downloads, Test Yourself bundles **both** engines:

| Option in App | Engine | Script / Language | Offline |
| --- | --- | --- | --- |
| **বাংলা + EN** *(default)* | Tesseract 4 LSTM | Bengali + English | Yes (`ben` + `eng` bundled) |
| **বাংলা** | Tesseract 4 LSTM | Bengali | Yes (`ben.traineddata` bundled) |
| **EN (Tesseract)** | Tesseract 4 LSTM | English | Yes (`eng.traineddata` bundled) |
| **EN (ML Kit)** | Google ML Kit | English (Latin only) | Yes |

- Full-page images and PDFs are decoded up to **`3200px`** on the longest edge to preserve small fonts and Bengali *matras*/conjuncts.
- Optional **Contrast** enhancement runs non-destructively on an OCR copy while preserving the untouched color preview for side-by-side comparison.
- Low-confidence extractions and suspiciously short full-page results show an amber warning, and **Generate MCQs** stays disabled until you check **“I reviewed and approve this extracted text.”**

> **Verification note:** Unit and Robolectric tests verify image handling, contrast preprocessing, reading order, Unicode Bengali duplicate hashing, warnings, and approval gating. Live recognition accuracy on printed Bengali/English page photos via the native Tesseract Android binary should be verified on a real Android device.

---

## Privacy & AI Architecture

- **Offline-first storage:** All saved questions, exam history, and preferences stay on-device using **Room** and **DataStore**.
- **AI provider:** Uses **OpenRouter** through a Cloudflare Worker endpoint (`https://testyourself.akash065056.workers.dev/chat`).
- **No accounts or embedded keys:** No Firebase, no Gemini SDK, no login, and no API keys stored inside the app or repository.
- **Least-privilege permissions:** Uses Android Photo Picker (`PickVisualMedia`) and `FileProvider` camera capture without requesting broad storage access.

---

## Automated Versioning & GitHub Releases

The workflow at `.github/workflows/build-apk.yml` automatically:

1. Reads `versionName` and `versionCode` directly from `app/build.gradle.kts` (single source of truth).
2. Runs `./gradlew :app:testDebugUnitTest`.
3. Builds `./gradlew :app:assembleDebug`.
4. Renames the APK to `Test-Yourself-v<versionName>-build<versionCode>.apk` and generates a `.sha256` checksum.
5. Extracts matching release notes from `CHANGELOG.md` and appends build metadata.
6. Uploads the versioned APK, checksum, and unit test reports as workflow artifacts.
7. Publishes or updates the GitHub Release on pushes to `main`, pushes to `v*` tags, or manual `workflow_dispatch` runs (with optional `create_release` and `prerelease` flags).

### How to Cut a New Release

1. Bump `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Add a matching `## [<versionName>] - YYYY-MM-DD` section at the top of `CHANGELOG.md`.
3. Commit and push to `main` (or push tag `v<versionName>`).

GitHub Actions handles building, testing, renaming, checksum generation, and publishing the release automatically.

---

## Tech Stack

- **Language & UI:** Kotlin `2.4.21`, Jetpack Compose (BOM `2026.06.01`), Material 3, Navigation Compose
- **Local Storage:** Room `2.7.0`, DataStore Preferences `1.1.7`
- **OCR:** Tesseract4Android `4.9.0` (bundled `ben.traineddata` + `eng.traineddata`), Google ML Kit Text Recognition `16.0.1`
- **Networking:** Retrofit `2.12.0`, OkHttp `4.10.0`, Moshi `1.15.2`
- **Build & Tooling:** AGP `9.1.1`, KSP `2.3.14`, JDK 21 (source/target compatibility Java 11), `compileSdk`/`targetSdk` 37, `minSdk` 24
- **Testing:** JUnit 4, Robolectric `4.16.1`, Coroutines Test, MockWebServer

---

## Local Build & Tests

No `local.properties` file or signing keystore is required for debug builds.

```bash
# Run unit & Robolectric tests
./gradlew :app:testDebugUnitTest

# Build debug APK
./gradlew :app:assembleDebug
```

The generated APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

---

## Changelog

See [CHANGELOG.md](CHANGELOG.md) for full release notes and version history.
