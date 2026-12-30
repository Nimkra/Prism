package com.petal.browser.extensions

import android.content.Context
import android.util.Log
import androidx.preference.PreferenceManager
import com.petal.browser.engine.gecko.PetalGeckoRuntime
import org.json.JSONObject
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebExtensionController
import java.util.Collections
import java.util.WeakHashMap
import java.util.concurrent.ConcurrentHashMap

/**
 * PetalBuiltInExtensionManager
 *
 * Manages Prism's bundled GeckoView WebExtensions that ship inside the APK
 * (as opposed to user-installed AMO extensions managed by PetalExtensionManager).
 *
 * Each built-in extension lives at assets/web_extensions/<assetPath>/ and is
 * loaded via resource://android/assets/... — GeckoView's built-in mechanism.
 *
 * Safe to call on every startup — ensureBuiltIn() is idempotent.
 */
object PetalBuiltInExtensionManager {

    private const val TAG = "PetalBuiltInExt"
    private const val RETIRED_MEDIA_GRABBER_ID = "petal-media-grabber@petalbrowser.app"
    private const val DARK_WEBPAGES_ID = "petal-dark-webpages@petalbrowser.app"
    private const val SCRIPTLET_DEFUSER_ID = "petal-scriptlet-defuser@petalbrowser.app"
    private const val NETWORK_BLOCKER_ID = "petal-network-blocker@petalbrowser.app"
    private const val NATIVE_APP = "petalApp"

    private var appContext: Context? = null
    private val installedExtensions = ConcurrentHashMap<String, WebExtension>()
    private val activeSessions = Collections.newSetFromMap(WeakHashMap<GeckoSession, Boolean>())
    private val sessionPorts = Collections.synchronizedMap(WeakHashMap<GeckoSession, WebExtension.Port>())
    @Volatile
    private var blockerPort: WebExtension.Port? = null
    private val pendingEvaluations = ConcurrentHashMap<String, (String?) -> Unit>()

    private val defuserPortDelegate = object : WebExtension.PortDelegate {
        override fun onPortMessage(message: Any, port: WebExtension.Port) {
            val json = runCatching { if (message is JSONObject) message else JSONObject(message.toString()) }.getOrNull()
                ?: return
            if (json.optString("type") == "EVAL_RESULT") {
                val id = json.optString("id")
                val error = json.optString("error").takeIf { it.isNotBlank() }
                val result = json.optString("result").takeIf { it.isNotBlank() && it != "null" }
                val cb = pendingEvaluations.remove(id)
                if (error != null) {
                    cb?.invoke("ERROR: $error")
                } else {
                    cb?.invoke(result)
                }
            } else if (json.optString("type") == "LIVE_LOG") {
                val level = json.optString("level", "INFO")
                val message = json.optString("message", "")
                val url = json.optString("url", null)
                com.petal.browser.logger.PetalLiveLogEngine.logWeb(level, message, url)
            } else if (json.optString("type") == "BLANK_PAGE_ALERT") {
                val reason = json.optString("reason", "DOM reported blank page")
                val details = json.optString("details", null)
                com.petal.browser.logger.PetalLiveLogEngine.logBlankWarning(reason, details)
            }
        }

        override fun onDisconnect(port: WebExtension.Port) {
            synchronized(sessionPorts) {
                val it = sessionPorts.entries.iterator()
                while (it.hasNext()) {
                    if (it.next().value == port) {
                        it.remove()
                    }
                }
            }
        }
    }

    private val scriptletMessageDelegate = object : WebExtension.MessageDelegate {
        override fun onConnect(port: WebExtension.Port) {
            port.setDelegate(defuserPortDelegate)
            val sess = port.sender?.session
            if (sess != null) {
                sessionPorts[sess] = port
            }
        }
    }

    private val darkMessageDelegate = object : WebExtension.MessageDelegate {
        override fun onMessage(nativeApp: String, message: Any, sender: WebExtension.MessageSender): GeckoResult<Any>? {
            if (nativeApp != NATIVE_APP) return null
            val json = runCatching { if (message is JSONObject) message else JSONObject(message.toString()) }.getOrNull()
                ?: return null
            val msgType = json.optString("type")
            val ctx = appContext ?: return null

            when (msgType) {
                "GET_DARK_SETTINGS" -> {
                    val sp = PreferenceManager.getDefaultSharedPreferences(ctx)
                    val enabled = sp.getBoolean("petal_builtin_dark_webpages", false)
                    val contrast = getDarkWebpagesContrast(ctx)
                    val whitelist = getDarkWebpagesWhitelist(ctx)
                    val resp = JSONObject().apply {
                        put("type", "DARK_SETTINGS_RESPONSE")
                        put("enabled", enabled)
                        put("contrast", contrast)
                        put("whitelist", org.json.JSONArray(whitelist.toList()))
                    }
                    return GeckoResult.fromValue(resp)
                }
                "TOGGLE_DARK_WHITELIST" -> {
                    val host = json.optString("host", "").trim()
                    if (host.isNotBlank()) {
                        val current = getDarkWebpagesWhitelist(ctx)
                        if (isDomainInWhitelist(host, current)) {
                            removeDarkWebpageWhitelist(ctx, host)
                        } else {
                            addDarkWebpageWhitelist(ctx, host)
                        }
                    }
                    val resp = JSONObject().apply {
                        put("type", "DARK_SETTINGS_RESPONSE")
                        put("success", true)
                        put("whitelist", org.json.JSONArray(getDarkWebpagesWhitelist(ctx).toList()))
                    }
                    return GeckoResult.fromValue(resp)
                }
            }
            return null
        }
    }

    private fun buildBlockerConfigJson(ctx: Context, type: String): JSONObject {
        com.petal.browser.browser.PetalAdBlockEngine.ensureInitialized(ctx)
        val enabled = com.petal.browser.browser.PetalAdBlockEngine.isAdBlockEnabled(ctx)
        val mode = com.petal.browser.browser.PetalAdBlockEngine.getAdBlockMode(ctx).id
        val whitelist = com.petal.browser.browser.PetalAdBlockEngine.getWhitelistedDomains().toList()
        val privateWhitelist = com.petal.browser.browser.PetalAdBlockEngine.getPrivateWhitelistedDomains().toList()
        val domainModes = com.petal.browser.browser.PetalAdBlockEngine.getAllDomainOverrides(ctx)
        val totalBlocked = com.petal.browser.browser.PetalAdBlockEngine.getTotalBlockedCount()
        return JSONObject().apply {
            put("type", type)
            put("enabled", enabled)
            put("mode", mode)
            put("whitelist", org.json.JSONArray(whitelist))
            put("privateWhitelist", org.json.JSONArray(privateWhitelist))
            put("domainModes", JSONObject(domainModes))
            put("totalBlocked", totalBlocked)
        }
    }

    @JvmStatic
    fun pushBlockerConfig(context: Context) {
        val port = blockerPort ?: return
        runCatching {
            port.postMessage(buildBlockerConfigJson(context.applicationContext, "UPDATE_BLOCKER_CONFIG"))
        }.onFailure {
            Log.w(TAG, "Failed to push UPDATE_BLOCKER_CONFIG to blocker port: ${it.message}")
        }
    }

    @JvmStatic
    fun pushBlockerRulesReload(context: Context) {
        val port = blockerPort ?: return
        runCatching {
            val payload = JSONObject().apply {
                put("type", "RELOAD_ENGINE")
                put("rulesVersion", com.petal.browser.browser.PetalFilterSubscriptionManager.getLastUpdatedVersion(context.applicationContext))
            }
            port.postMessage(payload)
        }.onFailure {
            Log.w(TAG, "Failed to push RELOAD_ENGINE to blocker port: ${it.message}")
        }
    }

    private val blockerPortDelegate = object : WebExtension.PortDelegate {
        override fun onPortMessage(message: Any, port: WebExtension.Port) = Unit
        override fun onDisconnect(port: WebExtension.Port) {
            if (blockerPort === port) {
                blockerPort = null
            }
        }
    }

    private val blockerMessageDelegate = object : WebExtension.MessageDelegate {
        override fun onConnect(port: WebExtension.Port) {
            blockerPort = port
            port.setDelegate(blockerPortDelegate)
            appContext?.let { ctx ->
                runCatching { port.postMessage(buildBlockerConfigJson(ctx, "UPDATE_BLOCKER_CONFIG")) }
            }
        }

        override fun onMessage(nativeApp: String, message: Any, sender: WebExtension.MessageSender): GeckoResult<Any>? {
            if (nativeApp != NATIVE_APP) return null
            val json = runCatching { if (message is JSONObject) message else JSONObject(message.toString()) }.getOrNull()
                ?: return null
            val msgType = json.optString("type")
            val ctx = appContext ?: return null

            when (msgType) {
                "GET_BLOCKER_CONFIG" -> {
                    return GeckoResult.fromValue(buildBlockerConfigJson(ctx, "BLOCKER_CONFIG_RESPONSE"))
                }
                "GET_ENGINE_DATA" -> {
                    val subs = com.petal.browser.browser.PetalFilterSubscriptionManager
                    // The extension sets "rebuild" when a cached engine could not be loaded
                    // (for example after an app update changed the engine format).
                    val rebuild = json.optBoolean("rebuild", false)
                    val distinctFirstParty = subs.needsDistinctFirstPartyEngine(ctx)
                    val mainBlob = if (rebuild) null else subs.getCachedEngineBlobBase64(ctx)
                    val firstPartyBlob =
                        if (rebuild || !distinctFirstParty) null else subs.getCachedFirstPartyEngineBlobBase64(ctx)
                    val blobsUsable = !mainBlob.isNullOrEmpty() && (!distinctFirstParty || !firstPartyBlob.isNullOrEmpty())
                    val rulesJson = org.json.JSONArray()
                    if (!blobsUsable) {
                        for (list in subs.getCompiledRuleLists(ctx)) {
                            rulesJson.put(JSONObject().apply {
                                put("text", list.text)
                                put("format", if (list.hosts) "hosts" else "standard")
                                put("firstParty", list.firstParty)
                            })
                        }
                    }
                    val resp = JSONObject().apply {
                        put("type", "ENGINE_DATA_RESPONSE")
                        put("serializedEngine", if (blobsUsable) mainBlob else "")
                        put("serializedFirstPartyEngine", if (blobsUsable) (firstPartyBlob ?: "") else "")
                        put("firstPartyDistinct", distinctFirstParty)
                        put("rules", rulesJson)
                        put("generation", subs.getRulesGeneration())
                        put("rulesVersion", subs.getLastUpdatedVersion(ctx))
                    }
                    return GeckoResult.fromValue(resp)
                }
                "SAVE_SERIALIZED_ENGINE" -> {
                    val blobBase64 = json.optString("serializedEngine")
                    var saved = false
                    if (blobBase64.isNotBlank()) {
                        saved = com.petal.browser.browser.PetalFilterSubscriptionManager.saveCachedEngineBlobBase64(
                            ctx,
                            blobBase64,
                            json.optString("serializedFirstPartyEngine").takeIf { it.isNotBlank() },
                            json.optLong("generation", -1L)
                        )
                    }
                    return GeckoResult.fromValue(JSONObject().apply { put("success", saved) })
                }
                "RECORD_BLOCK" -> {
                    val pageUrl = json.optString("pageUrl").takeIf { it.isNotBlank() }
                    val isPrivate = runCatching { sender.session?.settings?.usePrivateMode == true }.getOrDefault(false)
                    com.petal.browser.browser.PetalAdBlockEngine.recordBlock(pageUrl, isPrivate = isPrivate)
                    return GeckoResult.fromValue(JSONObject().apply { put("success", true) })
                }
            }
            return null
        }
    }

    data class BuiltInSpec(
        val assetPath: String,
        val extensionId: String,
        val label: String,
        val description: String,
        val prefKey: String,
        val defaultOn: Boolean = true
    )

    val builtIns: List<BuiltInSpec> = listOf(
        // Mozilla WebCompat — bundled in the GeckoView AAR, fixes site compatibility breakages.
        // This is the same extension Firefox for Android ships as a default built-in.
        // The resource URI points to GeckoView's own bundled copy (no asset to ship).
        BuiltInSpec(
            assetPath   = "extensions/webcompat/",
            extensionId = "webcompat@mozilla.org",
            label       = "Mozilla WebCompat",
            description = "Fixes compatibility quirks and site breakages for mobile Firefox engine.",
            prefKey     = "petal_builtin_webcompat"
        ),
        BuiltInSpec(
            assetPath   = "web_extensions/google_search_fixer/",
            extensionId = "google-search-fixer@petalbrowser.app",
            label       = "Google Search Fixer",
            description = "Ensures modern full-featured Google Search experience on GeckoView.",
            prefKey     = "petal_builtin_google_search_fixer"
        ),
        BuiltInSpec(
            assetPath   = "web_extensions/petal_scriptlet_defuser/",
            extensionId = "petal-scriptlet-defuser@petalbrowser.app",
            label       = "Prism Anti-Adblock Defuser",
            description = "Brave-style scriptlets: neutralizes adblock detection, paywall blockers, and ephemeral iframe storage isolation.",
            prefKey     = "petal_builtin_scriptlet_defuser"
        ),
        BuiltInSpec(
            assetPath   = "web_extensions/petal_consent_manager/",
            extensionId = "petal-consent-manager@petalbrowser.app",
            label       = "Auto Cookie Consent",
            description = "Automatically rejects non-essential GDPR cookie consent dialogs (OneTrust, CookieBot, Didomi, TrustArc, Quantcast, and more).",
            prefKey     = "petal_builtin_consent_manager"
        ),
        BuiltInSpec(
            assetPath   = "web_extensions/petal_bionic_reading/",
            extensionId = "petal-bionic-reading@petalbrowser.app",
            label       = "Prism Bionic Reader",
            description = "Guides eyes through reading with artificial fixation points.",
            prefKey     = "petal_builtin_bionic_reading"
        ),
        BuiltInSpec(
            assetPath   = "web_extensions/petal_boosts/",
            extensionId = "petal-boosts@petalbrowser.app",
            label       = "Prism Arc Boosts",
            description = "Custom webpage themer, font replacer, and interactive element zapper.",
            prefKey     = "petal_builtin_boosts"
        ),
        BuiltInSpec(
            assetPath   = "web_extensions/petal_brave_news/",
            extensionId = "petal-brave-news@petalbrowser.app",
            label       = "Prism Feeds & News",
            description = "Brave-style privacy RSS news aggregator with custom sources and rich thumbnails.",
            prefKey     = "petal_builtin_brave_news"
        ),
        BuiltInSpec(
            assetPath   = "web_extensions/petal_network_blocker/",
            extensionId = NETWORK_BLOCKER_ID,
            label       = "Prism Network Shield & Blocker",
            description = "High-performance network subresource blocker and early cosmetic filter for ads and trackers.",
            prefKey     = "sp_ad_block",
            defaultOn   = true
        )
    )


    // Check if an extension ID belongs to a Prism built-in extension
    @JvmStatic
    fun isBuiltIn(extensionId: String?): Boolean {
        if (extensionId.isNullOrBlank()) return false
        val clean = extensionId.trim()
        return builtIns.any { it.extensionId.equals(clean, ignoreCase = true) }
    }

    // Attach built-in extension delegates to a specific GeckoSession (e.g. content script messaging)
    @JvmStatic
    fun attachSession(session: GeckoSession?) {
        if (session == null) return
        synchronized(activeSessions) {
            activeSessions.add(session)
        }
        val scriptletDefuser = installedExtensions[SCRIPTLET_DEFUSER_ID]
        if (scriptletDefuser != null) {
            try {
                session.webExtensionController.setMessageDelegate(scriptletDefuser, scriptletMessageDelegate, NATIVE_APP)
            } catch (t: Throwable) {
                Log.w(TAG, "Failed to attach scriptlet defuser delegate to session", t)
            }
        }
        val networkBlocker = installedExtensions[NETWORK_BLOCKER_ID]
        if (networkBlocker != null) {
            try {
                session.webExtensionController.setMessageDelegate(networkBlocker, blockerMessageDelegate, NATIVE_APP)
            } catch (t: Throwable) {
                Log.w(TAG, "Failed to attach network blocker delegate to session", t)
            }
        }
    }

    // Install and sync all built-in extensions. Called from MainActivity.
    @JvmStatic
    fun installAll(context: Context) {
        appContext = context.applicationContext
        val runtime = try {
            PetalGeckoRuntime.getOrCreate(context.applicationContext)
        } catch (t: Throwable) {
            Log.e(TAG, "Cannot access GeckoRuntime for built-in extensions", t)
            return
        }
        val sp = PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
        val controller = runtime.webExtensionController
        uninstallRetiredMediaGrabber(controller)
        for (spec in builtIns) {
            val enabled = sp.getBoolean(spec.prefKey, spec.defaultOn)
            installAndSync(controller, spec, enabled)
        }
    }

    private fun uninstallRetiredMediaGrabber(controller: WebExtensionController) {
        controller.list().accept(
            { extensions ->
                val oldExtension = extensions?.firstOrNull { it.id == RETIRED_MEDIA_GRABBER_ID } ?: return@accept
                controller.uninstall(oldExtension).accept(
                    {
                        installedExtensions.remove(RETIRED_MEDIA_GRABBER_ID)
                        Log.i(TAG, "Uninstalled retired media-grabber extension")
                    },
                    { error -> Log.w(TAG, "Failed to uninstall retired media-grabber extension", error) }
                )
            },
            { error -> Log.w(TAG, "Could not check for retired media-grabber extension", error) }
        )
    }

    /**
     * Installs a single built-in and applies its saved on/off preference. Used by callers that
     * run before MainActivity (e.g. Application start-up) so they honour the user's toggle
     * instead of force-enabling the extension and racing [installAll].
     */
    @JvmStatic
    fun ensureInstalled(context: Context, extensionId: String) {
        appContext = context.applicationContext
        val spec = builtIns.find { it.extensionId == extensionId } ?: return
        val runtime = try {
            PetalGeckoRuntime.getOrCreate(context.applicationContext)
        } catch (t: Throwable) {
            Log.e(TAG, "Cannot access GeckoRuntime for ${spec.label}", t)
            return
        }
        val sp = PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
        installAndSync(runtime.webExtensionController, spec, sp.getBoolean(spec.prefKey, spec.defaultOn))
    }

    private fun installAndSync(
        controller: WebExtensionController,
        spec: BuiltInSpec,
        enabled: Boolean
    ) {
        // Special case for Mozilla WebCompat: installed via WebCompatFeature.install(engine)
        if (spec.extensionId == "webcompat@mozilla.org" || spec.prefKey == "petal_builtin_webcompat") {
            controller.list().accept(
                { list ->
                    val ext = list?.find { it.id == "webcompat@mozilla.org" }
                    if (ext != null) {
                        installedExtensions[spec.extensionId] = ext
                        val action = if (enabled)
                            controller.enable(ext, WebExtensionController.EnableSource.USER)
                        else
                            controller.disable(ext, WebExtensionController.EnableSource.USER)
                        action.accept(
                            { Log.i(TAG, "Mozilla WebCompat initial sync → ${if (enabled) "enabled" else "disabled"}") },
                            { e -> Log.w(TAG, "Failed to sync Mozilla WebCompat state: ${e?.message}") }
                        )
                    } else {
                        Log.d(TAG, "Mozilla WebCompat not yet present in controller list during initial sync")
                    }
                },
                { e -> Log.w(TAG, "Could not list extensions to sync WebCompat: ${e?.message}") }
            )
            return
        }

        val uri = "resource://android/assets/${spec.assetPath}"
        controller.ensureBuiltIn(uri, spec.extensionId).accept(
            { ext ->
                if (ext == null) return@accept
                installedExtensions[spec.extensionId] = ext
                if (spec.extensionId == SCRIPTLET_DEFUSER_ID) {
                    try {
                        ext.setMessageDelegate(scriptletMessageDelegate, NATIVE_APP)
                    } catch (t: Throwable) {
                        Log.w(TAG, "Failed to set global message delegate for scriptlet defuser", t)
                    }
                    val sessions = synchronized(activeSessions) { activeSessions.toList() }
                    for (session in sessions) {
                        try {
                            session.webExtensionController.setMessageDelegate(ext, scriptletMessageDelegate, NATIVE_APP)
                        } catch (t: Throwable) {
                            Log.w(TAG, "Failed to retroactively attach scriptlet defuser delegate to active session", t)
                        }
                    }
                }
                if (spec.extensionId == NETWORK_BLOCKER_ID) {
                    try {
                        ext.setMessageDelegate(blockerMessageDelegate, NATIVE_APP)
                    } catch (t: Throwable) {
                        Log.w(TAG, "Failed to set global message delegate for network blocker", t)
                    }
                    val sessions = synchronized(activeSessions) { activeSessions.toList() }
                    for (session in sessions) {
                        try {
                            session.webExtensionController.setMessageDelegate(ext, blockerMessageDelegate, NATIVE_APP)
                        } catch (t: Throwable) {
                            Log.w(TAG, "Failed to retroactively attach network blocker delegate to active session", t)
                        }
                    }
                }
                controller.setAllowedInPrivateBrowsing(ext, true).then(
                    { updated ->
                        val targetExt = updated ?: ext
                        installedExtensions[spec.extensionId] = targetExt
                        if (enabled) {
                            controller.enable(targetExt, WebExtensionController.EnableSource.APP)
                        } else {
                            controller.disable(targetExt, WebExtensionController.EnableSource.APP)
                        }
                    },
                    { e ->
                        Log.w(TAG, "setAllowedInPrivateBrowsing failed for ${spec.label}: ${e?.message}")
                        if (enabled) {
                            controller.enable(ext, WebExtensionController.EnableSource.APP)
                        } else {
                            controller.disable(ext, WebExtensionController.EnableSource.APP)
                        }
                    }
                ).accept(
                    { Log.d(TAG, "${spec.label} → ${if (enabled) "enabled" else "disabled"}") },
                    { e -> Log.e(TAG, "Failed to set state for ${spec.label}", e) }
                )
                Log.i(TAG, "${spec.label} installed (${spec.extensionId})")
            },
            { e -> Log.e(TAG, "Failed to install ${spec.label}", e) }
        )
    }

    // Toggle a built-in extension at runtime.
    @JvmStatic
    fun setEnabled(context: Context, prefKey: String, enabled: Boolean) {
        val spec = builtIns.find { it.prefKey == prefKey } ?: return
        val sp = PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
        sp.edit().putBoolean(prefKey, enabled).apply()
        // Do NOT force runtime-wide sp_force_dark_mode on Smart Dark Mode toggle.
        // Smart Dark Mode applies solely as extension-level dark rendering.
        val runtime = try { PetalGeckoRuntime.getOrCreate(context.applicationContext) }
                      catch (_: Throwable) { return }
        runtime.webExtensionController.list().accept({ list ->
            val ext = list?.find { it.id == spec.extensionId || (spec.prefKey == "petal_builtin_webcompat" && it.id == "webcompat@mozilla.org") } ?: return@accept
            val action = if (enabled)
                runtime.webExtensionController.enable(ext, WebExtensionController.EnableSource.USER)
            else
                runtime.webExtensionController.disable(ext, WebExtensionController.EnableSource.USER)
            action.accept(
                { Log.i(TAG, "${spec.label} runtime toggle → ${if (enabled) "enabled" else "disabled"}") },
                { e -> Log.e(TAG, "Toggle failed for ${spec.label}", e) }
            )
        }, { e -> Log.e(TAG, "Cannot list extensions for toggle", e) })
    }

    private const val PREF_DARK_WHITELIST = "petal_dark_webpages_whitelist"
    private const val PREF_DARK_CONTRAST = "petal_dark_webpages_contrast"

    @JvmStatic
    fun isDomainInWhitelist(domain: String?, whitelist: Set<String>): Boolean {
        if (domain.isNullOrBlank()) return false
        val clean = domain.trim().lowercase().removePrefix("https://").removePrefix("http://").removePrefix("www.").split("/")[0]
        return whitelist.any { item ->
            val cleanItem = item.trim().lowercase()
            clean == cleanItem || clean.endsWith(".$cleanItem")
        }
    }

    @JvmStatic
    fun getDarkWebpagesWhitelist(context: Context): Set<String> {
        val sp = PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
        return sp.getStringSet(PREF_DARK_WHITELIST, emptySet()) ?: emptySet()
    }

    @JvmStatic
    fun addDarkWebpageWhitelist(context: Context, domain: String) {
        val clean = domain.trim().lowercase().removePrefix("https://").removePrefix("http://").removePrefix("www.").split("/")[0]
        if (clean.isBlank()) return
        val sp = PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
        val current = sp.getStringSet(PREF_DARK_WHITELIST, emptySet())?.toMutableSet() ?: mutableSetOf()
        current.add(clean)
        sp.edit().putStringSet(PREF_DARK_WHITELIST, current).apply()
    }

    @JvmStatic
    fun removeDarkWebpageWhitelist(context: Context, domain: String) {
        val sp = PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
        val current = sp.getStringSet(PREF_DARK_WHITELIST, emptySet())?.toMutableSet() ?: return
        current.remove(domain)
        sp.edit().putStringSet(PREF_DARK_WHITELIST, current).apply()
    }

    @JvmStatic
    fun getDarkWebpagesContrast(context: Context): Int {
        val sp = PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
        return sp.getInt(PREF_DARK_CONTRAST, 90)
    }

    @JvmStatic
    fun setDarkWebpagesContrast(context: Context, contrast: Int) {
        val sp = PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
        sp.edit().putInt(PREF_DARK_CONTRAST, contrast).apply()
    }

    const val PREF_TORRAYS = "petal_builtin_torrays"

    @JvmStatic
    fun isTorraysEnabled(context: Context): Boolean {
        val sp = PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
        return sp.getBoolean(PREF_TORRAYS, true)
    }

    @JvmStatic
    fun setTorraysEnabled(context: Context, enabled: Boolean) {
        val sp = PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
        sp.edit().putBoolean(PREF_TORRAYS, enabled).apply()
    }

    /**
     * Evaluates JavaScript in the given GeckoSession via the built-in scriptlet defuser
     * content script native messaging port. The result is returned asynchronously to the callback.
     * If the native port is not connected or session is unavailable, reports null safely without
     * falling back to loadUri(javascript:...) (which would cause top-level page navigation loops).
     */
    @JvmStatic
    fun evaluateJavascript(session: GeckoSession?, script: String, callback: ((String?) -> Unit)? = null) {
        if (session == null) {
            callback?.invoke(null)
            return
        }
        val port = sessionPorts[session]
        if (port != null) {
            val reqId = java.util.UUID.randomUUID().toString()
            if (callback != null) {
                pendingEvaluations[reqId] = callback
            }
            val json = JSONObject().apply {
                put("type", "EVAL_JS")
                put("id", reqId)
                put("script", script)
            }
            try {
                port.postMessage(json)
                return
            } catch (t: Throwable) {
                pendingEvaluations.remove(reqId)
                Log.w(TAG, "Failed to post EVAL_JS message to port", t)
            }
        }

        // Never navigate to a javascript: URI via session.loadUri() in GeckoView, as that treats the script
        // as a top-level page navigation and exposes the raw script in the address bar in an infinite loop.
        callback?.invoke(null)
    }
}
