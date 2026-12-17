# IFIE Browser

IFIE is a native Android browser MVP built with Kotlin and Android System WebView.

## Features

- Chrome-inspired new-tab homepage with Google search and quick-access sites
- Address bar with URL detection and Google search fallback
- Independent WebView tabs with tab switching and closing
- Back, forward, home, reload, and page-loading progress
- Persistent bookmarks and browsing history
- Desktop-site user-agent mode
- Page sharing and link copying
- Download handling through Android DownloadManager
- HTTPS security indicator, Safe Browsing where supported, and mixed-content blocking
- Gradle APK copy task and standalone APK integrity validation

## Build

Requirements: JDK 17, Android SDK platform 35, Android build-tools 35.0.0, and Gradle 8.9.

```bash
gradle --no-daemon :app:assembleDebug
python3 scripts/validate-apk.py build-outputs/app-debug.apk
```

A successful `assembleDebug` finalizes by copying the generated binary to `build-outputs/app-debug.apk` and validating that it exists and is non-empty. The standalone script also checks that the APK is a readable ZIP archive containing the Android manifest and DEX bytecode.

## Architecture and security

The browser renders pages locally with Android System WebView. It does not route visited pages through an IFIE server. JavaScript and DOM storage are enabled for modern websites. File/content URL access is disabled, mixed content is blocked, and WebView Safe Browsing is enabled on supported Android versions.

Bookmarks and browsing history are stored locally in app preferences. Clearing history removes the saved history list; it does not clear cookies or website storage.
