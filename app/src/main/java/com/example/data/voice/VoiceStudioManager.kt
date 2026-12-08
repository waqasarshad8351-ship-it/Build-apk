package com.example.data.voice

import android.content.Context
import android.media.MediaPlayer
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.example.data.model.ContentLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.Locale
import java.util.UUID

data class VoiceOption(
    val id: String,
    val displayName: String,
    val languageLabel: String,
    val genderHint: String,
    val isDeviceInstalled: Boolean,
    val requiresExternalService: Boolean,
    val note: String
)

data class VoiceStudioUiState(
    val isTtsReady: Boolean = false,
    val isSpeaking: Boolean = false,
    val isSynthesizingFile: Boolean = false,
    val availableOptions: List<VoiceOption> = emptyList(),
    val selectedVoiceId: String = "",
    val lastAudioFile: File? = null,
    val statusMessage: String = "Initializing device voice engine..."
)

class VoiceStudioManager(context: Context) {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var ttsInitializing = false
    private var mediaPlayer: MediaPlayer? = null
    private var voiceMap: Map<String, Voice> = emptyMap()

    private val _state = MutableStateFlow(VoiceStudioUiState())
    val state: StateFlow<VoiceStudioUiState> = _state.asStateFlow()

    private fun ensureTtsInitialized(onReadyLanguage: ContentLanguage = ContentLanguage.ENGLISH) {
        if (tts != null || ttsInitializing) return
        ttsInitializing = true
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            tts = TextToSpeech(appContext) { status ->
                ttsInitializing = false
                if (status == TextToSpeech.SUCCESS) {
                    refreshAvailableVoices(onReadyLanguage)
                } else {
                    _state.value = _state.value.copy(
                        isTtsReady = false,
                        statusMessage = "On-device TTS engine unavailable. Configure a device TTS voice pack or external Cloud TTS service."
                    )
                }
            }
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _state.value = _state.value.copy(isSpeaking = true)
                }

                override fun onDone(utteranceId: String?) {
                    _state.value = _state.value.copy(
                        isSpeaking = false,
                        isSynthesizingFile = false,
                        statusMessage = if (utteranceId?.startsWith("file_") == true) {
                            "Voiceover WAV rendered and ready for preview or export."
                        } else {
                            "Voice preview finished."
                        }
                    )
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    _state.value = _state.value.copy(
                        isSpeaking = false,
                        isSynthesizingFile = false,
                        statusMessage = "Speech synthesis encountered an error."
                    )
                }
            })
        }
    }

    fun refreshAvailableVoices(language: ContentLanguage) {
        val engine = tts
        if (engine == null) {
            ensureTtsInitialized(language)
            return
        }
        val locale = Locale.forLanguageTag(language.bcp47)
        val availability = engine.isLanguageAvailable(locale)
        val isLangSupported = availability >= TextToSpeech.LANG_AVAILABLE

        val installedVoices = engine.voices.orEmpty()
            .filter { voice ->
                voice.locale.language.equals(locale.language, ignoreCase = true)
            }
            .sortedBy { it.name }

        voiceMap = installedVoices.associateBy { it.name }

        val deviceOptions = installedVoices.take(4).mapIndexed { idx, voice ->
            val gender = when {
                voice.name.contains("female", ignoreCase = true) || idx % 2 == 0 -> "Female / Neutral"
                else -> "Male / Neutral"
            }
            VoiceOption(
                id = voice.name,
                displayName = "Device Voice ${idx + 1} (${voice.locale.displayLanguage})",
                languageLabel = language.label,
                genderHint = gender,
                isDeviceInstalled = true,
                requiresExternalService = false,
                note = "On-device Android TTS (Free, offline-capable)"
            )
        }

        val fallbackDeviceOption = if (deviceOptions.isEmpty() && isLangSupported) {
            listOf(
                VoiceOption(
                    id = "default_${language.name}",
                    displayName = "System Default (${language.label})",
                    languageLabel = language.label,
                    genderHint = "System Default",
                    isDeviceInstalled = true,
                    requiresExternalService = false,
                    note = "Uses Android default system voice for ${language.label}"
                )
            )
        } else {
            emptyList()
        }

        val externalOptions = listOf(
            VoiceOption(
                id = "ext_neural_male_${language.name}",
                displayName = "Neural Studio Male (${language.label})",
                languageLabel = language.label,
                genderHint = "Male",
                isDeviceInstalled = false,
                requiresExternalService = true,
                note = "Requires external Neural TTS / ElevenLabs / Cloud TTS API key"
            ),
            VoiceOption(
                id = "ext_neural_female_${language.name}",
                displayName = "Neural Studio Female (${language.label})",
                languageLabel = language.label,
                genderHint = "Female",
                isDeviceInstalled = false,
                requiresExternalService = true,
                note = "Requires external Neural TTS / ElevenLabs / Cloud TTS API key"
            )
        )

        val all = deviceOptions + fallbackDeviceOption + externalOptions
        val selected = all.firstOrNull { it.isDeviceInstalled }?.id ?: all.first().id

        val msg = if (isLangSupported || deviceOptions.isNotEmpty()) {
            "On-device TTS ready for ${language.label}. Neural studio voices require external API configuration."
        } else {
            "${language.label} voice pack is not installed on this device. Install it in Android TTS settings or connect an external TTS service."
        }

        _state.value = _state.value.copy(
            isTtsReady = true,
            availableOptions = all,
            selectedVoiceId = selected,
            statusMessage = msg
        )
    }

    fun selectVoice(voiceId: String) {
        _state.value = _state.value.copy(selectedVoiceId = voiceId)
    }

    fun speakPreview(text: String, language: ContentLanguage, speed: Float, pitch: Float) {
        val engine = tts
        if (engine == null) {
            ensureTtsInitialized(language)
            _state.value = _state.value.copy(
                statusMessage = "Starting voice engine for ${language.label}; tap preview again in a moment."
            )
            return
        }
        val selected = _state.value.availableOptions.firstOrNull { it.id == _state.value.selectedVoiceId }
        if (selected?.requiresExternalService == true) {
            _state.value = _state.value.copy(
                statusMessage = "Selected voice requires an external paid TTS API key. Switch to an on-device voice for instant free preview."
            )
            return
        }
        val locale = Locale.forLanguageTag(language.bcp47)
        engine.language = locale
        voiceMap[_state.value.selectedVoiceId]?.let { engine.voice = it }
        engine.setSpeechRate(speed.coerceIn(0.6f, 1.6f))
        engine.setPitch(pitch.coerceIn(0.7f, 1.3f))
        val cleanText = text.trim().take(3900)
        if (cleanText.isBlank()) return
        val params = Bundle()
        engine.speak(cleanText, TextToSpeech.QUEUE_FLUSH, params, "preview_${UUID.randomUUID()}")
    }

    fun synthesizeWavFile(text: String, language: ContentLanguage, speed: Float, pitch: Float) {
        val engine = tts
        if (engine == null) {
            ensureTtsInitialized(language)
            _state.value = _state.value.copy(
                statusMessage = "Starting voice engine for ${language.label}; tap render again in a moment."
            )
            return
        }
        val selected = _state.value.availableOptions.firstOrNull { it.id == _state.value.selectedVoiceId }
        if (selected?.requiresExternalService == true) {
            _state.value = _state.value.copy(
                statusMessage = "External studio voices require an external TTS service. Select an on-device voice to export a WAV file."
            )
            return
        }
        val cleanText = text.trim().take(3900)
        if (cleanText.isBlank()) return

        val dir = File(appContext.filesDir, "exports").apply { mkdirs() }
        val outFile = File(dir, "nexa_voice_${language.name.lowercase()}_${System.currentTimeMillis()}.wav")

        val locale = Locale.forLanguageTag(language.bcp47)
        engine.language = locale
        voiceMap[_state.value.selectedVoiceId]?.let { engine.voice = it }
        engine.setSpeechRate(speed.coerceIn(0.6f, 1.6f))
        engine.setPitch(pitch.coerceIn(0.7f, 1.3f))

        _state.value = _state.value.copy(
            isSynthesizingFile = true,
            lastAudioFile = outFile,
            statusMessage = "Rendering voiceover WAV..."
        )
        engine.synthesizeToFile(cleanText, Bundle(), outFile, "file_${UUID.randomUUID()}")
    }

    fun playSynthesizedAudio() {
        val file = _state.value.lastAudioFile ?: return
        if (!file.exists()) return
        stopPlayback()
        mediaPlayer = MediaPlayer().apply {
            setDataSource(file.absolutePath)
            prepare()
            start()
            setOnCompletionListener {
                _state.value = _state.value.copy(isSpeaking = false, statusMessage = "Audio playback finished.")
            }
        }
        _state.value = _state.value.copy(isSpeaking = true, statusMessage = "Playing exported WAV voiceover...")
    }

    fun stopPlayback() {
        tts?.stop()
        mediaPlayer?.runCatching {
            if (isPlaying) stop()
            release()
        }
        mediaPlayer = null
        _state.value = _state.value.copy(isSpeaking = false, isSynthesizingFile = false)
    }

    fun release() {
        stopPlayback()
        tts?.shutdown()
        tts = null
    }
}
