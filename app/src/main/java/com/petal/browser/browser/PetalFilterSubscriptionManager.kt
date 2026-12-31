/*
 * PetalFilterSubscriptionManager.kt
 * Local filter-list cache and custom rule manager for Prism Browser.
 */

package com.petal.browser.browser

import android.content.Context
import androidx.preference.PreferenceManager
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap

data class PetalFilterSubscription(
    val id: String,
    val name: String,
    val description: String,
    val url: String,
    val isEnabled: Boolean,
    val isCustom: Boolean,
    val rulesCount: Int = 0,
    val lastUpdatedMs: Long = 0L,
    val etag: String? = null
)

object PetalFilterSubscriptionManager {

    private const val PREF_KEY_SUBSCRIPTIONS = "sp_adblock_subscriptions_v2"
    private const val PREF_KEY_CUSTOM_RULES = "sp_adblock_custom_user_rules"
    private const val RULES_DIR_NAME = "adblock_rules"

    private val compiledRulesCache = ConcurrentHashMap.newKeySet<String>()

    val DEFAULT_SUBSCRIPTIONS = listOf(
        PetalFilterSubscription(
            id = "easylist",
            name = "EasyList",
            description = "Primary filter list blocking web banners, popups, and display ads.",
            url = "https://easylist.to/easylist/easylist.txt",
            isEnabled = true,
            isCustom = false
        ),
        PetalFilterSubscription(
            id = "easyprivacy",
            name = "EasyPrivacy",
            description = "Defends your privacy by blocking tracking scripts, web beacons, and telemetry.",
            url = "https://easylist.to/easylist/easyprivacy.txt",
            isEnabled = true,
            isCustom = false
        ),
        PetalFilterSubscription(
            id = "ubo_filters",
            name = "uBlock Origin Filters",
            description = "Core network and cosmetic filters maintained by uBlock Origin community.",
            url = "https://raw.githubusercontent.com/uBlockOrigin/uAssets/master/filters/filters.txt",
            isEnabled = true,
            isCustom = false
        ),
        PetalFilterSubscription(
            id = "ubo_privacy",
            name = "uBlock Origin Privacy",
            description = "Targeted tracker, analytics, and telemetry blocking rules from uBlock Origin.",
            url = "https://raw.githubusercontent.com/uBlockOrigin/uAssets/master/filters/privacy.txt",
            isEnabled = true,
            isCustom = false
        ),
        PetalFilterSubscription(
            id = "ubo_unbreak",
            name = "uBlock Origin Unbreak",
            description = "Crucial site fixes preventing legitimate web features and logins from breaking.",
            url = "https://raw.githubusercontent.com/uBlockOrigin/uAssets/master/filters/unbreak.txt",
            isEnabled = true,
            isCustom = false
        ),
        PetalFilterSubscription(
            id = "ubo_badware",
            name = "uBlock Origin Badware",
            description = "Blocks malware domains, phishing vectors, and malicious ad redirection.",
            url = "https://raw.githubusercontent.com/uBlockOrigin/uAssets/master/filters/badware.txt",
            isEnabled = true,
            isCustom = false
        ),
        PetalFilterSubscription(
            id = "ubo_quick_fixes",
            name = "uBlock Origin Quick Fixes",
            description = "Rapid response rules addressing new anti-adblock scripts and popunder circulations.",
            url = "https://raw.githubusercontent.com/uBlockOrigin/uAssets/master/filters/quick-fixes.txt",
            isEnabled = true,
            isCustom = false
        ),
        PetalFilterSubscription(
            id = "brave_unbreak",
            name = "Brave Unbreak",
            description = "Official Brave Shields compatibility fixes and exceptions from Brave Software.",
            url = "https://raw.githubusercontent.com/brave/adblock-lists/master/brave-lists/brave-unbreak.txt",
            isEnabled = true,
            isCustom = false
        ),
        PetalFilterSubscription(
            id = "brave_specific",
            name = "Brave Specific Filters",
            description = "Specialized filter list designed specifically for Brave Shields adblock-rust.",
            url = "https://raw.githubusercontent.com/brave/adblock-lists/master/brave-lists/brave-specific.txt",
            isEnabled = true,
            isCustom = false
        ),
        PetalFilterSubscription(
            id = "brave_firstparty",
            name = "Brave First-Party Protections",
            description = "Brave Shields advanced rules blocking first-party advertising scripts and telemetry.",
            url = "https://raw.githubusercontent.com/brave/adblock-lists/master/brave-lists/brave-firstparty.txt",
            isEnabled = true,
            isCustom = false
        ),
        PetalFilterSubscription(
            id = "brave_cookie_specific",
            name = "Brave Cookie Specific",
            description = "Brave Shields dedicated cookie consent dialog and banner dismissal filters.",
            url = "https://raw.githubusercontent.com/brave/adblock-lists/master/brave-lists/brave-cookie-specific.txt",
            isEnabled = true,
            isCustom = false
        ),
        PetalFilterSubscription(
            id = "brave_social",
            name = "Brave Social",
            description = "Hides embedded social widgets, like buttons, and tracking plugins.",
            url = "https://raw.githubusercontent.com/brave/adblock-lists/master/brave-lists/brave-social.txt",
            isEnabled = false,
            isCustom = false
        ),
        PetalFilterSubscription(
            id = "brave_cname",
            name = "Brave CNAME Uncloaking",
            description = "Blocks cloaked third-party trackers disguised as first-party subdomains.",
            url = "https://raw.githubusercontent.com/brave/adblock-lists/master/brave-lists/brave-firstparty-cname.txt",
            isEnabled = true,
            isCustom = false
        ),
        PetalFilterSubscription(
            id = "brave_firstparty_regional",
            name = "Brave First-Party Regional",
            description = "Brave Shields first-party rules for region-specific sites.",
            url = "https://raw.githubusercontent.com/brave/adblock-lists/master/brave-lists/brave-firstparty-regional.txt",
            isEnabled = true,
            isCustom = false
        ),
        PetalFilterSubscription(
            id = "brave_android",
            name = "Brave Android-Specific Rules",
            description = "Brave rules that only apply to the Android browser.",
            url = "https://raw.githubusercontent.com/brave/adblock-lists/master/brave-lists/brave-android-specific.txt",
            isEnabled = true,
            isCustom = false
        ),
        PetalFilterSubscription(
            id = "brave_sugarcoat",
            name = "Brave SugarCoat Rules",
            description = "Brave rules that replace tracking scripts with safe stand-ins so pages keep working.",
            url = "https://raw.githubusercontent.com/brave/adblock-lists/master/brave-lists/brave-sugarcoat.txt",
            isEnabled = true,
            isCustom = false
        ),
        PetalFilterSubscription(
            id = "ubo_resource_abuse",
            name = "uBlock Origin Resource Abuse",
            description = "Blocks cryptominers and scripts that abuse your device's resources.",
            url = "https://raw.githubusercontent.com/uBlockOrigin/uAssets/master/filters/resource-abuse.txt",
            isEnabled = true,
            isCustom = false
        ),
        PetalFilterSubscription(
            id = "urlhaus",
            name = "URLhaus Malicious URL Blocklist",
            description = "Blocks URLs that are known to spread malware.",
            url = "https://malware-filter.gitlab.io/malware-filter/urlhaus-filter-agh-online.txt",
            isEnabled = true,
            isCustom = false
        ),
        PetalFilterSubscription(
            id = "ubo_cookies",
            name = "uBlock Origin Cookie Notices",
            description = "Hides cookie consent pop-ups.",
            url = "https://raw.githubusercontent.com/uBlockOrigin/uAssets/master/filters/annoyances-cookies.txt",
            isEnabled = true,
            isCustom = false
        ),
        PetalFilterSubscription(
            id = "fanboy_cookie",
            name = "EasyList Cookie Notices",
            description = "Fanboy's list that hides cookie consent pop-ups.",
            url = "https://secure.fanboy.co.nz/fanboy-cookiemonster_ubo.txt",
            isEnabled = true,
            isCustom = false
        ),
        PetalFilterSubscription(
            id = "fanboy_mobile_promo",
            name = "Mobile App Promo Blocker",
            description = "Hides banners that push you to install a website's mobile app.",
            url = "https://secure.fanboy.co.nz/fanboy-mobile-notifications.txt",
            isEnabled = true,
            isCustom = false
        ),
        PetalFilterSubscription(
            id = "peter_lowe",
            name = "Peter Lowe's Ad & Tracker List",
            description = "Lightweight, highly optimized list targeting known ad & tracking servers.",
            url = "https://pgl.yoyo.org/adservers/serverlist.php?hostformat=hosts&showintro=0&mimetype=plaintext",
            isEnabled = true,
            isCustom = false
        )
    )

    /**
     * Lists that Brave only applies to third-party requests. Every other list (including custom
     * ones) also protects first-party requests in Standard mode, like Brave's
     * `first_party_protections` flag in its list catalog.
     */
    private val THIRD_PARTY_ONLY_IDS = setOf("ubo_cookies", "fanboy_cookie", "fanboy_mobile_promo", "brave_cookie_specific")

    internal fun isFirstPartyProtected(id: String): Boolean = id !in THIRD_PARTY_ONLY_IDS

    /** One list's text, handed to the ad-block engine. */
    data class CompiledRuleList(val text: String, val hosts: Boolean, val firstParty: Boolean)

    fun getSubscriptions(context: Context): List<PetalFilterSubscription> {
        val sp = PreferenceManager.getDefaultSharedPreferences(context.applicationContext ?: context)
        val raw = sp.getString(PREF_KEY_SUBSCRIPTIONS, null) ?: return DEFAULT_SUBSCRIPTIONS

        return try {
            val jsonArray = JSONArray(raw)
            val list = mutableListOf<PetalFilterSubscription>()
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                val id = obj.getString("id")
                var url = obj.getString("url")
                // Migrate stale brave-resources 404 URLs to active brave-lists repo
                if (url.contains("brave/adblock-resources/master/filter_lists/")) {
                    url = url.replace("brave/adblock-resources/master/filter_lists/", "brave/adblock-lists/master/brave-lists/")
                }
                list.add(
                    PetalFilterSubscription(
                        id = id,
                        name = obj.getString("name"),
                        description = obj.optString("description", ""),
                        url = url,
                        isEnabled = obj.optBoolean("isEnabled", true),
                        isCustom = obj.optBoolean("isCustom", false),
                        rulesCount = obj.optInt("rulesCount", 0),
                        lastUpdatedMs = obj.optLong("lastUpdatedMs", 0L),
                        etag = obj.optString("etag").takeIf { it.isNotEmpty() }
                    )
                )
            }
            // Auto-heal: Ensure all official Brave and uBlock lists are included
            var modified = false
            for (defaultSub in DEFAULT_SUBSCRIPTIONS) {
                if (list.none { it.id == defaultSub.id }) {
                    list.add(defaultSub)
                    modified = true
                }
            }
            if (modified) {
                saveSubscriptions(context, list)
            }
            if (list.isEmpty()) DEFAULT_SUBSCRIPTIONS else list
        } catch (_: Exception) {
            DEFAULT_SUBSCRIPTIONS
        }
    }

    fun saveSubscriptions(context: Context, subscriptions: List<PetalFilterSubscription>) {
        val sp = PreferenceManager.getDefaultSharedPreferences(context.applicationContext ?: context)
        val jsonArray = JSONArray()
        for (sub in subscriptions) {
            val obj = JSONObject().apply {
                put("id", sub.id)
                put("name", sub.name)
                put("description", sub.description)
                put("url", sub.url)
                put("isEnabled", sub.isEnabled)
                put("isCustom", sub.isCustom)
                put("rulesCount", sub.rulesCount)
                put("lastUpdatedMs", sub.lastUpdatedMs)
                sub.etag?.let { put("etag", it) }
            }
            jsonArray.put(obj)
        }
        sp.edit().putString(PREF_KEY_SUBSCRIPTIONS, jsonArray.toString()).apply()
    }

    fun toggleSubscription(context: Context, id: String, isEnabled: Boolean) {
        val current = getSubscriptions(context).toMutableList()
        val index = current.indexOfFirst { it.id == id }
        if (index != -1) {
            current[index] = current[index].copy(isEnabled = isEnabled)
            saveSubscriptions(context, current)
            reloadActiveRules(context)
        }
    }

    fun getCustomUserRules(context: Context): String {
        val sp = PreferenceManager.getDefaultSharedPreferences(context.applicationContext ?: context)
        return sp.getString(PREF_KEY_CUSTOM_RULES, "") ?: ""
    }

    fun saveCustomUserRules(context: Context, rules: String) {
        val sp = PreferenceManager.getDefaultSharedPreferences(context.applicationContext ?: context)
        sp.edit().putString(PREF_KEY_CUSTOM_RULES, rules).apply()
        reloadActiveRules(context)
    }

    private fun getRulesDir(context: Context): File {
        val dir = File(context.filesDir, RULES_DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    /**
     * True for lines the engine must see. Comments are dropped. Cosmetic and scriptlet rules that
     * begin with '#' ("##.ad-banner", "#@#.ad", "#?#...", "#$#...") are kept: the old filter threw
     * away every line starting with '#', which silently removed all generic cosmetic rules.
     */
    internal fun shouldKeepListLine(trimmed: String): Boolean {
        if (trimmed.isEmpty() || trimmed.startsWith("!")) return false
        if (trimmed.startsWith("#")) {
            if (trimmed.all { it == '#' } || trimmed.startsWith("# ")) return false
            return trimmed.startsWith("##") || trimmed.startsWith("#@") || trimmed.startsWith("#?") ||
                trimmed.startsWith("#$") || trimmed.startsWith("#%")
        }
        return true
    }

    /** "!#include filters-2026.txt" -> "filters-2026.txt"; null for any other line. */
    internal fun parseIncludeTarget(trimmed: String): String? {
        if (!trimmed.startsWith("!#include")) return null
        val target = trimmed.removePrefix("!#include").trim()
        return target.ifEmpty { null }
    }

    /**
     * Bumped on every rules change. The engine builder echoes it back when saving its cache, so a
     * slow build that finishes after the lists changed can never overwrite the invalidated cache.
     */
    private val rulesGeneration = java.util.concurrent.atomic.AtomicLong(0L)

    fun getRulesGeneration(): Long = rulesGeneration.get()

    /**
     * @param invalidateEngineBlob pass false on app start: the cached engine still matches the
     * lists on disk, and deleting it there forced a full rebuild on every launch.
     */
    fun reloadActiveRules(context: Context, invalidateEngineBlob: Boolean = true) {
        val rulesDir = getRulesDir(context)
        val activeSubscriptions = getSubscriptions(context).filter { it.isEnabled }
        val newSet = HashSet<String>()

        for (sub in activeSubscriptions) {
            val file = File(rulesDir, "${sub.id}.txt")
            if (file.exists()) {
                try {
                    file.forEachLine { line -> parseRuleToDomain(line)?.let { newSet.add(it) } }
                } catch (_: Exception) {}
            }
        }

        // Add custom user rules
        val customRules = getCustomUserRules(context)
        if (customRules.isNotBlank()) {
            customRules.lineSequence().forEach { line ->
                parseRuleToDomain(line)?.let { newSet.add(it) }
            }
        }

        // Out-of-the-box fallback: load bundled asset rules if no subscriptions have downloaded files yet
        if (newSet.isEmpty()) {
            try {
                context.assets.open("petal_default_rules.txt").bufferedReader().useLines { lines ->
                    lines.forEach { line -> parseRuleToDomain(line)?.let { newSet.add(it) } }
                }
            } catch (_: Exception) {}
        }

        compiledRulesCache.clear()
        compiledRulesCache.addAll(newSet)
        if (invalidateEngineBlob) {
            rulesGeneration.incrementAndGet()
            invalidateCachedEngineBlob(context)
            runCatching { com.petal.browser.extensions.PetalBuiltInExtensionManager.pushBlockerRulesReload(context.applicationContext) }
        }
    }

    const val ENGINE_BLOB_FILE = "adblock_engine.blob"
    const val FIRST_PARTY_ENGINE_BLOB_FILE = "adblock_engine_fp.blob"

    private fun readBlobBase64(file: File): String? {
        if (!file.exists() || file.length() == 0L) return null
        return try {
            android.util.Base64.encodeToString(file.readBytes(), android.util.Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }

    fun getCachedEngineBlobBase64(context: Context): String? =
        readBlobBase64(File(context.filesDir, ENGINE_BLOB_FILE))

    fun getCachedFirstPartyEngineBlobBase64(context: Context): String? =
        readBlobBase64(File(context.filesDir, FIRST_PARTY_ENGINE_BLOB_FILE))

    /**
     * Saves the engine cache built by the extension.
     * @return false when the lists changed since [generation] was handed out (the blob is stale).
     */
    fun saveCachedEngineBlobBase64(
        context: Context,
        base64: String,
        firstPartyBase64: String? = null,
        generation: Long = rulesGeneration.get()
    ): Boolean {
        if (generation != rulesGeneration.get()) return false
        return try {
            File(context.filesDir, ENGINE_BLOB_FILE)
                .writeBytes(android.util.Base64.decode(base64, android.util.Base64.DEFAULT))
            val fpFile = File(context.filesDir, FIRST_PARTY_ENGINE_BLOB_FILE)
            if (firstPartyBase64.isNullOrEmpty()) {
                fpFile.delete()
            } else {
                fpFile.writeBytes(android.util.Base64.decode(firstPartyBase64, android.util.Base64.DEFAULT))
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun invalidateCachedEngineBlob(context: Context) {
        try {
            File(context.filesDir, ENGINE_BLOB_FILE).delete()
            File(context.filesDir, FIRST_PARTY_ENGINE_BLOB_FILE).delete()
        } catch (_: Exception) {}
    }

    /** True when some enabled list must be skipped for first-party requests in Standard mode. */
    fun needsDistinctFirstPartyEngine(context: Context): Boolean =
        getSubscriptions(context).any { it.isEnabled && !isFirstPartyProtected(it.id) }

    private val HOSTS_LINE_REGEX = Regex("^(0\\.0\\.0\\.0|127\\.0\\.0\\.1)\\s+\\S+")

    /** Peter Lowe's list and similar are hosts files; the engine needs to be told the format. */
    internal fun looksLikeHostsFile(text: String): Boolean {
        var sampled = 0
        var hostsLines = 0
        for (line in text.lineSequence()) {
            val t = line.trim()
            if (t.isEmpty() || t.startsWith("#") || t.startsWith("!")) continue
            sampled++
            if (HOSTS_LINE_REGEX.containsMatchIn(t)) hostsLines++
            if (sampled >= 200) break
        }
        return hostsLines >= 5 && hostsLines * 10 >= sampled * 8
    }

    /** Every enabled list as the engine should receive it, with its format and first-party flag. */
    fun getCompiledRuleLists(context: Context): List<CompiledRuleList> {
        val rulesDir = getRulesDir(context)
        val result = ArrayList<CompiledRuleList>()

        for (sub in getSubscriptions(context).filter { it.isEnabled }) {
            val file = File(rulesDir, "${sub.id}.txt")
            if (!file.exists()) continue
            try {
                val text = file.readText()
                result.add(CompiledRuleList(text, looksLikeHostsFile(text), isFirstPartyProtected(sub.id)))
            } catch (_: Exception) {}
        }
        val custom = getCustomUserRules(context)
        if (custom.isNotBlank()) {
            result.add(CompiledRuleList(custom, false, true))
        }
        if (result.isEmpty()) {
            for (asset in listOf("petal_default_rules.txt", "uassets_advanced_filters.txt")) {
                try {
                    context.assets.open(asset).bufferedReader().use {
                        result.add(CompiledRuleList(it.readText(), false, true))
                    }
                } catch (_: Exception) {}
            }
        }
        return result
    }

    fun getLastUpdatedVersion(context: Context): Long {
        return getSubscriptions(context).maxOfOrNull { it.lastUpdatedMs } ?: 0L
    }

    private val DOMAIN_REGEX = Regex("^[a-z0-9]([a-z0-9-]*[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]*[a-z0-9])?)+$")

    // Request-type / party options that do not narrow a rule to specific sites.
    private val SAFE_RULE_OPTIONS = setOf(
        "third-party", "3p", "important", "all", "script", "image", "xmlhttprequest", "xhr",
        "subdocument", "media", "ping", "other", "font", "stylesheet", "popup"
    )

    /**
     * Reduces one filter-list line to a blockable host, or null when the line cannot be
     * honoured at domain granularity. Handles hosts files, bare domains and Adblock-style
     * `||domain^` network rules (including the common `$third-party,script` option tails,
     * which the previous parser left attached to the domain so those rules never matched).
     * Exception rules (`@@`), cosmetic rules (`##`, `#@#`, ...) and path/regex rules are skipped.
     */
    internal fun parseRuleToDomain(raw: String): String? {
        val line = raw.trim()
        if (line.isEmpty() || line.startsWith("!") || line.startsWith("#") || line.startsWith("[")) return null
        if (line.startsWith("@@")) return null
        if (line.contains("##") || line.contains("#@#") || line.contains("#?#") || line.contains("#$#")) return null

        // hosts-file format: "0.0.0.0 example.com"
        val ws = line.indexOfFirst { it.isWhitespace() }
        if (ws > 0) {
            val first = line.substring(0, ws)
            val second = line.substring(ws).trim().takeWhile { !it.isWhitespace() }.lowercase()
            return if ((first == "0.0.0.0" || first == "127.0.0.1") && DOMAIN_REGEX.matches(second)) second else null
        }

        var rule = line
        val dollar = rule.lastIndexOf('$')
        if (dollar >= 0) {
            val options = rule.substring(dollar + 1).split(',').map { it.trim().lowercase() }
            if (options.any { it !in SAFE_RULE_OPTIONS }) return null
            rule = rule.substring(0, dollar)
        }

        if (rule.startsWith("||")) rule = rule.substring(2)
        rule = rule.removeSuffix("^").removeSuffix(".")
        val candidate = rule.lowercase()
        return if (DOMAIN_REGEX.matches(candidate)) candidate else null
    }

    fun isDomainInActiveSubscriptions(domain: String): Boolean {
        if (domain.isBlank() || compiledRulesCache.isEmpty()) return false
        val clean = domain.lowercase().removePrefix("www.")
        if (compiledRulesCache.contains(clean)) return true
        // Walk the parent domains (a.b.com -> b.com -> com) with O(1) set lookups instead of
        // scanning every rule on every request.
        var dot = clean.indexOf('.')
        while (dot >= 0 && dot < clean.length - 1) {
            if (compiledRulesCache.contains(clean.substring(dot + 1))) return true
            dot = clean.indexOf('.', dot + 1)
        }
        return false
    }
}
