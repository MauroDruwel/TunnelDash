package be.maurodruwel.tunneldash.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "tunnel_dash_preferences")

class AppPreferences(private val context: Context) {

    companion object {
        private val CLOUDFLARE_API_TOKEN = stringPreferencesKey("cloudflare_api_token")
        private val FIRST_SETUP_COMPLETE = booleanPreferencesKey("first_setup_complete")
        private val SELECTED_ACCOUNT_ID = stringPreferencesKey("selected_account_id")
        private val CACHED_TUNNELS_JSON = stringPreferencesKey("cached_tunnels_json")
        private val LAST_REFRESH_TIMESTAMP = longPreferencesKey("last_refresh_timestamp")
        private val HIDE_HTTP_PROTOCOLS = booleanPreferencesKey("hide_http_protocols")
        private val HIDE_IP_INFO = booleanPreferencesKey("hide_ip_info")
        private val HIDE_OFFLINE_TUNNELS = booleanPreferencesKey("hide_offline_tunnels")
        private val LATEST_CLOUDFLARED_VERSION = stringPreferencesKey("latest_cloudflared_version")
        private val ENABLED_PROTOCOLS_JSON = stringPreferencesKey("enabled_protocols_json")
        private val PORT_RANGE_START = stringPreferencesKey("port_range_start")
    }

    val cloudflareApiToken: Flow<String?> = context.dataStore.data.map { preferences ->
        preferences[CLOUDFLARE_API_TOKEN]
    }

    val firstSetupComplete: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[FIRST_SETUP_COMPLETE] ?: false
    }

    val selectedAccountId: Flow<String?> = context.dataStore.data.map { preferences ->
        preferences[SELECTED_ACCOUNT_ID]
    }

    val cachedTunnelsJson: Flow<String?> = context.dataStore.data.map { preferences ->
        preferences[CACHED_TUNNELS_JSON]
    }

    val lastRefreshTimestamp: Flow<Long?> = context.dataStore.data.map { preferences ->
        preferences[LAST_REFRESH_TIMESTAMP]
    }

    val hideHttpProtocols: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[HIDE_HTTP_PROTOCOLS] ?: false
    }

    val hideIpInfo: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[HIDE_IP_INFO] ?: false
    }

    val hideOfflineTunnels: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[HIDE_OFFLINE_TUNNELS] ?: false
    }

    val latestCloudflaredVersion: Flow<String?> = context.dataStore.data.map { preferences ->
        preferences[LATEST_CLOUDFLARED_VERSION]
    }

    val enabledProtocolsJson: Flow<String?> = context.dataStore.data.map { preferences ->
        preferences[ENABLED_PROTOCOLS_JSON]
    }

    val portRangeStart: Flow<String?> = context.dataStore.data.map { preferences ->
        preferences[PORT_RANGE_START]
    }

    suspend fun setCloudflareApiToken(token: String) {
        context.dataStore.edit { preferences ->
            preferences[CLOUDFLARE_API_TOKEN] = token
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

    suspend fun setCachedTunnelsJson(json: String) {
        context.dataStore.edit { preferences ->
            preferences[CACHED_TUNNELS_JSON] = json
        }
    }

    suspend fun setLastRefreshTimestamp(timestamp: Long) {
        context.dataStore.edit { preferences ->
            preferences[LAST_REFRESH_TIMESTAMP] = timestamp
        }
    }

    suspend fun setHideHttpProtocols(hide: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[HIDE_HTTP_PROTOCOLS] = hide
        }
    }

    suspend fun setHideIpInfo(hide: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[HIDE_IP_INFO] = hide
        }
    }

    suspend fun setHideOfflineTunnels(hide: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[HIDE_OFFLINE_TUNNELS] = hide
        }
    }

    suspend fun setLatestCloudflaredVersion(version: String) {
        context.dataStore.edit { preferences ->
            preferences[LATEST_CLOUDFLARED_VERSION] = version
        }
    }

    suspend fun setEnabledProtocolsJson(json: String) {
        context.dataStore.edit { preferences ->
            preferences[ENABLED_PROTOCOLS_JSON] = json
        }
    }

    suspend fun setPortRangeStart(portStart: String) {
        context.dataStore.edit { preferences ->
            preferences[PORT_RANGE_START] = portStart
        }
    }

    suspend fun clearAll() {
        context.dataStore.edit { preferences ->
            preferences.clear()
        }
    }
}
