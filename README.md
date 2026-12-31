# Prism Browser, modifications from the upstream Petal Browser
<picture>
  <source
    media="(prefers-color-scheme: dark)"
    srcset="./assets/banner-dark.png"
  >
  <source
    media="(prefers-color-scheme: light)"
    srcset="./assets/banner-light.png"
  >
  <img
    src="./assets/banner-light.png"
    alt="Prism Browser"
    width="100%"
  >
</picture>
Prism is a heavily customized derivative of [Petal Browser](https://github.com/shreyagarwal72/petal), an Android browser built on Firefox GeckoView and Jetpack Compose. It preserves the upstream browser engine and most core browsing features, but this fork has a different brand, privacy defaults, permission set, and simplified UI.

> Status: this is a development build/experimental fork. Several screens and features were removed or disabled, and runtime behavior should be verified on a clean install.

## Branding

- Visible app name changed from **Petal** to **Prism**.
- Launcher artwork replaced with the new Prism image.
- Default and alternate launcher aliases/resources were updated toward the Prism icon.
- Several visible resource strings and comments were renamed.
- Internal package names, classes, resources, assets and extensions that still contain `Petal` are legacy identifiers and may not match the visible brand.

## UI and navigation changes

- Removed the Petal/Prism home header in the targeted home-screen layout.
- Removed the home greeting/tagline block.
- Removed News/Top Stories from the home screen.
- Removed visible AI sparkle/search controls and the AI bottom-navigation entry.
- Removed several AI address-bar/menu/settings entry points.
- Simplified bottom navigation spacing.
- Simplified Tab Manager:
  - Removed the top Tab Manager header/title and the upper Regular/Groups/Incognito/search controls.
  - Removed pull-to-reveal Closed Tabs Vault UI.
  - Added a split-button menu for the Incognito and Tor-route actions where implemented.
- Simplified Settings:
  - Removed support/development carousel and categories heading.
  - Removed category descriptions and some header/search actions.
- Simplified Overflow Menu:
  - Removed top icon row.
  - Removed New Tab/New Incognito and shield/HUD entries.
  - Removed History and Delete Browsing Data entries.
- Simplified Bookmarks:
  - Solid-black background.
  - Header removed.
  - Reading List selector removed.
  - Search retained; empty-state retained.
- Simplified Downloads:
  - Solid-black background.
  - Header replaced with a back arrow and “Downloads” text.
  - Paste-links/import UI removed.
  - Sort/settings/top tab controls removed.
- Removed startup launch splash/overlay behavior and launch ripple from the normal app-start path.
- Changed splash themes/icons toward a static/no-animation launcher presentation.
- Removed optional scanner/Lens/QR, AI chat/research, offline game, torrent/external-download handoff, PDF text-editing, developer/storage panels, and home-screen widget features.
- Removed the in-app wallpaper pickers and widget-specific accessibility/live-wallpaper services.
- Kept GeckoView browsing, regular PDF viewing/annotation/printing, PWA support, and Reader View.

## Search and browsing behavior

- DuckDuckGo is the source default in the modified preference fallbacks.
- Live/remote search suggestions default to off.
- Search-suggestion UI and related engine-suggestion presentation are removed/disabled in targeted omnibox code.
- Clipboard-paste action and browsing-history/recent-search sections were removed or disabled from the targeted omnibox surface.
- Automatic home shortcuts synthesized from browsing history/top-visited sites were removed.
- Searches/pages are no longer used to synthesize home-screen shortcuts in this pass.

## Privacy and security defaults

The development fork includes a strict/default-hardened privacy configuration:

- Strict privacy profile default.
- Ad/tracker blocking enabled.
- Strict Enhanced Tracking Protection.
- Third-party cookie blocking and Total Cookie Protection/session partitioning enabled.
- Fingerprinting protection enabled.
- Canvas letterboxing enabled.
- Bounce-tracking protection enabled.
- Referrer trimming and query stripping.
- GPC/DNT enabled.
- WebRTC protection enabled.
- HTTPS-only enabled in strict-profile defaults.
- RFP/resist-fingerprinting preferences and hardware/sensor API restrictions.
- Tracking/cryptomining protections.
- Removed page-wide media stream sniffing and the bundled yt-dlp/Python/FFmpeg extraction engine.
- External download managers no longer receive browser session cookies; in-app downloads still use GeckoView's own download pipeline.
- Live remote search suggestions disabled.
- WebGL disabled in strict/reset defaults.
- DRM and login autofill disabled in recommended/reset defaults.
- Shortcut/favicon fetching disabled in recommended/reset defaults.
- Normal navigation history and tab sessions are not persisted; recently closed tabs remain available only until the app process ends.
- The global browsing-history screen, suggestions, recording and backup category are removed. Existing local history/search records are purged once; active tabs keep their normal Back/Forward navigation.
- The browser password manager and login Autofill are removed. The upgrade migration deletes locally saved vault/Gecko login data; copies in user-created backup files are not changed.
- Cookie clearing on app exit is enabled by default and affects cookies only, not cache, tabs or site storage. It can sign users out; force-stops or crashes can interrupt cleanup.
- Folder sync pauses while clear-on-exit is enabled.
- Private DNS remains off by default.
- Tor/Orbot route remains off by default.
- Android cloud backup and configured device-transfer rules exclude app data. New manual exports omit global browsing history, but can include tab sessions when selected; exports remain unencrypted, and previously exported files are not erased. OEM transfer behavior may vary.

These are preferences and application code, not a guarantee of anonymity or of every preference being supported/applied by the installed GeckoView build.

## Tor/Orbot

- An optional local SOCKS/Orbot route was added to settings/tab surfaces.
- Tor routing is disabled by default.
- This is an external proxy route, not a bundled Tor transport and not equivalent to Tor Browser anonymity/isolation.
- Requires an external Tor SOCKS provider and runtime validation.

## Permissions

The manifest was narrowed compared with upstream. This build removes declarations for:

- Camera
- Microphone/record audio and modify-audio settings
- Fine/coarse location
- System-alert overlay
- Broad external-storage/all-files access
- Wi-Fi/Bluetooth
- Battery optimization override
- Samsung Internet blocker permission

Browser-essential permissions retained include network access, notifications and selected download/media/biometric/update-related permissions.

Camera/lens, voice search, geolocation and all-files workflows may be unavailable or require graceful fallbacks.

## Setup

- The in-app first-run/setup overlay was removed from the root app composition.
- Setup-related code remains in the repository but is no longer mounted on normal startup.
- Setup screens and related source files have been removed; existing user preferences remain unchanged.

## Engine

- Still uses Mozilla GeckoView/Android Components, not Chromium.
- No Rust rewrite was performed.
- The fork remains Kotlin/Jetpack Compose/Android.

## Animation and performance work

- Increased bar-collapse reveal/show thresholds to require more deliberate scrolling.
- Changed tab hero morph timing toward shorter deterministic curves.
- Added staged tab-close/fade work intended to reduce the tab return glitch.
- Gated/removed some startup-heavy work:
  - Liquid-glass cold-start wallpaper rebake removed.
  - Apple Duo fold effects and their sensor/shader setup removed.
  - Remote search suggestions disabled.
- Startup splash/overlay animation removed or disabled in normal app-start code.
- Full runtime performance and animation verification is still needed.

## Known caveats

- Existing saved preferences can override fresh defaults.
- Android launcher caches/alternate app-icon aliases may require a clean install/re-add/reboot.
- Internal package/class/resource names and many comments/assets still use `Petal`.
- Removing permissions can break features not guarded for permission denial.
- Privacy settings may depend on GeckoView preference support and profile/user.js application.
- Tab, splash and icon behavior should be verified from a clean install on the target phone.
- The browser password vault and login Autofill have been removed, and an upgrade migration deletes local saved-password data. Device verification of the migration and Android Autofill settings cleanup is still pending; previously exported files are unaffected.
- A diff-level static bug review found no other significant issues in the reviewed changes. This was not an exhaustive whole-repository or runtime audit.
- Removing the media scanner also removes its extension-driven reader/PWA prompts; normal website media playback remains in GeckoView.
- Startup database compaction and temporary-file sweeps no longer run on every launch; this is intended to reduce launch-time storage contention, but needs on-device timing and memory verification.

## Building

Open the repository in Android Studio or use:

```bash
export ANDROID_HOME=/path/to/Android/Sdk
export ANDROID_SDK_ROOT="$ANDROID_HOME"
./gradlew :app:assembleDebug
```

The ARM64 debug APK is typically produced at:

```text
app/build/outputs/apk/debug/app-arm64-v8a-debug.apk
```
