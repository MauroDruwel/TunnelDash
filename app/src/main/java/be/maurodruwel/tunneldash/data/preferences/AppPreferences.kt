package be.maurodruwel.tunneldash.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import be.maurodruwel.tunneldash.data.security.TokenCipher
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "tunnel_dash_preferences")

/**
 * Type-safe wrapper around the DataStore-backed preferences.
 * The Cloudflare API token is encrypted at rest via [TokenCipher].
 */
class AppPreferences(context: Context) {

    private val tokenCipher = TokenCipher()
    private val dataStore = context.applicationContext.dataStore

    companion object {
        private const val ENCRYPTED_PREFIX = "enc:v1:"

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

    private val moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    private val protocolMapType = Types.newParameterizedType(
        Map::class.java,
        String::class.java,
        Boolean::class.javaObjectType,
    )
    private val protocolMapAdapter = moshi.adapter<Map<String, Boolean>>(protocolMapType)

    val cloudflareApiToken: Flow<String?> = dataStore.data.mapNotNull { prefs ->
        val stored = prefs[CLOUDFLARE_API_TOKEN] ?: return@mapNotNull null
        // Legacy plaintext migration: previously stored tokens were not encrypted.
        if (stored.startsWith(ENCRYPTED_PREFIX)) {
            tokenCipher.decrypt(stored.removePrefix(ENCRYPTED_PREFIX))
        } else {
            stored
        }
    }

    val firstSetupComplete: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[FIRST_SETUP_COMPLETE] ?: false
    }

    val selectedAccountId: Flow<String?> = dataStore.data.map { prefs ->
        prefs[SELECTED_ACCOUNT_ID]
    }

    val cachedTunnelsJson: Flow<String?> = dataStore.data.map { prefs ->
        prefs[CACHED_TUNNELS_JSON]
    }

    val lastRefreshTimestamp: Flow<Long?> = dataStore.data.map { prefs ->
        prefs[LAST_REFRESH_TIMESTAMP]
    }

    val hideHttpProtocols: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[HIDE_HTTP_PROTOCOLS] ?: false
    }

    val hideIpInfo: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[HIDE_IP_INFO] ?: false
    }

    val hideOfflineTunnels: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[HIDE_OFFLINE_TUNNELS] ?: false
    }

    val latestCloudflaredVersion: Flow<String?> = dataStore.data.map { prefs ->
        prefs[LATEST_CLOUDFLARED_VERSION]
    }

    val portRangeStart: Flow<String?> = dataStore.data.map { prefs ->
        prefs[PORT_RANGE_START]
    }

    /** Protocol toggle state keyed by "tunnelId_hostname_serviceUrl". */
    val enabledProtocols: Flow<Map<String, Boolean>> = dataStore.data.map { prefs ->
        val json = prefs[ENABLED_PROTOCOLS_JSON] ?: return@map emptyMap()
        runCatching { protocolMapAdapter.fromJson(json) }.getOrNull() ?: emptyMap()
    }

    suspend fun setCloudflareApiToken(token: String) {
        val encrypted = ENCRYPTED_PREFIX + tokenCipher.encrypt(token)
        dataStore.edit { prefs ->
            prefs[CLOUDFLARE_API_TOKEN] = encrypted
        }
    }

    suspend fun setFirstSetupComplete(complete: Boolean) {
        dataStore.edit { prefs ->
            prefs[FIRST_SETUP_COMPLETE] = complete
        }
    }

    suspend fun setSelectedAccountId(accountId: String) {
        dataStore.edit { prefs ->
            prefs[SELECTED_ACCOUNT_ID] = accountId
        }
    }

    suspend fun setCachedTunnelsJson(json: String) {
        dataStore.edit { prefs ->
            prefs[CACHED_TUNNELS_JSON] = json
        }
    }

    suspend fun setLastRefreshTimestamp(timestamp: Long) {
        dataStore.edit { prefs ->
            prefs[LAST_REFRESH_TIMESTAMP] = timestamp
        }
    }

    suspend fun setHideHttpProtocols(hide: Boolean) {
        dataStore.edit { prefs ->
            prefs[HIDE_HTTP_PROTOCOLS] = hide
        }
    }

    suspend fun setHideIpInfo(hide: Boolean) {
        dataStore.edit { prefs ->
            prefs[HIDE_IP_INFO] = hide
        }
    }

    suspend fun setHideOfflineTunnels(hide: Boolean) {
        dataStore.edit { prefs ->
            prefs[HIDE_OFFLINE_TUNNELS] = hide
        }
    }

    suspend fun setLatestCloudflaredVersion(version: String) {
        dataStore.edit { prefs ->
            prefs[LATEST_CLOUDFLARED_VERSION] = version
        }
    }

    suspend fun setEnabledProtocols(enabledProtocols: Map<String, Boolean>) {
        val json = protocolMapAdapter.toJson(enabledProtocols)
        dataStore.edit { prefs ->
            prefs[ENABLED_PROTOCOLS_JSON] = json
        }
    }

    suspend fun setPortRangeStart(portStart: String) {
        dataStore.edit { prefs ->
            prefs[PORT_RANGE_START] = portStart
        }
    }

    suspend fun clearAll() {
        dataStore.edit { prefs ->
            prefs.clear()
        }
    }
}
