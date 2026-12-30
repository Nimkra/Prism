package com.petal.browser.download

import android.net.Uri
import java.util.concurrent.ConcurrentHashMap

/**
 * PetalGeckoCookieBridge
 * Short-lived in-memory cookie cache used to identify authenticated fallback downloads.
 * Cookie values are never forwarded to external download managers.
 *
 * Problem Solved:
 * GeckoView maintains its own internal cookie jar and never writes to Chromium's
 * legacy [android.webkit.CookieManager]. Previously, download paths queried
 * webkit's CookieManager, returning empty or stale cookies which broke authenticated
 * downloads.
 *
 * Page-wide cookie capture was removed with the media-sniffer extension. Gecko's own
 * download service remains responsible for authenticated in-app downloads.
 */
object PetalGeckoCookieBridge {

    // Captured cookies are a snapshot of what the page could see; they go stale, so they expire.
    private const val TTL_MS = 30 * 60 * 1000L

    internal class Cached(val value: String, val at: Long)

    private val standardCookieCache = ConcurrentHashMap<String, Cached>()
    private val privateCookieCache = ConcurrentHashMap<String, Cached>()

    // Test hook: swap the clock.
    @Volatile internal var clock: () -> Long = System::currentTimeMillis

    @JvmStatic
    fun recordCookies(url: String, cookies: String, isPrivate: Boolean = false) {
        if (url.isBlank() || cookies.isBlank()) return
        val host = extractHost(url) ?: return
        val cache = if (isPrivate) privateCookieCache else standardCookieCache
        cache[host] = Cached(cookies, clock())
    }

    @JvmStatic
    @JvmOverloads
    fun getCookies(url: String, isPrivate: Boolean = false): String? {
        if (url.isBlank()) return null
        val host = extractHost(url) ?: return null
        val cache = if (isPrivate) privateCookieCache else standardCookieCache

        val now = clock()
        cache.entries.removeAll { now - it.value.at > TTL_MS }

        // 1. Direct or suffix domain match from the captured cache
        val cached = (cache[host] ?: cache.entries.firstOrNull { (k, _) ->
            host == k || host.endsWith(".$k") || k.endsWith(".$host")
        }?.value)?.value

        if (!cached.isNullOrBlank()) {
            return cached
        }

        return null
    }

    @JvmStatic
    @JvmOverloads
    fun hasCookies(url: String, isPrivate: Boolean = false): Boolean {
        return !getCookies(url, isPrivate).isNullOrBlank()
    }

    @JvmStatic
    @JvmOverloads
    fun getCookieCount(url: String, isPrivate: Boolean = false): Int {
        val cookies = getCookies(url, isPrivate) ?: return 0
        return cookies.split(";").count { it.isNotBlank() }
    }

    @JvmStatic
    fun clearPrivateCookies() {
        privateCookieCache.clear()
    }

    @JvmStatic
    fun clearAllCookies() {
        standardCookieCache.clear()
        privateCookieCache.clear()
    }

    @JvmStatic
    fun clearCookiesForHost(hostOrUrl: String) {
        val host = extractHost(hostOrUrl) ?: return
        standardCookieCache.remove(host)
        privateCookieCache.remove(host)
        standardCookieCache.keys.filter { it.endsWith(".$host") || host.endsWith(".$it") }.forEach {
            standardCookieCache.remove(it)
        }
        privateCookieCache.keys.filter { it.endsWith(".$host") || host.endsWith(".$it") }.forEach {
            privateCookieCache.remove(it)
        }
    }

    private fun extractHost(url: String): String? {
        return try {
            val normalized = if (url.contains("://")) url else "https://$url"
            val host = java.net.URI(normalized).host ?: Uri.parse(normalized).host
            host?.lowercase()?.removePrefix("www.")
        } catch (_: Throwable) {
            null
        }
    }
}
