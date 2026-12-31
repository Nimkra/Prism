# Privacy Policy for Prism Browser

**Effective Date:** December 31, 2026
**Last Updated:** December 31, 2026

Prism Browser ("we", "our", or "the App") is a GeckoView-based Android browser. This Privacy Policy explains how Prism handles user information and device data.

---

## 1. Zero Personal Data Collection Philosophy

Prism does **not** collect, sell, or rent personal data to first-party servers. Normal browser data is stored locally as described below.

Specifically:
- **Browsing History & Bookmarks:** Bookmarks are stored locally. Global browsing-history recording, listings, and suggestions are removed; existing local history and recent-search data are purged during the upgrade. In-session per-tab back/forward history and open tabs remain available while the app process is running. Recently closed tabs are also memory-only.
- **Search Queries:** Sent directly to your chosen search provider (e.g., Google, DuckDuckGo, Brave Search, Bing, Ecosia). Prism does not retain a separate recent-search list or save search URLs in browsing history.
- **Downloaded Files:** Saved locally to your device's designated download folder or external download manager.
- **Saved Passwords & Credentials:** Stored in Prism's private credential vault, protected with Android Keystore-backed encryption.

---

## 2. Permissions & How They Are Used

Prism requests Android permissions for core browsing and user-requested features:

- **Internet Access (`android.permission.INTERNET`):** Required to load websites and web content.
- **Network State (`android.permission.ACCESS_NETWORK_STATE`):** Used to detect connectivity changes and optimize network requests.
- **Media access:** The app declares Android media-read permissions for selected image/video workflows. User-selected file access is mediated by Android pickers where supported.
- **Camera, microphone, and location:** Prism does not currently declare these runtime permissions. Web workflows that require them may be unavailable.
- **Biometric (`android.permission.USE_BIOMETRIC`):** Used locally on the device to lock/unlock Petal Browser with App Lock. Biometric authentication is handled by Android OS security hardware; biometric keys or fingerprints are never accessed or stored by Petal Browser.

---

## 3. Network Requests and Third-Party Services

The app does not include advertising or analytics SDKs, Firebase, or a first-party account or tracking service. It does not automatically send search suggestions, fetch remote filter lists or favicons, check passwords against a breach service, or contact an app-update service.

Network traffic still occurs when needed for browsing and features you explicitly use:

- **Websites and search:** Your device connects directly to websites you open and to the search provider you choose. Those providers receive the requests and IP address as part of serving the content.
- **Extensions and translation:** If you choose to browse/install an extension or translate a page, the relevant Mozilla service may receive the request and your IP address.
- **Folder sync and AI tools:** If you enable these features, the storage provider you choose receives an encrypted backup file; folder sync is paused while clear-on-exit is enabled. An AI provider you configure receives the prompts or page content you submit.
- **Bug reports:** If you choose to submit a report, the selected issue tracker receives the information you include.

The policies of those services apply to requests you initiate. The app does not send browsing history or bookmarks to its developers, and the browser no longer provides a saved-password vault.

---

## 4. Web Engine & Cookies

- **Engine:** The browser runs on Mozilla's GeckoView engine, bundled inside the app. It does not use the Android system WebView.
- **Cookie Control:** GeckoView cookie behavior can be configured in **Settings > Privacy & Security**. Cookie clearing on app exit is enabled by default and may sign you out of websites. It clears cookies only—not cache, tabs, or site storage—and requires a clean app exit; force-stop, crash, or power loss can interrupt it.

---

## 5. Security of Your Data

Bookmarks, cookies, and custom preferences are stored in the application's private storage sandbox. Normal browsing history, open-tab sessions, and recently closed tabs are not persisted. New manual backups omit global browsing history but can include tab sessions when selected; manual backup/export files are not encrypted, and previously exported files are not erased. On upgrade, the app removes its former local password-vault and Gecko login data; external backup copies are unaffected. Android cloud-backup and device-transfer rules exclude app data. Prism uses GeckoView protections and offers HTTPS-only mode, private browsing, and controls for clearing local data. DNS resolution uses the device's configured resolver unless GeckoView traffic is routed through an optional local SOCKS proxy; this is not equivalent to Tor Browser and does not guarantee all app traffic uses that proxy.

---

## 6. Children's Privacy

Prism does not knowingly collect or solicit personally identifiable information from children under the age of 13.

---

## 7. Changes to This Privacy Policy

We may update our Privacy Policy periodically. Any updates will be published with an updated revision date in this document and accessible via the application repository.

---

## 8. Contact Information

If you have questions, suggestions, or concerns regarding this Privacy Policy or Prism Browser, please contact us:

- **GitHub Repository:** [https://github.com/Nimkra/Prism](https://github.com/Nimkra/Prism)
- **Issue Tracker:** [https://github.com/Nimkra/Prism/issues](https://github.com/Nimkra/Prism/issues)
