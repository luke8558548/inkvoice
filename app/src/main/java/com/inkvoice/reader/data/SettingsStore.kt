package com.inkvoice.reader.data

import android.content.Context
import com.inkvoice.reader.model.ReaderSettings
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("inkvoice_settings", Context.MODE_PRIVATE)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun load(): ReaderSettings {
        val raw = prefs.getString(KEY_SETTINGS, null) ?: return ReaderSettings()
        return runCatching { json.decodeFromString<ReaderSettings>(raw) }
            .getOrElse { ReaderSettings() }
    }

    fun save(settings: ReaderSettings) {
        prefs.edit().putString(KEY_SETTINGS, json.encodeToString(settings)).apply()
    }

    companion object {
        private const val KEY_SETTINGS = "reader_settings_json"
    }
}
