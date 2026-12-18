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


## IFIE 0.4.0

- Rebuilt the new-tab experience as a scrollable dashboard with a gradient hero, speed dial, bookmarks, and recent pages.
- Floating navigation bar can be dragged vertically and its position is saved locally.
- Native Android WebView engine with JavaScript, DOM storage, Safe Browsing, downloads, history, bookmarks, and desktop mode.
- Debug APK is copied to `build-outputs/app-debug.apk` and validated in CI before upload.


## IFIE 0.7.0

- Full-height settings panel with persistent JavaScript, Safe Browsing, and third-party cookie controls.
- Clear browsing data action clears WebView cache, form data, cookies, and local history while preserving bookmarks.
- Opera-inspired quick tools bottom sheet and Material navigation icons.
- Visual two-column tab overview, scrollable home dashboard, and draggable floating navigation bar.


## IFIE 0.8.0

- Address-bar suggestions search saved bookmarks and recent history as the user types.
- Suggestions open the selected page directly, and the address field has a one-tap clear action.


## IFIE 0.9.0

- Full-screen searchable bookmarks and history libraries.
- Remove individual saved/visited pages or clear the complete history list.
- Bookmarks are preserved when browsing data is cleared.
