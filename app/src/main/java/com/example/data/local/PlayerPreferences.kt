package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AudioTrack
import com.example.data.model.SubtitleLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.meloPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "meloreels_prefs")

data class PlayerPreferences(
    val subtitleLanguage: SubtitleLanguage = SubtitleLanguage.ENGLISH,
    val audioTrack: AudioTrack = AudioTrack.ORIGINAL,
    val autoPlayNext: Boolean = true,
    val showCaptions: Boolean = true,
    val playbackSpeed: Float = 1.0f,
)

class PlayerPreferencesRepository(private val context: Context) {
    private object Keys {
        val SUBTITLE_LANG = stringPreferencesKey("subtitle_lang")
        val AUDIO_TRACK = stringPreferencesKey("audio_track")
        val AUTO_PLAY = booleanPreferencesKey("auto_play_next")
        val SHOW_CAPTIONS = booleanPreferencesKey("show_captions")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
    }

    val preferences: Flow<PlayerPreferences> = context.meloPrefsDataStore.data.map { prefs ->
        val subtitle = prefs[Keys.SUBTITLE_LANG]?.let {
            runCatching { SubtitleLanguage.valueOf(it) }.getOrNull()
        } ?: SubtitleLanguage.ENGLISH

        val audio = prefs[Keys.AUDIO_TRACK]?.let {
            runCatching { AudioTrack.valueOf(it) }.getOrNull()
        } ?: AudioTrack.ORIGINAL

        PlayerPreferences(
            subtitleLanguage = subtitle,
            audioTrack = audio,
            autoPlayNext = prefs[Keys.AUTO_PLAY] ?: true,
            showCaptions = prefs[Keys.SHOW_CAPTIONS] ?: true,
            playbackSpeed = prefs[Keys.PLAYBACK_SPEED] ?: 1.0f,
        )
    }

    suspend fun setSubtitleLanguage(lang: SubtitleLanguage) {
        context.meloPrefsDataStore.edit { it[Keys.SUBTITLE_LANG] = lang.name }
    }

    suspend fun setAudioTrack(track: AudioTrack) {
        context.meloPrefsDataStore.edit { it[Keys.AUDIO_TRACK] = track.name }
    }

    suspend fun setAutoPlayNext(enabled: Boolean) {
        context.meloPrefsDataStore.edit { it[Keys.AUTO_PLAY] = enabled }
    }

    suspend fun setShowCaptions(enabled: Boolean) {
        context.meloPrefsDataStore.edit { it[Keys.SHOW_CAPTIONS] = enabled }
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        context.meloPrefsDataStore.edit { it[Keys.PLAYBACK_SPEED] = speed }
    }

    suspend fun resetAll() {
        context.meloPrefsDataStore.edit { it.clear() }
    }
}
