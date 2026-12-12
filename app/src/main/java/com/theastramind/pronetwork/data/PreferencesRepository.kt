package com.theastramind.pronetwork.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.theastramind.pronetwork.domain.model.DnsSelection
import com.theastramind.pronetwork.domain.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "pro_network_prefs")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val PRIORITY_PACKAGES = stringSetPreferencesKey("priority_packages")
        val ENABLED_PRIORITY_PACKAGES = stringSetPreferencesKey("enabled_priority_packages")
        val AUTO_START_ENABLED = booleanPreferencesKey("auto_start_enabled")
        val TRAFFIC_MONITORING_ENABLED = booleanPreferencesKey("traffic_monitoring_enabled")
        val DISCLOSURE_ACCEPTED = booleanPreferencesKey("vpn_disclosure_accepted")
        val DNS_PRESET_ID = stringPreferencesKey("dns_preset_id")
        val DNS_CUSTOM_PRIMARY = stringPreferencesKey("dns_custom_primary")
        val DNS_CUSTOM_SECONDARY = stringPreferencesKey("dns_custom_secondary")
        val FLOATING_ALERTS_ENABLED = booleanPreferencesKey("floating_alerts_enabled")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val priority = prefs[Keys.PRIORITY_PACKAGES] ?: emptySet()
            val enabled = prefs[Keys.ENABLED_PRIORITY_PACKAGES] ?: priority
            UserPreferences(
                priorityPackages = priority,
                enabledPriorityPackages = enabled.intersect(priority),
                autoStartEnabled = prefs[Keys.AUTO_START_ENABLED] ?: false,
                trafficMonitoringEnabled = prefs[Keys.TRAFFIC_MONITORING_ENABLED] ?: true,
                disclosureAccepted = prefs[Keys.DISCLOSURE_ACCEPTED] ?: false,
                dnsSelection = DnsSelection(
                    presetId = prefs[Keys.DNS_PRESET_ID] ?: DnsSelection.DEFAULT_DNS_ID,
                    customPrimary = prefs[Keys.DNS_CUSTOM_PRIMARY] ?: "",
                    customSecondary = prefs[Keys.DNS_CUSTOM_SECONDARY] ?: ""
                ),
                floatingAlertsEnabled = prefs[Keys.FLOATING_ALERTS_ENABLED] ?: false
            )
        }

    suspend fun getSnapshot(): UserPreferences = preferencesFlow.first()

    suspend fun savePrioritySelection(selectedPackages: Set<String>) {
        context.dataStore.edit { prefs ->
            val oldPriority = prefs[Keys.PRIORITY_PACKAGES] ?: emptySet()
            val oldEnabled = prefs[Keys.ENABLED_PRIORITY_PACKAGES] ?: oldPriority
            val newlyAdded = selectedPackages - oldPriority
            val updatedEnabled = (oldEnabled.intersect(selectedPackages)) + newlyAdded
            prefs[Keys.PRIORITY_PACKAGES] = selectedPackages
            prefs[Keys.ENABLED_PRIORITY_PACKAGES] = updatedEnabled
        }
    }

    suspend fun setPriorityAppEnabled(packageName: String, enabled: Boolean) {
        context.dataStore.edit { prefs ->
            val priority = prefs[Keys.PRIORITY_PACKAGES] ?: emptySet()
            if (packageName !in priority) return@edit
            val currentEnabled = (prefs[Keys.ENABLED_PRIORITY_PACKAGES] ?: priority).toMutableSet()
            if (enabled) currentEnabled.add(packageName) else currentEnabled.remove(packageName)
            prefs[Keys.ENABLED_PRIORITY_PACKAGES] = currentEnabled
        }
    }

    suspend fun removePriorityApp(packageName: String) {
        context.dataStore.edit { prefs ->
            val priority = (prefs[Keys.PRIORITY_PACKAGES] ?: emptySet()).toMutableSet()
            val enabled = (prefs[Keys.ENABLED_PRIORITY_PACKAGES] ?: priority).toMutableSet()
            priority.remove(packageName)
            enabled.remove(packageName)
            prefs[Keys.PRIORITY_PACKAGES] = priority
            prefs[Keys.ENABLED_PRIORITY_PACKAGES] = enabled
        }
    }

    suspend fun clearPriorityApps() {
        context.dataStore.edit { prefs ->
            prefs[Keys.PRIORITY_PACKAGES] = emptySet()
            prefs[Keys.ENABLED_PRIORITY_PACKAGES] = emptySet()
        }
    }

    suspend fun setAutoStartEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AUTO_START_ENABLED] = enabled
        }
    }

    suspend fun setTrafficMonitoringEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.TRAFFIC_MONITORING_ENABLED] = enabled
        }
    }

    suspend fun setDisclosureAccepted(accepted: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DISCLOSURE_ACCEPTED] = accepted
        }
    }

    suspend fun setDnsSelection(selection: DnsSelection) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DNS_PRESET_ID] = selection.presetId
            prefs[Keys.DNS_CUSTOM_PRIMARY] = selection.customPrimary
            prefs[Keys.DNS_CUSTOM_SECONDARY] = selection.customSecondary
        }
    }

    suspend fun setFloatingAlertsEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.FLOATING_ALERTS_ENABLED] = enabled
        }
    }
}
