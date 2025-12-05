package be.maurodruwel.tunneldash.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "tunnel_dash_preferences")

class AppPreferences(private val context: Context) {
    
    companion object {
        private val CLOUDFLARE_API_TOKEN = stringPreferencesKey("cloudflare_api_token")
        private val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        private val INSTALLED_CLOUDFLARED_VERSION = stringPreferencesKey("installed_cloudflared_version")
        private val CLOUDFLARED_INSTALLED = booleanPreferencesKey("cloudflared_installed")
        private val FIRST_SETUP_COMPLETE = booleanPreferencesKey("first_setup_complete")
        private val SELECTED_ACCOUNT_ID = stringPreferencesKey("selected_account_id")
    }
    
    val cloudflareApiToken: Flow<String?> = context.dataStore.data.map { preferences ->
        preferences[CLOUDFLARE_API_TOKEN]
    }
    
    val autoCheckUpdates: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[AUTO_CHECK_UPDATES] ?: true
    }
    
    val installedCloudflaredVersion: Flow<String?> = context.dataStore.data.map { preferences ->
        preferences[INSTALLED_CLOUDFLARED_VERSION]
    }
    
    val cloudflaredInstalled: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[CLOUDFLARED_INSTALLED] ?: false
    }
    
    val firstSetupComplete: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[FIRST_SETUP_COMPLETE] ?: false
    }
    
    val selectedAccountId: Flow<String?> = context.dataStore.data.map { preferences ->
        preferences[SELECTED_ACCOUNT_ID]
    }
    
    suspend fun setCloudflareApiToken(token: String) {
        context.dataStore.edit { preferences ->
            preferences[CLOUDFLARE_API_TOKEN] = token
        }
    }
    
    suspend fun setAutoCheckUpdates(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[AUTO_CHECK_UPDATES] = enabled
        }
    }
    
    suspend fun setInstalledCloudflaredVersion(version: String) {
        context.dataStore.edit { preferences ->
            preferences[INSTALLED_CLOUDFLARED_VERSION] = version
            preferences[CLOUDFLARED_INSTALLED] = true
        }
    }
    
    suspend fun setFirstSetupComplete(complete: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[FIRST_SETUP_COMPLETE] = complete
        }
    }
    
    suspend fun setSelectedAccountId(accountId: String) {
        context.dataStore.edit { preferences ->
            preferences[SELECTED_ACCOUNT_ID] = accountId
        }
    }
    
    suspend fun clearAll() {
        context.dataStore.edit { preferences ->
            preferences.clear()
        }
    }
}
