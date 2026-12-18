package com.motorrental.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.motorrental.domain.model.AppSettings
import com.motorrental.domain.model.RoundingPolicy
import com.motorrental.domain.model.ThemeMode
import com.motorrental.domain.repository.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "app_settings")

@Singleton
class DataStoreSettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) : SettingsRepository {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ROUNDING_POLICY = stringPreferencesKey("rounding_policy")
        val GRACE_PERIOD_MINUTES = intPreferencesKey("grace_period_minutes")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val BUSINESS_NAME = stringPreferencesKey("business_name")
    }

    override fun observeSettings(): Flow<AppSettings> =
        context.settingsDataStore.data.map(::mapPreferences)

    override suspend fun getSettings(): AppSettings =
        mapPreferences(context.settingsDataStore.data.first())

    override suspend fun updateThemeMode(themeMode: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = themeMode.name }
    }

    override suspend fun updateRoundingPolicy(policy: RoundingPolicy) {
        context.settingsDataStore.edit { it[Keys.ROUNDING_POLICY] = policy.name }
    }

    override suspend fun updateGracePeriodMinutes(minutes: Int) {
        context.settingsDataStore.edit { it[Keys.GRACE_PERIOD_MINUTES] = minutes.coerceIn(0, 5) }
    }

    override suspend fun updateNotificationsEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    override suspend fun updateBusinessName(name: String) {
        context.settingsDataStore.edit { it[Keys.BUSINESS_NAME] = name }
    }

    private fun mapPreferences(prefs: Preferences): AppSettings {
        val theme = prefs[Keys.THEME_MODE]?.let {
            runCatching { ThemeMode.valueOf(it) }.getOrNull()
        } ?: ThemeMode.SYSTEM
        val policy = prefs[Keys.ROUNDING_POLICY]?.let {
            runCatching { RoundingPolicy.valueOf(it) }.getOrNull()
        } ?: RoundingPolicy.CEIL_MINUTE
        val grace = (prefs[Keys.GRACE_PERIOD_MINUTES] ?: 0).coerceIn(0, 5)
        val notifications = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true
        val businessName = prefs[Keys.BUSINESS_NAME]?.takeIf { it.isNotBlank() } ?: "Motor Rental Manager"
        return AppSettings(
            themeMode = theme,
            roundingPolicy = policy,
            gracePeriodMinutes = grace,
            notificationsEnabled = notifications,
            businessName = businessName,
        )
    }
}
