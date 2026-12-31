package com.petal.browser

import android.app.Activity
import android.app.ActivityManager
import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.os.Bundle
import android.os.Process
import android.util.Log
import androidx.preference.PreferenceManager
import com.petal.browser.predictive.PetalPredictiveJunction
import com.petal.browser.unit.PetalAndroidUtils
import com.petal.browser.unit.PetalBrowserUtils
import com.petal.browser.unit.TabThumbnailCache
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

// Custom Application class for Prism Browser written in Kotlin. Initializes predictive junctions and Gecko runtime during early app process launch.
@HiltAndroidApp
class PetalApplication : Application(), androidx.work.Configuration.Provider {

    override val workManagerConfiguration: androidx.work.Configuration
        get() = androidx.work.Configuration.Builder()
            .setMinimumLoggingLevel(android.util.Log.DEBUG)
            .build()

    private var lastNightModeBits: Int = 0
    private var startedActivityCount: Int = 0
    private var liveMainActivityCount: Int = 0
    private var lastActivityRef: java.lang.ref.WeakReference<Activity>? = null

    override fun attachBaseContext(base: Context) {
        try {
            if (isMainProcess(base)) {
                com.petal.browser.logger.PetalAppLogger.init(base)
            }
        } catch (_: Throwable) {}
        super.attachBaseContext(PetalAndroidUtils.applyLanguage(base))
    }

    override fun onCreate() {
        super.onCreate()
        // GeckoView starts helper processes for GPU, content tabs and crash
        // handling. Android creates our Application in each of them too. Only the
        // main browser process should run app/logger/pref/GeckoRuntime initialization.
        if (!isMainProcess()) {
            Log.i(TAG, "Skipping browser initialization in helper process")
            return
        }
        migrateCookieExitPreference()
        PetalBrowserUtils.clearStoredSearchTerms(this)
        try {
            com.petal.browser.browser.PetalSessionRestoreManager.clearSession(this)
        } catch (e: Exception) {
            com.petal.browser.logger.PetalAppLogger.e(TAG, "Failed to purge persisted tab sessions", e)
        }
        com.petal.browser.download.PetalDownloadResumer.install(this)
        instance = this
        com.petal.browser.ui.glass.GlassPrefs.init(this)
        // Initializes default user preferences and settings.

        // One-time migration: purge stale Google Lens / snap photo provider preference
        try {
            val petalPrefs = getSharedPreferences("petal_settings", Context.MODE_PRIVATE)
            if (petalPrefs.contains("sp_snap_photo_provider")) {
                petalPrefs.edit().remove("sp_snap_photo_provider").apply()
            }
            val defaultSp = PreferenceManager.getDefaultSharedPreferences(this)
            if (defaultSp.contains("sp_snap_photo_provider")) {
                defaultSp.edit().remove("sp_snap_photo_provider").apply()
            }
        } catch (_: Throwable) {}

        try {
            com.petal.browser.logger.PetalAppLogger.init(this)
            com.petal.browser.logger.PetalLiveLogEngine.init(this)
            if (BuildConfig.DEBUG) {
                com.petal.browser.logger.PetalMainThreadWatchdog.start()
                com.petal.browser.engine.gecko.PetalEngineBridge.selfCheckReflection(this)
            }
            com.petal.browser.download.PetalNotificationChannelOptimizer.install()

            val runtime = com.petal.browser.engine.gecko.PetalGeckoRuntime.getOrCreate(this)
            // Stage 2: Call GeckoRuntime.warmUp() once on the main process after runtime creation
            runtime.warmUp()

            CoroutineScope(Dispatchers.IO).launch {
                purgeLegacyBrowsingHistory()
                com.petal.browser.unit.PetalPasswordDataRemovalMigration.run(this@PetalApplication)
            }

            // GeckoView engine and SessionStorage construction require the UI thread. Defer
            // this until Application.onCreate returns so it does not delay activity startup.
            CoroutineScope(Dispatchers.Main).launch {
                try {
                    com.petal.browser.engine.gecko.PetalEngineStore.getEngine(this@PetalApplication)
                    Log.i(TAG, "Initialized GeckoEngine at application start for WebCompat")
                } catch (t: Throwable) {
                    Log.w(TAG, "Failed to initialize GeckoEngine at application start: ${t.message}")
                }
                // SessionStorage/AutoSave are not initialized: normal tab URLs are not persisted.
            }
            com.petal.browser.browser.PetalAdBlockEngine.ensureInitialized(this)
            PetalPredictiveJunction.init(
                PreferenceManager.getDefaultSharedPreferences(this)
            )
            TabThumbnailCache.initDiskCache(this)
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    com.petal.browser.compose.tabs.PetalWorkspaceManager.migrateWorkspaceChipsVisibility(this@PetalApplication)
                } catch (t: Throwable) {
                    Log.w(TAG, "Workspace chips migration failed", t)
                }
            }
            try {
                com.petal.browser.profile.PetalProfileManager.init(this)
                com.petal.browser.wallpaper.PetalWallpaperManager.init(this)
                com.petal.browser.collections.PetalCollectionManager.init(this)
            } catch (t: Throwable) {
                Log.w(TAG, "Early profile and wallpaper initialization failed", t)
            }
            Log.i(TAG, "Early engine initialization complete")
        } catch (e: Exception) {
            Log.e(TAG, "Failed early engine init", e)
        }

        // If Liquid Glass widgets are enabled but the wallpaper copy is missing (fresh install, or the
        // file was cleared), extract the current system wallpaper now so placed widgets can render
        // their glass on first compose, without requiring the user to open the aligner first.
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
                if (activity is com.petal.browser.activity.MainActivity) {
                    liveMainActivityCount++
                }
            }
            override fun onActivityStarted(activity: Activity) {
                if (startedActivityCount == 0) {
                    PetalBrowserUtils.resetClearOnExitState()
                    PetalBrowserUtils.setLiveSessionActive(true)
                }
                startedActivityCount++
                lastActivityRef = java.lang.ref.WeakReference(activity)
            }
            override fun onActivityResumed(activity: Activity) {
                com.petal.browser.engine.gecko.PetalGeckoRuntime.setForegroundActivity(activity)
            }
            override fun onActivityPaused(activity: Activity) {
                if (com.petal.browser.engine.gecko.PetalGeckoRuntime.getForegroundActivity() === activity) {
                    com.petal.browser.engine.gecko.PetalGeckoRuntime.setForegroundActivity(null)
                }
            }
            override fun onActivityStopped(activity: Activity) {
                startedActivityCount = maxOf(0, startedActivityCount - 1)
                if (startedActivityCount == 0 && activity.isFinishing) {
                    PetalBrowserUtils.setLiveSessionActive(false)
                }
                if (startedActivityCount == 0 && activity.isFinishing && liveMainActivityCount <= 1 &&
                    (activity is com.petal.browser.activity.MainActivity || liveMainActivityCount == 0)
                ) {
                    com.petal.browser.logger.PetalAppLogger.markCleanExit(this@PetalApplication)
                    PetalBrowserUtils.clearOnExit(this@PetalApplication)
                }
            }
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {
                if (activity is com.petal.browser.activity.MainActivity) {
                    liveMainActivityCount = maxOf(0, liveMainActivityCount - 1)
                }
                if (startedActivityCount == 0 && activity.isFinishing && liveMainActivityCount == 0) {
                    PetalBrowserUtils.setLiveSessionActive(false)
                    com.petal.browser.logger.PetalAppLogger.markCleanExit(this@PetalApplication)
                    PetalBrowserUtils.clearOnExit(this@PetalApplication)
                }
            }
        })

        // One-time migration from sp_app_launch_animation -> sp_launch_style ("quantum" / "intro").
        try {
            com.petal.browser.compose.splash.PetalSplashState.migrateLaunchStyleIfNeeded(
                PreferenceManager.getDefaultSharedPreferences(this)
            )
        } catch (_: Throwable) {}

        lastNightModeBits = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK

        // Live theme updates + custom (seed-based) palette cache + palette mixing.
        try {
            com.petal.browser.ui.theme.PetalThemePrefs.install(this)
            com.petal.browser.ui.theme.PetalCustomPalette.install(this)
            com.petal.browser.ui.theme.PetalPaletteMix.install(this)
        } catch (t: Throwable) {
            Log.w(TAG, "Theme prefs init failed", t)
        }

    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (!isMainProcess()) return
        try {
            com.petal.browser.engine.gecko.PetalGeckoRuntime.onTrimMemory(this, level)
            com.petal.browser.engine.gecko.PetalEngineStore.onLowMemory(this, level)
        } catch (_: Throwable) {}
    }

    private fun migrateCookieExitPreference() {
        val sp = PreferenceManager.getDefaultSharedPreferences(this)
        if (sp.contains(PREF_CLEAR_COOKIES_ON_EXIT)) return

        val hasLegacyValue = sp.contains("sp_clear_quit") || sp.contains("sp_clear_on_exit")
        val enabled = if (hasLegacyValue) {
            sp.getBoolean("sp_clear_quit", true) || sp.getBoolean("sp_clear_on_exit", true)
        } else {
            true
        }
        sp.edit()
            .putBoolean(PREF_CLEAR_COOKIES_ON_EXIT, enabled)
            .remove("sp_clear_quit")
            .remove("sp_clear_on_exit")
            .apply()
    }

    private fun purgeLegacyBrowsingHistory() {
        val sp = PreferenceManager.getDefaultSharedPreferences(this)
        if (sp.getBoolean(PREF_HISTORY_REMOVED, false)) return
        try {
            if (!com.petal.browser.database.PetalPlacesProvider.clearHistory(this)) {
                Log.e(TAG, "Could not purge stored Places history; migration will retry next launch")
                return
            }
            val repo = com.petal.browser.database.HistoryBookmarkRepository(this)
            repo.open(true)
            repo.clearTable(com.petal.browser.database.HistoryBookmarkContract.TABLE_HISTORY)
            repo.close()
            PetalBrowserUtils.clearStoredSearchTerms(this)
            if (!sp.edit().putBoolean(PREF_HISTORY_REMOVED, true).commit()) {
                Log.e(TAG, "Could not persist history-removal migration state")
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to remove old browsing history; migration will retry next launch", t)
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        if (!isMainProcess()) return
        try {
            com.petal.browser.engine.gecko.PetalGeckoRuntime.onLowMemory(this)
            com.petal.browser.engine.gecko.PetalEngineStore.onLowMemory(this, android.content.ComponentCallbacks2.TRIM_MEMORY_COMPLETE)
            com.petal.browser.unit.TabThumbnailCache.clearMemory()
        } catch (_: Throwable) {}
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val nightModeBits = newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK
        if (nightModeBits != lastNightModeBits) {
            lastNightModeBits = nightModeBits
        }
    }

    private fun isMainProcess(context: Context = this): Boolean {
        val processName = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            Application.getProcessName()
        } else {
            val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            activityManager?.runningAppProcesses
                ?.firstOrNull { it.pid == Process.myPid() }
                ?.processName
        }
        return processName == context.packageName
    }

    companion object {
        private const val PREF_CLEAR_COOKIES_ON_EXIT = "sp_clear_cookies_on_exit"
        private const val PREF_HISTORY_REMOVED = "sp_history_removed_v1"
        private const val TAG = "PetalApplication"
        @JvmField
        var instance: PetalApplication? = null

        @JvmStatic
        fun getInstance(): PetalApplication? = instance

        @JvmStatic
        fun getAppContext(): Context? = instance?.applicationContext ?: instance
    }
}
