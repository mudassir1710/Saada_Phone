package com.saadaphone.app.data.storage

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.saadaphone.app.data.model.AppConfig
import com.saadaphone.app.data.model.AppFontSize
import com.saadaphone.app.data.model.CallMeConfig
import com.saadaphone.app.data.model.FamilyContact
import com.saadaphone.app.data.model.VoiceSettings
import com.saadaphone.app.data.model.defaultFamilyContacts
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

private val Context.saadaDataStore: DataStore<Preferences> by preferencesDataStore(name = "saada_phone_settings")

interface SettingsRepository {
    val configFlow: Flow<AppConfig>
    suspend fun getConfig(): AppConfig
    suspend fun saveConfig(config: AppConfig)
    suspend fun updateContact(contact: FamilyContact)
    suspend fun updateContactTextFields(slotIndex: Int, name: String, phone: String, voicePhrase: String)
    suspend fun updateCallMeConfig(callMeConfig: CallMeConfig)
    suspend fun updateVoiceSettings(voiceSettings: VoiceSettings)
    suspend fun updateFontSize(fontSize: AppFontSize)
}

/**
 * Local DataStore Preferences implementation storing family contacts, Call Me settings,
 * font size preference, and offline voice matching configuration on-device atomically.
 */
class DataStoreSettingsRepository(
    private val context: Context
) : SettingsRepository {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val configKey = stringPreferencesKey("app_config_json")

    override val configFlow: Flow<AppConfig> = context.saadaDataStore.data.map { prefs ->
        decodeConfig(prefs[configKey])
    }

    override suspend fun getConfig(): AppConfig = configFlow.first()

    override suspend fun saveConfig(config: AppConfig) {
        val normalized = normalizeContacts(config)
        context.saadaDataStore.edit { prefs ->
            prefs[configKey] = json.encodeToString(normalized)
        }
    }

    override suspend fun updateContact(contact: FamilyContact) {
        editConfigAtomically { current ->
            val updatedContacts = current.contacts.map { existing ->
                if (existing.slotIndex == contact.slotIndex) contact else existing
            }
            current.copy(contacts = updatedContacts)
        }
    }

    override suspend fun updateContactTextFields(
        slotIndex: Int,
        name: String,
        phone: String,
        voicePhrase: String
    ) {
        editConfigAtomically { current ->
            val updatedContacts = current.contacts.map { existing ->
                if (existing.slotIndex == slotIndex) {
                    existing.copy(
                        displayName = name,
                        phoneNumber = phone,
                        voicePhrase = voicePhrase
                    )
                } else {
                    existing
                }
            }
            current.copy(contacts = updatedContacts)
        }
    }

    override suspend fun updateCallMeConfig(callMeConfig: CallMeConfig) {
        editConfigAtomically { current ->
            current.copy(callMeConfig = callMeConfig)
        }
    }

    override suspend fun updateVoiceSettings(voiceSettings: VoiceSettings) {
        editConfigAtomically { current ->
            current.copy(voiceSettings = voiceSettings)
        }
    }

    override suspend fun updateFontSize(fontSize: AppFontSize) {
        editConfigAtomically { current ->
            current.copy(fontSize = fontSize)
        }
    }

    private suspend fun editConfigAtomically(transform: (AppConfig) -> AppConfig) {
        context.saadaDataStore.edit { prefs ->
            val current = decodeConfig(prefs[configKey])
            val next = normalizeContacts(transform(current))
            prefs[configKey] = json.encodeToString(next)
        }
    }

    private fun decodeConfig(raw: String?): AppConfig {
        if (raw.isNullOrBlank()) return AppConfig()
        val decoded = runCatching { json.decodeFromString<AppConfig>(raw) }.getOrNull() ?: AppConfig()
        return normalizeContacts(decoded)
    }

    private fun normalizeContacts(config: AppConfig): AppConfig {
        val defaults = defaultFamilyContacts()
        val bySlot = config.contacts.associateBy { it.slotIndex }
        val fourContacts = (0..3).map { slot ->
            bySlot[slot] ?: defaults[slot]
        }
        return config.copy(contacts = fourContacts)
    }
}

/**
 * Lightweight in-memory repository for JVM unit testing without Android Context.
 */
class InMemorySettingsRepository(
    initialConfig: AppConfig = AppConfig()
) : SettingsRepository {
    private val state = MutableStateFlow(initialConfig)
    override val configFlow: Flow<AppConfig> = state

    override suspend fun getConfig(): AppConfig = state.value

    override suspend fun saveConfig(config: AppConfig) {
        state.value = config
    }

    override suspend fun updateContact(contact: FamilyContact) {
        val updated = state.value.contacts.map {
            if (it.slotIndex == contact.slotIndex) contact else it
        }
        state.value = state.value.copy(contacts = updated)
    }

    override suspend fun updateContactTextFields(
        slotIndex: Int,
        name: String,
        phone: String,
        voicePhrase: String
    ) {
        val updated = state.value.contacts.map {
            if (it.slotIndex == slotIndex) {
                it.copy(displayName = name, phoneNumber = phone, voicePhrase = voicePhrase)
            } else {
                it
            }
        }
        state.value = state.value.copy(contacts = updated)
    }

    override suspend fun updateCallMeConfig(callMeConfig: CallMeConfig) {
        state.value = state.value.copy(callMeConfig = callMeConfig)
    }

    override suspend fun updateVoiceSettings(voiceSettings: VoiceSettings) {
        state.value = state.value.copy(voiceSettings = voiceSettings)
    }

    override suspend fun updateFontSize(fontSize: AppFontSize) {
        state.value = state.value.copy(fontSize = fontSize)
    }
}
