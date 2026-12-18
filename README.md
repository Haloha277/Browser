# IFIE Browser

IFIE is a native Android browser built with Kotlin, Jetpack Compose, and Android System WebView. The interface is dark-first, with a scrollable start page, floating navigation, visual tabs, and dedicated browser libraries.

## Release

- **Version:** 1.0.0
- **Application ID:** `com.ifie.browser`
- **Minimum Android:** 7.0 (API 24)
- **Target / compile SDK:** 35
- **Language:** Kotlin
- **UI:** Jetpack Compose + Material 3
- **Web engine:** Android System WebView
- **Java target:** 17

## Features

### Browsing
- Address bar supports direct URLs and Google search fallback.
- Suggestions from saved bookmarks and recent browsing history.
- Back, forward, home, reload, and page-loading progress.
- HTTPS indicator, Safe Browsing where supported, blocked mixed content, and restricted local file/content access.
- Desktop-site user-agent mode.
- Android DownloadManager integration.
- Share and copy current page links.

### Start page and navigation
- Scrollable start page with gradient hero and Speed Dial shortcuts.
- Bookmark and recently visited sections.
- Floating bottom navigation with Material icons.
- Bottom navigation can be dragged vertically; position is persisted.
- Quick tools bottom sheet for common browser actions.

### Tabs and libraries
- Multi-tab sessions.
- Visual two-column tab overview with active-tab indicator and close actions.
- Full-screen searchable bookmarks and history.
- Remove individual entries or clear all history.
- Bookmarks remain when browsing data is cleared.

### Settings and privacy
- Persistent JavaScript preference.
- Safe Browsing preference on supported Android versions.
- Third-party cookie preference.
- Clear browsing data: WebView cache, form data, SSL preferences, cookies, Web Storage, and local history.

## Build

Requirements:
- JDK 17
- Android SDK Platform 35
- Android Build Tools 35.0.0
- Gradle 8.9

Build a debug APK:

```bash
gradle --no-daemon :app:assembleDebug
```

Gradle copies the result to:

```
build-outputs/app-debug.apk
```

Validate the APK archive:

```bash
python3 scripts/validate-apk.py build-outputs/app-debug.apk
```

The validator checks that the APK exists, is a valid ZIP archive, contains `AndroidManifest.xml` and `classes.dex`, and has no corrupt ZIP entries.

## Continuous integration

GitHub Actions runs on pushes and pull requests to `main`, and can be started manually. The workflow:
1. Sets up JDK 17 and Android SDK 35.
2. Builds `:app:assembleDebug`.
3. Copies the APK to `build-outputs/app-debug.apk`.
4. Validates the copied APK.
5. Uploads the APK as the `IFIE-debug-apk` artifact.

## Project layout

- `app/src/main/java/com/ifie/browser/MainActivity.kt` — Compose UI, WebView lifecycle, tabs, browsing, settings, and persistence.
- `app/src/main/res/` — Android resources and launcher icon.
- `app/build.gradle` — Android configuration and APK copy/validation tasks.
- `build.gradle`, `settings.gradle`, `gradle.properties` — root Gradle configuration.
- `.github/workflows/build.yml` — CI build and artifact workflow.
- `scripts/validate-apk.py` — APK archive validation.

## Scope

IFIE 1.0.0 is an initial usable browser release. It uses the Android System WebView supplied by the device; rendering behavior and refresh rate depend on the installed WebView version, device hardware, and display settings. Opera is a visual/interaction reference only; IFIE uses its own name and assets.
