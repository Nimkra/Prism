package com.petal.browser.unit

import android.content.Context
import androidx.preference.PreferenceManager
import com.petal.browser.logger.PetalAppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import mozilla.components.lib.dataprotect.SecureAbove22Preferences
import mozilla.components.service.sync.logins.SyncableLoginsStorage
import java.io.File
import java.security.KeyStore

object PetalPasswordDataRemovalMigration {
    private const val PREF_REMOVED = "sp_password_vault_removed_v1"
    private const val LOGIN_STORAGE = "petal_fxa_logins"
    private const val VAULT_KEY_ALIAS = "PetalVaultKey_v1"

    fun run(context: Context) {
        val appContext = context.applicationContext
        val preferences = PreferenceManager.getDefaultSharedPreferences(appContext)
        if (preferences.getBoolean(PREF_REMOVED, false)) return

        try {
            val logins = SyncableLoginsStorage(
                appContext,
                lazy { SecureAbove22Preferences(appContext, LOGIN_STORAGE, false) }
            )
            runBlocking(Dispatchers.IO) { logins.wipeLocal() }

            listOf(
                "petal_vault.enc",
                "petal_vault.enc.bak",
                "petal_vault.enc.unreadable",
                "petal_vault.enc.migrated"
            ).forEach { name ->
                val file = File(appContext.filesDir, name)
                if (file.exists() && !file.delete()) {
                    throw IllegalStateException("Could not remove saved password data file: $name")
                }
            }

            if (!appContext.getSharedPreferences(LOGIN_STORAGE, Context.MODE_PRIVATE)
                    .edit().clear().commit()
            ) {
                throw IllegalStateException("Could not clear saved password storage preferences")
            }
            KeyStore.getInstance("AndroidKeyStore").apply {
                load(null)
                if (containsAlias(VAULT_KEY_ALIAS)) deleteEntry(VAULT_KEY_ALIAS)
            }
            if (!preferences.edit()
                    .remove("sp_login_autofill_enabled")
                    .putBoolean(PREF_REMOVED, true)
                    .commit()
            ) {
                throw IllegalStateException("Could not persist password-data removal migration state")
            }
        } catch (t: Throwable) {
            PetalAppLogger.e("PasswordDataRemoval", "Failed to remove saved password data; migration will retry next launch", t)
        }
    }
}
