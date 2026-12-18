# WebView

The browser interface uses a colorful purple-and-cyan theme with rounded navigation controls and highlighted active tabs.

Standalone Android browser extracted from Simple's Android `open browser` runtime.

## Features
- Independent Android app and launcher icon; package ID `com.kenny.webview`.
- Multiple tabs, tab switching, new/close tab, back/forward/reload/home.
- Address bar with normal HTTP/HTTPS navigation and search.
- `wp:` internal addresses: `wp://home`, `wp://extensions`, `wp://profiles`, and `wp://<shortcut-id>`.
- Web Profiles (`.wp`) with home page, search URL, shortcuts, extension scripts, and browser settings.
- Imports a .wp file through the app menu and activates it as `WP/active.wp`.
- Imports local HTML pages.
- Saves and restores open tabs.
- Carries over all browser shortcuts from Simple's SPROF, including Artist Block, ALF sandwich, and Uzi's sandwich question.

## Web Profile format

See `app/src/main/assets/default.wp`. The top-level format must be `WEB_PROFILE`. `shortcuts` entries have `id`, `title`, optional `trigger`, and HTML content. Addresses use `wp://<id>`. Extensions are entries in `extensions` with `id`, `name`, `enabled`, and a JavaScript `script` injected after page load.

Extensions execute JavaScript in pages when enabled. Only import WP files you trust.

## Build

Open `app` in Android Studio or use Gradle 8.13+ with Android Gradle Plugin 8.13.2:

```sh
gradle assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`
