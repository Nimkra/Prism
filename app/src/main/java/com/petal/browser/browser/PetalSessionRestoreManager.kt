package com.petal.browser.browser

import android.content.Context
import android.util.Log
import androidx.annotation.MainThread
import androidx.preference.PreferenceManager
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.petal.browser.R
import com.petal.browser.activity.MainActivity
import com.petal.browser.database.HistoryBookmarkRepository
import com.petal.browser.engine.gecko.PetalEngineStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import mozilla.components.browser.state.action.ContentAction
import mozilla.components.browser.state.action.EngineAction
import mozilla.components.browser.state.action.RestoreCompleteAction
import mozilla.components.browser.state.action.TabListAction
import mozilla.components.browser.state.state.BrowserState
import mozilla.components.browser.state.state.ContentState
import mozilla.components.browser.state.state.TabSessionState
import mozilla.components.browser.state.state.recover.RecoverableTab
import mozilla.components.browser.state.state.recover.TabState
import java.io.File
import java.util.Locale
import java.util.UUID

/**
 * PetalSessionRestoreManager
 * Clears legacy and saved normal-tab state for Prism's no-session-persistence policy.
 *
 * BrowserStore in [PetalEngineStore] remains the source of truth for in-memory tab state.
 */
// Pure plan for restoring the saved session into a store that may already hold tabs.
data class SessionMergePlan(val restoreIds: List<String>, val selectId: String?, val restoreBefore: Boolean)

object SessionMerge {
    // Saved tabs already present are skipped; the intent-created selection stays selected.
    @JvmStatic
    fun plan(
        existingIds: List<String>,
        existingSelectedId: String?,
        savedIds: List<String>,
        savedSelectedId: String?
    ): SessionMergePlan {
        val have = existingIds.toSet()
        val toRestore = savedIds.filter { it !in have }
        val hasExisting = existingIds.isNotEmpty()
        return SessionMergePlan(
            restoreIds = toRestore,
            selectId = if (hasExisting) existingSelectedId else savedSelectedId,
            restoreBefore = hasExisting
        )
    }
}

object PetalSessionRestoreManager {

    private const val TAG = "PetalSessionRestore"

    const val PREF_RESTORE_TABS = "sp_restoreTabs"
    const val PREF_RELOAD_TABS = "sp_reloadTabs"
    const val PREF_RESTORE_ON_RESTART = "restoreOnRestart"

    // Legacy preference keys for one-time migration
    private const val PREF_SESSION_JSON_LEGACY = "tab_session_state_json"
    private const val PREF_SESSION_JSON_BACKUP_LEGACY = "tab_session_state_json_backup"
    private const val PREF_OPEN_TABS_LEGACY = "openTabs"
    private const val DELIMITER_LEGACY = "‚‗‚"

    private val gson = Gson()

    private val SAVE_EXECUTOR: java.util.concurrent.ExecutorService =
        java.util.concurrent.Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "PetalSessionSaveDisk").apply { isDaemon = true }
        }
    @Volatile
    private var pendingSaveFuture: java.util.concurrent.Future<*>? = null

    private data class LegacyTabRecord(
        val persistentTabId: String = "",
        val title: String = "",
        val url: String = "",
        val isIncognito: Boolean = false,
        val isActive: Boolean = false,
        val tabGroupId: String? = null,
        val tabGroupTitle: String? = null,
        val tabGroupColorHex: String? = null
    )

    fun wrapGeckoState(actualState: org.mozilla.geckoview.GeckoSession.SessionState?): mozilla.components.concept.engine.EngineSessionState? {
        if (actualState == null) return null
        return try {
            val cls = Class.forName("mozilla.components.browser.engine.gecko.GeckoEngineSessionState")
            val ctor = cls.getDeclaredConstructor(org.mozilla.geckoview.GeckoSession.SessionState::class.java)
            ctor.isAccessible = true
            ctor.newInstance(actualState) as? mozilla.components.concept.engine.EngineSessionState
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to wrap GeckoSession.SessionState into GeckoEngineSessionState: ${t.message}")
            null
        }
    }

    // Serializes a Gecko [EngineSessionState] to JSON for closed-tab recovery & duplication.
    @JvmStatic
    fun serializeEngineState(state: mozilla.components.concept.engine.EngineSessionState?): String? {
        if (state == null) return null
        return try {
            val cls = state.javaClass
            val getter = cls.methods.firstOrNull {
                it.parameterCount == 0 && (it.name == "getActualState" || it.name.startsWith("getActualState$"))
            }
            val actual = getter?.apply { isAccessible = true }?.invoke(state)
                ?: try {
                    cls.getDeclaredField("actualState").apply { isAccessible = true }.get(state)
                } catch (_: Throwable) { null }
            (actual as? org.mozilla.geckoview.GeckoSession.SessionState)?.toString()
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to serialize EngineSessionState: ${t.message}")
            null
        }
    }

    // Deserializes a previously captured Gecko session JSON string back into [EngineSessionState].
    @JvmStatic
    fun deserializeEngineState(serialized: String?): mozilla.components.concept.engine.EngineSessionState? {
        if (serialized.isNullOrBlank()) return null
        return try {
            val geckoState = org.mozilla.geckoview.GeckoSession.SessionState.fromString(serialized)
            wrapGeckoState(geckoState)
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to deserialize EngineSessionState: ${t.message}")
            null
        }
    }

    /** Compatibility hook retained for lifecycle callers; normal session persistence is disabled. */
    @JvmStatic
    @JvmOverloads
    @MainThread
    fun saveSession(activity: MainActivity, isStopping: Boolean = false) {
        try {
            if (PetalEngineStore.blockWritesUntilRestart) return
            val sp = PreferenceManager.getDefaultSharedPreferences(activity)
            val clearQuit = sp.getBoolean("sp_clear_quit", true) || sp.getBoolean("sp_clear_on_exit", true)
            if (activity.isFinishing && clearQuit) return
            val store = PetalEngineStore.getStore(activity)
            if (!store.state.restoreComplete) return

            // 1. BrowserStore is the source of truth for url/title/selection and engineSessionState
            //    (automatically synchronized by Mozilla engine delegates). Private tabs are never persisted.

            // 2. (selection already lives in BrowserStore; nothing to sync)

            // 3. Flush through the single serialized writer (same path AutoSave uses).
            if (isStopping) {
                val storage = PetalEngineStore.getSessionStorage(activity)
                val snapshot = store.state
                val future = SAVE_EXECUTOR.submit {
                    try {
                        val saved = PetalEngineStore.writeSession(activity, storage, snapshot)
                        Log.d(TAG, "saveSession: flushed ${snapshot.tabs.size} tabs (success=$saved)")
                    } catch (t: Throwable) {
                        Log.w(TAG, "Failed to write session snapshot to disk: ${t.message}", t)
                    }
                }
                pendingSaveFuture = future
                try {
                    future.get(300L, java.util.concurrent.TimeUnit.MILLISECONDS)
                } catch (_: java.util.concurrent.TimeoutException) {
                    Log.w(TAG, "Session disk save timed out after 300ms, continuing in background")
                } catch (t: Throwable) {
                    Log.w(TAG, "Error waiting for session disk save: ${t.message}")
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Error in saveSession: ${t.message}", t)
        }
    }

    fun isHomeUrl(url: String?): Boolean {
        if (url == null || url.trim().isEmpty()) return true
        val clean = url.trim().lowercase(Locale.ROOT)
        return clean == "about:blank" ||
                clean == "about:home" ||
                clean == "petal://home" ||
                clean == "petal://start" ||
                clean.contains("petal_home.html") ||
                clean.startsWith("file:///android_asset/")
    }

    // Checks if a legacy session store exists and migrates it once into Mozilla SessionStorage, then permanently deletes the old data.
    fun performLegacyMigrationIfNeeded(context: Context) {
        val appContext = context.applicationContext
        val sessionFile = File(appContext.filesDir, "mozilla_components_session_storage_gecko.json")
        if (sessionFile.exists() && sessionFile.length() > 0L) {
            // Already using Mozilla SessionStorage, clean any leftover legacy remnants
            cleanLegacyData(appContext)
            return
        }

        try {
            val sp = PreferenceManager.getDefaultSharedPreferences(appContext)
            var legacyJson = sp.getString(PREF_SESSION_JSON_LEGACY, null)

            if (legacyJson.isNullOrBlank()) {
                try {
                    val repo = HistoryBookmarkRepository(appContext)
                    repo.open(false)
                    legacyJson = repo.sessionStateJson
                    repo.close()
                } catch (t: Throwable) {
                    Log.w(TAG, "Failed reading legacy SQLite session: ${t.message}")
                }
            }

            if (legacyJson.isNullOrBlank()) {
                legacyJson = sp.getString(PREF_SESSION_JSON_BACKUP_LEGACY, null)
            }

            val recordsToMigrate = mutableListOf<LegacyTabRecord>()

            if (!legacyJson.isNullOrBlank()) {
                try {
                    val listType = object : TypeToken<List<LegacyTabRecord>>() {}.type
                    val parsed: List<LegacyTabRecord>? = gson.fromJson(legacyJson, listType)
                    if (!parsed.isNullOrEmpty()) {
                        recordsToMigrate.addAll(parsed.filter { !it.isIncognito })
                    }
                } catch (t: Throwable) {
                    Log.w(TAG, "Failed parsing legacy session JSON: ${t.message}")
                }
            }

            // Fallback: check legacy delimited URLs
            if (recordsToMigrate.isEmpty()) {
                val legacyDelimited = sp.getString(PREF_OPEN_TABS_LEGACY, null)
                if (!legacyDelimited.isNullOrBlank()) {
                    val urls = legacyDelimited.split(DELIMITER_LEGACY)
                    for (u in urls) {
                        val trimmed = u.trim()
                        if (trimmed.isNotBlank()) {
                            recordsToMigrate.add(
                                LegacyTabRecord(
                                    persistentTabId = "tab_migrated_${System.currentTimeMillis()}_${UUID.randomUUID().toString().substring(0, 8)}",
                                    title = "Prism",
                                    url = trimmed
                                )
                            )
                        }
                    }
                }
            }

            if (recordsToMigrate.isNotEmpty()) {
                Log.i(TAG, "Migrating ${recordsToMigrate.size} legacy tabs into Mozilla SessionStorage")
                val tabs = mutableListOf<TabSessionState>()
                var activeId: String? = null

                for (rec in recordsToMigrate) {
                    val id = if (rec.persistentTabId.isNotBlank()) {
                        rec.persistentTabId
                    } else {
                        "tab_migrated_${System.currentTimeMillis()}_${UUID.randomUUID().toString().substring(0, 8)}"
                    }

                    if (rec.isActive && activeId == null) {
                        activeId = id
                    }

                    if (!rec.tabGroupId.isNullOrBlank()) {
                        PetalTabMetadataStore.setGroup(
                            appContext,
                            id,
                            rec.tabGroupId,
                            rec.tabGroupTitle,
                            rec.tabGroupColorHex
                        )
                    }

                    val effectiveUrl = if (rec.url.isBlank() || isHomeUrl(rec.url)) "about:blank" else rec.url
                    val effectiveTitle = if (rec.title.isBlank() || isHomeUrl(rec.url)) "Prism" else rec.title

                    tabs.add(
                        TabSessionState(
                            id = id,
                            content = ContentState(
                                url = effectiveUrl,
                                title = effectiveTitle,
                                private = false
                            )
                        )
                    )
                }

                val finalActiveId = activeId ?: tabs.firstOrNull()?.id
                val migratedState = BrowserState(
                    tabs = tabs,
                    selectedTabId = finalActiveId
                )

                val storage = PetalEngineStore.getSessionStorage(appContext)
                storage.save(migratedState)
                Log.i(TAG, "Successfully migrated ${tabs.size} tabs into Mozilla SessionStorage")
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Error during legacy session migration: ${t.message}", t)
        } finally {
            cleanLegacyData(appContext)
        }
    }

    private fun cleanLegacyData(context: Context) {
        try {
            val sp = PreferenceManager.getDefaultSharedPreferences(context)
            sp.edit()
                .remove(PREF_SESSION_JSON_LEGACY)
                .remove(PREF_SESSION_JSON_BACKUP_LEGACY)
                .remove(PREF_OPEN_TABS_LEGACY)
                .apply()

            val repo = HistoryBookmarkRepository(context)
            repo.open(true)
            repo.clearSessionStateJson()
            repo.close()

            File(context.noBackupFilesDir, "petal_tab_state").deleteRecursively()
        } catch (t: Throwable) {
            Log.w(TAG, "Error cleaning legacy session data: ${t.message}")
        }
    }

    /** Clears any legacy or saved tab URLs and starts with an empty normal-tab store. */
    @JvmStatic
    fun restoreSession(activity: MainActivity): Boolean {
        val store = PetalEngineStore.getStore(activity)
        if (store.state.restoreComplete) {
            Log.i(TAG, "Session initialization already completed for this process")
            return true
        }

        clearSession(activity)
        PetalEngineStore.markRestoreComplete(activity)
        Log.i(TAG, "Normal tab session restoration is disabled; cleared persisted tab URLs")
        return false
    }

    // Normal tab URLs and session state are excluded from backups.
    @JvmStatic
    fun exportSessionForBackup(context: Context): String? = null

    // Imported tab URLs are deliberately ignored because normal session persistence is disabled.
    @JvmStatic
    fun importSessionFromBackup(context: Context, payload: String?): Boolean {
        if (payload.isNullOrBlank()) return false
        Log.i(TAG, "Ignoring imported tab sessions because normal tab persistence is disabled")
        return false
    }

    // Clears persisted tab session storage and sidecar metadata.
    @JvmStatic
    fun clearSession(context: Context?) {
        if (context == null) return
        try {
            PetalEngineStore.blockWritesUntilRestart = true
            PetalTabMetadataStore.clear(context)
            PetalEngineStore.deleteSessionFiles(context)
            cleanLegacyData(context)
            PreferenceManager.getDefaultSharedPreferences(context).edit()
                .remove(PREF_RESTORE_ON_RESTART)
                .apply()
            // Closed-tab titles/URLs and page screenshots are history too: a cleared session must not
            // leave them behind in the Recently Closed vault or the thumbnail cache.
            try {
                com.petal.browser.unit.PetalRecentlyClosedManager.init(context)
                com.petal.browser.unit.PetalRecentlyClosedManager.clear()
            } catch (t: Throwable) {
                Log.w(TAG, "Failed to clear recently closed tabs", t)
            }
            try {
                com.petal.browser.unit.TabThumbnailCache.clear()
            } catch (t: Throwable) {
                Log.w(TAG, "Failed to clear tab thumbnail cache", t)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Error clearing session storage", t)
        }
    }
}
