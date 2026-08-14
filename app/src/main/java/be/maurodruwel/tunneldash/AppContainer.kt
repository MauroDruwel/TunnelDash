package be.maurodruwel.tunneldash

import android.content.Context
import be.maurodruwel.tunneldash.data.preferences.AppPreferences
import be.maurodruwel.tunneldash.data.repository.CloudflareRepository

/**
 * Lightweight manual dependency container. Keeps construction in one place
 * and makes dependencies trivially replaceable in tests.
 */
object AppContainer {

    @Volatile
    private var preferences: AppPreferences? = null

    @Volatile
    private var repository: CloudflareRepository? = null

    fun getPreferences(context: Context): AppPreferences {
        return preferences ?: synchronized(this) {
            preferences ?: AppPreferences(context.applicationContext).also { preferences = it }
        }
    }

    fun getCloudflareRepository(): CloudflareRepository {
        return repository ?: synchronized(this) {
            repository ?: CloudflareRepository().also { repository = it }
        }
    }
}
