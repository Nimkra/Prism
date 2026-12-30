package com.petal.browser.compose.splash

import android.content.SharedPreferences
import com.petal.browser.compose.settings.PetalSettingsSearchIndex
import com.petal.browser.compose.settings.SettingsCategory
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class PetalSplashStateTest {

    private class FakePreferences : SharedPreferences {
        private val map = linkedMapOf<String, Any?>()

        override fun getAll(): MutableMap<String, *> = map.toMutableMap()
        override fun getString(key: String?, defValue: String?): String? =
            (map[key] as? String) ?: defValue
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            defValues
        override fun getInt(key: String?, defValue: Int): Int = (map[key] as? Int) ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = (map[key] as? Long) ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = (map[key] as? Float) ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean =
            (map[key] as? Boolean) ?: defValue
        override fun contains(key: String?): Boolean = map.containsKey(key)

        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            private val pending = linkedMapOf<String, Any?>()
            private var clearAll = false

            override fun putString(key: String?, value: String?): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor = this
            override fun putInt(key: String?, value: Int): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun putLong(key: String?, value: Long): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun putFloat(key: String?, value: Float): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun remove(key: String?): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = REMOVE_SENTINEL
            }
            override fun clear(): SharedPreferences.Editor = apply { clearAll = true }

            override fun commit(): Boolean {
                apply()
                return true
            }

            override fun apply() {
                if (clearAll) map.clear()
                for ((key, value) in pending) {
                    if (value === REMOVE_SENTINEL) map.remove(key) else map[key] = value
                }
            }
        }

        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}

        private companion object {
            val REMOVE_SENTINEL = Any()
        }
    }

    @Before
    fun resetSplashState() {
        PetalSplashState.hasShownThisSession = false
        PetalSplashState.hasTriggeredLaunchRippleThisSession = false
        PetalSplashState.splashActive.value = false
    }

    @Test
    fun legacyLaunchAnimationTrueMigratesOnceToQuantum() {
        val preferences = FakePreferences().apply {
            edit().putBoolean(PetalSplashState.PREF_LEGACY_APP_LAUNCH_ANIMATION, true).apply()
        }

        assertEquals(PetalSplashState.STYLE_QUANTUM, PetalSplashState.resolveLaunchStyle(preferences))
        preferences.edit().putBoolean(PetalSplashState.PREF_LEGACY_APP_LAUNCH_ANIMATION, false).apply()
        assertEquals(PetalSplashState.STYLE_QUANTUM, PetalSplashState.resolveLaunchStyle(preferences))
    }

    @Test
    fun legacyLaunchAnimationFalseMigratesToIntro() {
        val preferences = FakePreferences().apply {
            edit().putBoolean(PetalSplashState.PREF_LEGACY_APP_LAUNCH_ANIMATION, false).apply()
        }

        assertEquals(PetalSplashState.STYLE_INTRO, PetalSplashState.resolveLaunchStyle(preferences))
    }

    @Test
    fun launchSplashOnlyPlaysForQuantumOncePerSession() {
        val preferences = FakePreferences().apply {
            edit().putString(PetalSplashState.PREF_LAUNCH_STYLE, PetalSplashState.STYLE_QUANTUM).apply()
        }
        assertTrue(PetalSplashState.shouldPlayLaunchSplash(preferences))

        PetalSplashState.hasShownThisSession = true
        assertFalse(PetalSplashState.shouldPlayLaunchSplash(preferences))
    }

    @Test
    fun launchStyleAndRippleRemainSearchable() {
        val items = PetalSettingsSearchIndex.allItems
        assertTrue(items.any { it.id == "app_icon_intro" && it.category == SettingsCategory.APP_ICON })
        assertTrue(items.any { it.id == "app_icon_ripple" && it.category == SettingsCategory.APP_ICON })
    }
}
