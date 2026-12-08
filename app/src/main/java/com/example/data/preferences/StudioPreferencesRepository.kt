package com.example.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ContentFormat
import com.example.data.model.ContentLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioDataStore by preferencesDataStore(name = "nexa_studio_prefs")

data class StudioPreferences(
    val defaultLanguage: ContentLanguage = ContentLanguage.ENGLISH,
    val defaultFormat: ContentFormat = ContentFormat.LONG_16_9,
    val voiceSpeed: Float = 1.0f,
    val voicePitch: Float = 1.0f,
    val channelNiche: String = "Education & Creator Growth"
)

class StudioPreferencesRepository(private val context: Context) {
    private object Keys {
        val DEFAULT_LANGUAGE = stringPreferencesKey("default_language")
        val DEFAULT_FORMAT = stringPreferencesKey("default_format")
        val VOICE_SPEED = floatPreferencesKey("voice_speed")
        val VOICE_PITCH = floatPreferencesKey("voice_pitch")
        val CHANNEL_NICHE = stringPreferencesKey("channel_niche")
    }

    val preferences: Flow<StudioPreferences> = context.studioDataStore.data.map { prefs ->
        val langName = prefs[Keys.DEFAULT_LANGUAGE] ?: ContentLanguage.ENGLISH.name
        val formatName = prefs[Keys.DEFAULT_FORMAT] ?: ContentFormat.LONG_16_9.name
        StudioPreferences(
            defaultLanguage = ContentLanguage.entries.firstOrNull { it.name == langName }
                ?: ContentLanguage.ENGLISH,
            defaultFormat = ContentFormat.entries.firstOrNull { it.name == formatName }
                ?: ContentFormat.LONG_16_9,
            voiceSpeed = (prefs[Keys.VOICE_SPEED] ?: 1.0f).coerceIn(0.6f, 1.6f),
            voicePitch = (prefs[Keys.VOICE_PITCH] ?: 1.0f).coerceIn(0.7f, 1.3f),
            channelNiche = prefs[Keys.CHANNEL_NICHE] ?: "Education & Creator Growth"
        )
    }

    suspend fun updateDefaultLanguage(language: ContentLanguage) {
        context.studioDataStore.edit { it[Keys.DEFAULT_LANGUAGE] = language.name }
    }

    suspend fun updateDefaultFormat(format: ContentFormat) {
        context.studioDataStore.edit { it[Keys.DEFAULT_FORMAT] = format.name }
    }

    suspend fun updateVoiceSettings(speed: Float, pitch: Float) {
        context.studioDataStore.edit {
            it[Keys.VOICE_SPEED] = speed.coerceIn(0.6f, 1.6f)
            it[Keys.VOICE_PITCH] = pitch.coerceIn(0.7f, 1.3f)
        }
    }

    suspend fun updateChannelNiche(niche: String) {
        context.studioDataStore.edit {
            it[Keys.CHANNEL_NICHE] = niche.trim().take(120)
        }
    }
}
