# IFIE Browser

Modern Android browser built with Kotlin, Jetpack Compose, and Android System WebView.

## Current release

- Version: 0.3.0
- UI: Jetpack Compose, dark theme, floating browser controls.
- Engine: Android System WebView.
- Minimum Android: API 24.
- Compile SDK: 35.

## Current features

- Compose browser interface and Speed Dial homepage.
- Address/search field with Google search fallback.
- Multi-tab sessions and visual tab switcher.
- Back, forward, home, reload, and progress indicator.
- Persistent bookmarks and browsing history.
- Desktop-site toggle.
- DownloadManager integration.
- Share and copy page links.
- Adjustable bottom bar lift.
- Edge-to-edge layout with Android navigation-bar insets.
- HTTPS indicator, Safe Browsing where supported, blocked mixed content, and disabled local file/content access.

## Build and validate

Run: gradle --no-daemon :app:assembleDebug

The Gradle build copies the APK to build-outputs/app-debug.apk. GitHub Actions validates the APK ZIP structure and required Android entries.
