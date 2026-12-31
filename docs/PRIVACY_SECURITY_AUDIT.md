# Prism Privacy & Security Audit

**Audit date:** 2026-12-31  
**Scope:** Source review and targeted local changes. No Android device, release credentials, or remote CI run was available.

## Summary

The code has meaningful GeckoView privacy controls, but some privacy claims exceed what the current storage and lifecycle code guarantees. The browser password manager and login Autofill have been removed; an upgrade migration deletes locally stored vault and Gecko login data. Global browsing-history recording and surfaces are removed, while active tabs retain ordinary Back/Forward navigation. Clean-exit cookie clearing defaults on and clears cookies only. Manual JSON backups remain unencrypted, user-created backup files are not changed, and abrupt process termination can still interrupt cleanup.

This audit makes targeted changes to remove persisted search/history/session data, exclude app data from Android backup rules, sanitize diagnostic URLs, disable live logging in release builds, fail closed when a selected SOCKS route cannot be configured, prevent two out-of-Gecko request paths from bypassing that route, and harden release signing/CI. The user chose the sign-out tradeoff of clearing cookies on a clean exit by default; force-stops and crashes remain best-effort only.

## Password-manager removal

The prior release contained a password-vault activity and an Android Autofill service. Both have been removed, along with password backup/sync UI. A one-time startup migration deletes local vault files, Gecko login storage, and the old Keystore alias; the migration has not been verified on a physical device. Copies in user-created backup files are outside app storage and are not modified.

## A. Checklist status matrix

Status definitions: **Implemented** means code is present; it does not imply device verification. **Partial** means code exists but has material gaps. **Unverified** means the required runtime/device test was not performed.

### P0 — Verify current protections

| Checklist item | Status | Evidence |
|---|---|---|
| Global search terms and browsing history are not persisted | **Implemented; runtime verification pending** | History UI, omnibox suggestions, and visit recording are removed. A one-time migration purges Places/legacy history and stored search terms. Per-tab navigation remains available in the active session. |
| Cookies clear on a clean app exit | **Partial / high risk** | Cookie clearing defaults on and is independent of cache, tabs, and site storage. Exit cleanup waits for Gecko/storage completion; failures retain dirty/pending markers for startup/WorkManager retry. A crash, force-stop, or power loss can interrupt cleanup and has not been device-tested. |
| Complete site-data clearing | **Partial** | [PetalCacheManager.kt](../app/src/main/java/com/petal/browser/unit/PetalCacheManager.kt) maps cache, DOM storage, cookies, auth sessions, permissions, and site settings to Gecko flags and has a per-site path. No clean-device tests confirm LocalStorage, IndexedDB, Cache Storage, service workers, permissions, or data re-creation by open tabs. |
| Supported GeckoView `StorageController` APIs and flags | **Partial** | [PetalGeckoRuntime.kt](../app/src/main/java/com/petal/browser/engine/gecko/PetalGeckoRuntime.kt) calls `StorageController` and reports its asynchronous result through exit cleanup. Gradle pins GeckoView Beta `161.0.20261118090429`; no device test against that runtime or open-session clearing test was performed. |
| Private/normal data separation and restore | **Partial** | Normal tab session writes/restores are disabled; prior session files, backups, legacy session preferences, tab metadata, thumbnails, and recently-closed records are purged. Private data disposal remains GeckoView-owned. No on-device isolation test was performed. |
| ETP, partitioning, query stripping, bounce tracking, RFP, WebRTC, HTTPS-only, blocker apply at runtime | **Partial / unverified** | [PetalGeckoRuntime.kt](../app/src/main/java/com/petal/browser/engine/gecko/PetalGeckoRuntime.kt) configures ETP, cookie behavior, HTTPS-only and WebRTC prefs; [PetalPrivacyHardening.kt](../app/src/main/java/com/petal/browser/privacy/PetalPrivacyHardening.kt) writes query-stripping and fingerprinting prefs. Some settings use reflection or `user.js`; runtime acceptance/effectiveness and blocker counts were not measured. |
| Saved preferences do not override fresh privacy defaults | **Partial** | Explicit saved settings are respected, and `resetPrivacyToRecommended` writes a strict profile in [SettingsRepositoryImpl.kt](../app/src/main/java/com/petal/browser/data/repository/SettingsRepositoryImpl.kt). Clean installs now default clear-on-exit and cookie clearing on; explicit user opt-outs remain respected. Clean-install behavior is not device-tested. |

### P1 — Network privacy and failure safety

| Checklist item | Status | Evidence |
|---|---|---|
| DNS, WebRTC, IPv4/IPv6, captive portal, background-connection leaks | **Unverified** | Gecko recursive DNS is set to `TRR_MODE_OFF`; OS DNS/VPN behavior is therefore relevant. WebRTC restrictions are configured through Gecko prefs. No IPv4/IPv6, VPN, captive-portal, network-transition, or packet-capture tests were run. |
| HTTPS-only and certificate errors | **Partial** | HTTPS-only is configured in [PetalGeckoRuntime.kt](../app/src/main/java/com/petal/browser/engine/gecko/PetalGeckoRuntime.kt). No custom certificate-proceed override was found in the reviewed Gecko delegates; behavior is otherwise GeckoView-owned and was not tested with an invalid certificate. |
| Optional Tor/Orbot route has no direct fallback | **Partial** | The SOCKS host/port are validated and config-write failure now aborts runtime creation instead of clearing the config path. PWA fetch and download filename HEAD lookups avoid non-Gecko fallback while the route is selected. Other app networking paths have not been exhaustively audited. |
| Orbot route is not represented as Tor Browser anonymity | **Implemented in documentation/UI** | The Privacy settings label and [README.md](../README.md) now state that this is a local GeckoView SOCKS route, not Tor Browser, and that some app features may connect directly. |
| DoH interaction with Android Private DNS, VPNs, and proxy | **Missing as an app feature; documented limitation** | The app’s DoH controls/modules were removed in prior cleanup. DNS uses the system-configured resolver unless GeckoView traffic is routed through the SOCKS proxy. No claim of leak prevention is made. |
| Outbound connections and telemetry inventory | **Partial** | No analytics/Firebase SDK or first-party browsing service was found in the reviewed app code. User browsing, Mozilla extension/services, optional sync/AI, and user-submitted reports still create network requests. A complete endpoint inventory and traffic capture remain outstanding. |

### P1 — Engine and app security

| Checklist item | Status | Evidence |
|---|---|---|
| GeckoView/Android Components update workflow and dependency scanning | **Implemented in CI configuration; not remotely validated** | Added weekly Gradle, Cargo, and GitHub Actions Dependabot updates plus PR dependency review in [.github/dependabot.yml](../.github/dependabot.yml) and [.github/workflows/android_build.yml](../.github/workflows/android_build.yml). No Dependabot or CI run was performed here. |
| Third-party SDKs, extensions, Rust modules, unused dependencies | **Partial** | Version inventory is in [app/build.gradle](../app/build.gradle); the app includes GeckoView/Android Components, AndroidX, OkHttp, Hilt, a Rust/WASM blocker, and WebExtensions. A component-by-component license, vulnerability, and unused-dependency review is not complete. |
| Release signing, update verification, provenance, key handling | **Partial** | Release publication now requires configured signing secrets; PRs use the debug keystore and cannot publish. APK provenance attestation is configured. No release APK was built, no signing key was available for continuity checks, and no store/update installation test was performed. The in-app updater was removed earlier; Android package installation verifies APK signatures. |
| Exported components, intents, URI handling, downloads, external launches, native bridges | **Partial / needs deeper review** | Exported browser/viewer/custom-tab/PWA components and permission-protected services are declared in [AndroidManifest.xml](../app/src/main/AndroidManifest.xml). The `FileProvider` is non-exported, but [provider_paths.xml](../app/src/main/res/xml/provider_paths.xml) grants broad root paths for external storage, files, and cache. URI callers and native bridges were not exhaustively tested. |
| Production builds are non-debuggable and do not log sensitive values | **Partial** | Live diagnostic server/file/logcat capture is now debug-build-only and opt-in; Gecko console and remote debugging are tied to the debuggable flag. URL-like values are redacted in app logs/crash reports/diagnostic exports, and direct URL-bearing navigation logs were removed. A release APK was not built or inspected. |
| Sensitive local data encryption and Android backups | **Partial** | The browser credential vault has been removed; the upgrade migration deletes its local files and old Gecko logins. Android backup is disabled and cloud/device-transfer rules exclude app data in [AndroidManifest.xml](../app/src/main/AndroidManifest.xml) and the two backup XML rules. Browser profile data is not app-level encrypted; manual JSON backups remain unencrypted. New backups omit global browsing history but can include selected tab sessions; old backup files are not removed. |
| Permissions match supported features and fail gracefully | **Partial** | Camera, microphone, and location permissions are not declared; the privacy policy now says those web workflows may be unavailable. Media-read permissions remain. `QUERY_ALL_PACKAGES` is removed by the manifest merge directive; actual permission-denial UX still needs device testing. |

### P2 — Tracking and fingerprinting

| Checklist item | Status | Evidence |
|---|---|---|
| Measure trackers, pixels, URL parameters, bounce redirects, CNAME trackers, false positives | **Unverified** | Blocker and bounce/de-AMP code exist, but no controlled request corpus, CNAME test, false-positive analysis, or site compatibility run was performed. |
| Trusted filter-list update process and per-site exceptions | **Partial** | In-app remote filter fetching was removed; bundled/local rules and per-site settings remain. CI refreshes redirect resources from upstream branches with `continue-on-error` and no pinned source revision; no signed list update/integrity workflow is established. |
| Validate canvas, WebGL, AudioContext, fonts, size, timezone, language, hardware, timing, UA | **Unverified** | Hardening prefs and letterboxing exist in [PetalPrivacyHardening.kt](../app/src/main/java/com/petal/browser/privacy/PetalPrivacyHardening.kt); no fingerprint test suite or cross-API consistency measurements were run. |
| Consistent defenses rather than random per-user spoofing | **Partial** | Reviewed code uses stable profile preferences; no random per-user spoofing path was identified. Consistency and uniqueness relative to GeckoView/Android users remain unmeasured. |
| Regression tests and common site breakage | **Partial** | Focused unit tests were added and passed. No browser-level privacy regression or compatibility suite exists; the full current unit suite has failures (see verification). |

### P2 — Storage and session isolation

| Checklist item | Status | Evidence |
|---|---|---|
| Isolated temporary identities with separate cookies/storage/permissions/tab state | **Partial** | Private sessions use Gecko private mode and are excluded from any tab persistence. No separate Gecko runtime/profile or runtime isolation test was established. |
| Per-site clearing and clear-on-exit controls | **Partial** | Per-site clearing remains; clear-on-exit defaults on and clears cookies only. Async completion is propagated through [PetalCacheManager.kt](../app/src/main/java/com/petal/browser/unit/PetalCacheManager.kt) and [PetalBrowserUtils.kt](../app/src/main/java/com/petal/browser/unit/PetalBrowserUtils.kt). Folder sync pauses while clear-on-exit is enabled. |
| Cleanup survives crashes without deleting retained data | **Partial / high risk** | Failed/incomplete cleanup leaves retry markers and the WorkManager worker waits for Gecko completion. A force-stop, crash, or reboot can still interrupt the operation; race testing is still required. |
| Per-site permissions, temporary grants, per-site JavaScript | **Partial** | Gecko site-permission components and a permission delegate are present. A complete user-facing revoke/temporary-grant workflow and per-site JavaScript control were not verified. |

### P3 — Transparency and UX

| Checklist item | Status | Evidence |
|---|---|---|
| Privacy dashboard with verified blocked-request metrics | **Partial** | The ad blocker exposes a local blocked counter and settings display it; correctness/persistence are not validated. Live diagnostics are not a privacy dashboard. |
| Emergency clearing, exceptions, tradeoff explanations | **Partial** | A New Identity/panic clear and local exceptions exist. Clear-on-exit, persistence, and proxy limitations are not yet explained consistently across all settings. |
| Honest network/storage/retention policy | **Partial** | [PRIVACY_POLICY.md](../PRIVACY_POLICY.md) and [README.md](../README.md) disclose removal of global history and local password storage, default cookie-only clean-exit clearing, manual backup limits, backup exclusions, and SOCKS-route limits. An endpoint-by-endpoint network inventory remains open. |
| Minimal accessible UI and startup/memory/tab benchmarks | **Unverified** | No accessibility audit or device performance benchmark was run. |

## B. Prioritized implementation plan

| Priority | Work | Effort / risk | Dependency |
|---|---|---|---|
| P0 | Disable persistent normal history/session state, purge old records, and keep recently closed tabs memory-only. | Implemented; reopening tabs after process restart is intentionally unavailable | Device verification remains |
| P0 | Default clean-exit cleanup and cookie clearing on; await Gecko completion and preserve retry markers on failure. | Implemented; may sign users out, and folder sync pauses while enabled | Test clean exit and interruption on the bundled GeckoView version |
| P0 | Device-test site-data flags and private/normal isolation with open and closed tabs. | Medium / medium compatibility risk | Android test device and controlled sites |
| P1 | Complete app-level network inventory and proxy failure tests (including non-Gecko download/PWA/extension paths, IPv4/IPv6, VPN and DNS). | Medium / high privacy impact | Orbot/proxy test device and network capture |
| P1 | Review exported activity intent parsing and narrow `FileProvider` roots only after mapping every share/download caller. | Medium / medium compatibility risk | URI-focused test matrix |
| P1 | Run release CI with valid signing secrets, verify certificate continuity, inspect debuggability, and verify the attestation. | Small / high release risk | Repository signing secrets and GitHub Actions |
| P2 | Pin/verify blocker-resource update inputs and add tracker/false-positive/compatibility regression tests. | Medium / medium breakage risk | Deterministic fixtures and controlled sites |
| P2/P3 | Measure fingerprint consistency, audit permission denial UX, validate dashboard counts, and benchmark on GrapheneOS/standard Android. | Large / medium compatibility risk | Physical devices and repeatable baselines |

## C. Changes made in this audit

- Removed writes to the dedicated recent-search preference store and purged legacy search/dismissed-suggestion keys on startup.
- Removed global history recording, listing, omnibox suggestions, and backup/sync support; purged existing Places history and stored search terms. Per-tab Back/Forward remains available in open tabs; recently closed entries remain in memory only.
- Enabled cookie-only clear-on-exit by default. Exit cleanup waits for asynchronous Gecko/cache completion and preserves dirty/pending markers for retry on failure; folder sync is paused while this setting is active.
- Removed the password manager and login Autofill, plus password backup/sync surfaces. Added a one-time migration to delete local saved-password data; device verification remains outstanding.
- Excluded app data from Android cloud-backup and device-transfer rules; documented that manual JSON backups remain unencrypted.
- Made live logging opt-in and debug-only, removed wildcard CORS from its loopback server, removed direct URL-bearing logs, and sanitized URLs in diagnostics/crash reports.
- Validated SOCKS host/port configuration and aborts Gecko startup rather than silently reverting to direct traffic; skips two known out-of-Gecko request paths while the route is selected.
- Added unit tests for SOCKS config validation, legacy search-term removal, and diagnostic URL redaction.
- Updated release CI to run focused privacy, cache/session, and history-wiring tests; use a debug key for PR validation; reject missing release signing secrets for publishing; separate publication permissions; add provenance attestation; and configure dependency review/Dependabot.
- Updated the README and both privacy-policy pages to reflect retention, cookie cleanup, backup, permission, and proxy limitations.

No commits were created. The worktree already contains extensive unrelated modified/deleted files from earlier work; staging or committing broadly could capture changes outside this audit.

## D. Verification and limitations

- Focused privacy audit, session/cache, and history-wiring tests: **passed, 18 tests**; Kotlin compilation also passed.
- Full `:app:testDebugUnitTest`: **408 tests, 47 failures**. Remaining failures include Mockito/Android-stub limitations, timing assertions, and stale expectations across other subsystems; they are not all independently attributed. The new history-policy test passes. CI gates on the three focused classes rather than blocking release builds on this wider existing failure set.
- GitHub Actions and Dependabot YAML parsing: **passed**; `git diff --check`: **passed**.
- No release APK, emulator/device test, Android backup/restore test, VPN/proxy packet capture, certificate test, GrapheneOS test, or remote CI/attestation run was performed.

### Manual test plan

1. On an upgrade from an existing profile, verify Places history, saved tab sessions, legacy tab state, and recently-closed records are purged; browse and restart to confirm none are written back.
2. Set a test cookie/login, leave clear-on-exit enabled, then test normal exit, force-stop, crash, and reboot. Confirm a clean exit removes cookies only and that interrupted cleanup is retried.
3. Use controlled pages to set cookies, LocalStorage, IndexedDB, Cache Storage, and a service worker; clear site data with tabs open and closed, then restart and verify each store.
4. Compare normal and private sessions for cookies, storage, permissions, history, and tab restoration.
5. Test third-party cookie partitioning, query stripping, bounce protection, tracker blocking, and false positives with reproducible test pages.
6. With Orbot running, test public IP/DNS over IPv4 and IPv6; stop Orbot while browsing and confirm Gecko requests fail rather than go direct. Repeat with VPN and Wi-Fi/mobile transitions; separately exercise app features outside GeckoView.
7. Open an invalid-certificate site and verify GeckoView blocks it unless the user explicitly takes a supported override path.
8. Deny media/runtime permissions and exercise file selection, downloads, external intents, and custom-tab flows.
9. Export a manual backup, inspect it for sensitive values, restore it, and test Android cloud/device-transfer exclusions on supported Android versions.
10. In GitHub Actions, verify PR builds work without secrets, release pushes fail without signing secrets, and valid release APKs preserve signing identity and receive verifiable provenance.
11. Repeat on standard Android and GrapheneOS; compare startup, memory, tab switching, logins, media, downloads, extensions, and common-site compatibility against the same upstream GeckoView baseline.

## Sources

- [Android Auto Backup](https://developer.android.com/identity/data/autobackup)
- [GeckoView `StorageController`](https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/StorageController.html)
- [GeckoView `ContentBlocking.Settings`](https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/ContentBlocking.Settings.html)
- [OWASP MASVS](https://mas.owasp.org/MASVS/)
- [Tor Browser fingerprinting protections](https://support.torproject.org/tor-browser/features/fingerprinting-protections/)
