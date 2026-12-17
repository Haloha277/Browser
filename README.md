# IFIE Browser

Native Android browser project, built with Kotlin and Android WebView.

## Current milestone
Chrome-inspired browser MVP:
- Address/search bar with search-query detection
- Local WebView browsing
- Back, forward, reload, home
- Multiple tabs (independent WebViews)
- Tab switcher and close tabs
- Download handling through Android DownloadManager
- Basic browser menu and private-session entry point
- Gradle APK copy + validation pipeline

## Build
Use Android Studio or run:

```bash
gradle assembleDebug
```

The Gradle build finalizer copies a successful debug APK to:

`build-outputs/app-debug.apk`

and validates that the file exists and is non-empty.

## Security notes
IFIE uses Android WebView locally. It does not proxy every visited page through a server. HTTPS is preferred, mixed content is blocked, and WebView Safe Browsing is enabled where supported.
