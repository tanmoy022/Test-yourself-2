# Changelog

All notable changes to **Test Yourself** are documented in this file.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project uses [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.1.0] - 2026-12-26

### Added
- **Offline Bengali & English OCR (Tesseract 4 LSTM):** Integrated `tesseract4android:4.9.0` with bundled `ben.traineddata` and `eng.traineddata` assets so both Bengali and English pages work offline without manual downloads.
- **OCR Language & Engine Selector:** Added quick chips in the Scanner to switch between **বাংলা + EN** (Tesseract, default), **বাংলা** (Tesseract), **EN (ML Kit)** (Latin script only), and **EN (Tesseract)**.
- **Non-Destructive Contrast Preprocessing:** Added a **Contrast** toggle using row-buffered BT.601 grayscale + gentle contrast boost (`enhanceBitmapForOcr`) to suppress shadows and tinted paper while keeping the original color preview untouched.
- **OCR Quality & Review Safeguards:**
  - Displays engine name, language label, and confidence percentage above extracted text.
  - Shows an amber warning when confidence is low or when a full-size page yields suspiciously few words.
  - Added a pinch-to-zoom **Original** comparison dialog so users can inspect the untouched scan beside extracted text.
  - Added a required **“I reviewed and approve this extracted text”** checkbox that gates **Generate MCQs** and resets on every new OCR extraction.
- **Dynamic Version Info in Settings:** Settings now reads `BuildConfig.VERSION_NAME` and `BuildConfig.VERSION_CODE` directly from `app/build.gradle.kts`.
- **Automated Versioned Releases:** Updated `.github/workflows/build-apk.yml` to rename APKs as `Test-Yourself-v<version>-build<code>.apk`, generate `.sha256` checksums, extract release notes from `CHANGELOG.md`, upload artifacts, and publish/update GitHub Releases automatically.
- **Expanded Tests:** Added `OcrReadingOrderTest` plus Bengali Unicode, duplicate-hash, contrast preprocessing, language-switching, low-confidence warning, and approval-gate tests (39 unit/Robolectric tests total).

### Changed
- Raised OCR image decode and PDF rendering resolution cap from `2048px` to **`3200px`** (`OCR_MAX_DIMENSION`, PDF scale cap `4x`) to preserve small printed fonts and fine Bengali *matras*/conjuncts.
- Added band-based reading-order assembly (`OcrReadingOrder`) for stacked paragraphs, unsorted lines, and two-column layouts.
- Updated OpenRouter MCQ generation prompt to keep Bengali source text questions in Bengali while preserving dates, names, numbers, and technical terms.

### Fixed
- **Image Upload Error (`"Could not open the selected image"`):** Implemented single-pass `content://` URI copying into private cache, `openFileDescriptor()` fallback, magic-byte validation for JPEG/PNG/WebP, software `ImageDecoder` fallback, and persistent `FileProvider` camera target handling across activity recreation.
- **Bengali Duplicate Detection Bug:** Fixed `OcrTextProcessor.normalizeForDuplicateCheck` so Unicode letters, marks/matras, and digits (`[^\p{L}\p{M}\p{N}\s]`) are preserved instead of stripping Bengali characters.
- **GitHub Actions Android SDK Failure:** Upgraded `android-actions/setup-android` to `@v4` with explicit valid packages (`platform-tools`, `platforms;android-37.0`, `build-tools;37.0.0`), removing the obsolete `tools` package.

### Known Notes
- Native Tesseract recognition accuracy on real printed Bengali and English page photos should be verified on a physical Android device (automated tests run via Robolectric without an emulator or native `tesseract` CLI).

## [1.0.0] - 2026-12-26

### Added
- Initial **Test Yourself** Android app built with Kotlin, Jetpack Compose, and Material 3.
- Six core sections: **Home**, **Scanner**, **My Questions**, **Exam**, **Exam History**, and **Settings**.
- Camera capture, Gallery Photo Picker, PDF page import, rotation, cropping, and editable extracted text review.
- **OpenRouter AI** integration via Cloudflare Worker endpoint (`https://testyourself.akash065056.workers.dev/chat`) with strict JSON parsing, validation, and duplicate filtering (no Firebase, Gemini, or embedded API keys).
- Offline-first **Room** database and **DataStore** preferences for saved questions, exam history, and defaults.
- Three dark themes (**Black + White** default, **Black + Lavender**, **Dark Baby Pink**), bundled **Space Grotesk** and **Inter** fonts, and a custom adaptive launcher icon.
- Initial GitHub Actions debug APK workflow.
