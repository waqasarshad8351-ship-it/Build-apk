package com.example.ui.viewmodel

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.util.Log
import androidx.activity.result.IntentSenderRequest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.ai.NexaAiRepository
import com.example.data.firebase.CreatorRepository
import com.example.data.model.CalendarEntry
import com.example.data.model.CalendarSuggestionItem
import com.example.data.model.ContentCategory
import com.example.data.model.ContentFormat
import com.example.data.model.ContentLanguage
import com.example.data.model.CreatorProject
import com.example.data.model.GeneratedScriptResult
import com.example.data.model.ProjectStatus
import com.example.data.model.ProjectType
import com.example.data.model.RepurposeResult
import com.example.data.model.SeoOptimizationResult
import com.example.data.model.ThumbnailStyle
import com.example.data.model.VideoStoryboardResult
import com.example.data.model.VisualStyle
import com.example.data.model.WatchTimeAuditResult
import com.example.data.model.YouTubeAnalyticsReport
import com.example.data.preferences.StudioPreferences
import com.example.data.preferences.StudioPreferencesRepository
import com.example.data.voice.VoiceStudioManager
import com.example.data.voice.VoiceStudioUiState
import com.example.data.youtube.YouTubeApiService
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private const val TAG = "NexaStudioVM"

sealed interface DataState<out T> {
    data object Loading : DataState<Nothing>
    data class Success<T>(val data: T) : DataState<T>
    data class Error(val message: String) : DataState<Nothing>
}

sealed interface AiTaskState<out T> {
    data object Idle : AiTaskState<Nothing>
    data object Loading : AiTaskState<Nothing>
    data class Success<T>(val data: T) : AiTaskState<T>
    data class Error(val message: String) : AiTaskState<Nothing>
}

class NexaStudioViewModel(
    private val repository: CreatorRepository,
    private val aiRepository: NexaAiRepository,
    private val prefsRepository: StudioPreferencesRepository,
    private val voiceManager: VoiceStudioManager,
    private val youTubeService: YouTubeApiService,
    val currentUserId: String
) : ViewModel() {

    val projectsState: StateFlow<DataState<List<CreatorProject>>> =
        repository.observeProjects(currentUserId)
            .map<List<CreatorProject>, DataState<List<CreatorProject>>> { DataState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing projects", root)
                emit(DataState.Error(root.message ?: "Failed to load saved projects."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = DataState.Loading
            )

    val calendarState: StateFlow<DataState<List<CalendarEntry>>> =
        repository.observeCalendar(currentUserId)
            .map<List<CalendarEntry>, DataState<List<CalendarEntry>>> { DataState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing calendar", root)
                emit(DataState.Error(root.message ?: "Failed to load content calendar."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = DataState.Loading
            )

    val preferences: StateFlow<StudioPreferences> = prefsRepository.preferences
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = StudioPreferences()
        )

    val voiceState: StateFlow<VoiceStudioUiState> = voiceManager.state

    // Script Generator
    private val _scriptState = MutableStateFlow<AiTaskState<GeneratedScriptResult>>(AiTaskState.Idle)
    val scriptState: StateFlow<AiTaskState<GeneratedScriptResult>> = _scriptState.asStateFlow()

    // Shared active script text for cross-module handoff
    private val _sharedScriptDraft = MutableStateFlow("")
    val sharedScriptDraft: StateFlow<String> = _sharedScriptDraft.asStateFlow()

    // Video Studio
    private val _storyboardState = MutableStateFlow<AiTaskState<VideoStoryboardResult>>(AiTaskState.Idle)
    val storyboardState: StateFlow<AiTaskState<VideoStoryboardResult>> = _storyboardState.asStateFlow()

    private val _sceneImages = MutableStateFlow<Map<Int, AiTaskState<Bitmap>>>(emptyMap())
    val sceneImages: StateFlow<Map<Int, AiTaskState<Bitmap>>> = _sceneImages.asStateFlow()

    // Watch Time Booster
    private val _watchTimeState = MutableStateFlow<AiTaskState<WatchTimeAuditResult>>(AiTaskState.Idle)
    val watchTimeState: StateFlow<AiTaskState<WatchTimeAuditResult>> = _watchTimeState.asStateFlow()

    // SEO Expert
    private val _seoState = MutableStateFlow<AiTaskState<SeoOptimizationResult>>(AiTaskState.Idle)
    val seoState: StateFlow<AiTaskState<SeoOptimizationResult>> = _seoState.asStateFlow()

    // Thumbnail Studio
    private val _thumbnailConceptsState = MutableStateFlow<AiTaskState<List<String>>>(AiTaskState.Idle)
    val thumbnailConceptsState: StateFlow<AiTaskState<List<String>>> = _thumbnailConceptsState.asStateFlow()

    private val _thumbnailImageState = MutableStateFlow<AiTaskState<Bitmap>>(AiTaskState.Idle)
    val thumbnailImageState: StateFlow<AiTaskState<Bitmap>> = _thumbnailImageState.asStateFlow()

    // Repurpose & Utilities
    private val _repurposeState = MutableStateFlow<AiTaskState<RepurposeResult>>(AiTaskState.Idle)
    val repurposeState: StateFlow<AiTaskState<RepurposeResult>> = _repurposeState.asStateFlow()

    private val _utilityState = MutableStateFlow<AiTaskState<String>>(AiTaskState.Idle)
    val utilityState: StateFlow<AiTaskState<String>> = _utilityState.asStateFlow()

    // Calendar Suggestions
    private val _calendarSuggestionsState = MutableStateFlow<AiTaskState<List<CalendarSuggestionItem>>>(AiTaskState.Idle)
    val calendarSuggestionsState: StateFlow<AiTaskState<List<CalendarSuggestionItem>>> = _calendarSuggestionsState.asStateFlow()

    // YouTube Analytics
    private val _youTubeState = MutableStateFlow<AiTaskState<YouTubeAnalyticsReport>>(
        AiTaskState.Success(YouTubeAnalyticsReport())
    )
    val youTubeState: StateFlow<AiTaskState<YouTubeAnalyticsReport>> = _youTubeState.asStateFlow()

    private val _pendingOAuthIntent = MutableStateFlow<IntentSenderRequest?>(null)
    val pendingOAuthIntent: StateFlow<IntentSenderRequest?> = _pendingOAuthIntent.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun setSharedScriptDraft(text: String) {
        _sharedScriptDraft.value = text
    }

    fun generateScript(
        topic: String,
        language: ContentLanguage,
        category: ContentCategory,
        format: ContentFormat,
        durationMinutes: Int,
        existingScriptToImprove: String = ""
    ) {
        if (topic.isBlank() && existingScriptToImprove.isBlank()) {
            _scriptState.value = AiTaskState.Error("Enter a video topic or paste an existing script to improve.")
            return
        }
        viewModelScope.launch {
            _scriptState.value = AiTaskState.Loading
            try {
                val result = aiRepository.generateScript(
                    topic = topic.ifBlank { "Script Improvement" },
                    language = language,
                    category = category,
                    format = format,
                    durationMinutes = durationMinutes,
                    existingScriptToImprove = existingScriptToImprove
                )
                _sharedScriptDraft.value = result.toFormattedText()
                _scriptState.value = AiTaskState.Success(result)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Script generation timed out", e)
                _scriptState.value = AiTaskState.Error("Script generation timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Script generation failed", e)
                _scriptState.value = AiTaskState.Error(e.localizedMessage ?: "Script generation failed.")
            }
        }
    }

    fun generateVideoStoryboard(
        scriptText: String,
        style: VisualStyle,
        format: ContentFormat,
        language: ContentLanguage
    ) {
        if (scriptText.isBlank()) {
            _storyboardState.value = AiTaskState.Error("Provide or paste a script to convert into scenes.")
            return
        }
        viewModelScope.launch {
            _storyboardState.value = AiTaskState.Loading
            _sceneImages.value = emptyMap()
            try {
                val result = aiRepository.generateVideoStoryboard(scriptText, style, format, language)
                _storyboardState.value = AiTaskState.Success(result)
            } catch (e: TimeoutCancellationException) {
                _storyboardState.value = AiTaskState.Error("Storyboard generation timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Storyboard generation failed", e)
                _storyboardState.value = AiTaskState.Error(e.localizedMessage ?: "Storyboard generation failed.")
            }
        }
    }

    fun generateSceneImage(sceneIndex: Int, prompt: String, isPortrait9x16: Boolean) {
        viewModelScope.launch {
            _sceneImages.value = _sceneImages.value + (sceneIndex to AiTaskState.Loading)
            try {
                val bitmap = aiRepository.generateAiImage(prompt, isPortrait9x16)
                _sceneImages.value = _sceneImages.value + (sceneIndex to AiTaskState.Success(bitmap))
            } catch (e: TimeoutCancellationException) {
                _sceneImages.value = _sceneImages.value + (
                    sceneIndex to AiTaskState.Error("Scene image generation timed out (60s).")
                    )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Scene image generation failed", e)
                _sceneImages.value = _sceneImages.value + (
                    sceneIndex to AiTaskState.Error(e.localizedMessage ?: "Scene image generation failed.")
                    )
            }
        }
    }

    fun analyzeWatchTime(scriptOrIdea: String, format: ContentFormat) {
        if (scriptOrIdea.isBlank()) {
            _watchTimeState.value = AiTaskState.Error("Paste a script or opening lines to analyze watch time.")
            return
        }
        val ytNote = (_youTubeState.value as? AiTaskState.Success)?.data?.let { report ->
            if (report.isConnected) {
                "Connected channel '${report.channelTitle}' has avg view duration ${report.averageViewDurationSeconds ?: 0}s and avg view percentage ${report.averageViewPercentage ?: 0.0}%."
            } else ""
        }.orEmpty()
        viewModelScope.launch {
            _watchTimeState.value = AiTaskState.Loading
            try {
                val result = aiRepository.analyzeWatchTime(scriptOrIdea, format, ytNote)
                _watchTimeState.value = AiTaskState.Success(result)
            } catch (e: TimeoutCancellationException) {
                _watchTimeState.value = AiTaskState.Error("Watch-time analysis timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Watch-time analysis failed", e)
                _watchTimeState.value = AiTaskState.Error(e.localizedMessage ?: "Watch-time analysis failed.")
            }
        }
    }

    fun generateSeoPackage(topicOrScript: String, language: ContentLanguage, category: ContentCategory) {
        if (topicOrScript.isBlank()) {
            _seoState.value = AiTaskState.Error("Enter a video topic or script summary for SEO optimization.")
            return
        }
        viewModelScope.launch {
            _seoState.value = AiTaskState.Loading
            try {
                val result = aiRepository.generateSeoPackage(topicOrScript, language, category)
                _seoState.value = AiTaskState.Success(result)
            } catch (e: TimeoutCancellationException) {
                _seoState.value = AiTaskState.Error("SEO generation timed out.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "SEO generation failed", e)
                _seoState.value = AiTaskState.Error(e.localizedMessage ?: "SEO generation failed.")
            }
        }
    }

    fun generateThumbnailConcepts(videoTitle: String, style: ThumbnailStyle, category: ContentCategory) {
        if (videoTitle.isBlank()) {
            _thumbnailConceptsState.value = AiTaskState.Error("Enter a video title or topic first.")
            return
        }
        viewModelScope.launch {
            _thumbnailConceptsState.value = AiTaskState.Loading
            try {
                val concepts = aiRepository.generateThumbnailConcepts(videoTitle, style, category)
                _thumbnailConceptsState.value = AiTaskState.Success(concepts)
            } catch (e: TimeoutCancellationException) {
                _thumbnailConceptsState.value = AiTaskState.Error("Thumbnail concept generation timed out.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Thumbnail concept failed", e)
                _thumbnailConceptsState.value = AiTaskState.Error(e.localizedMessage ?: "Thumbnail concept failed.")
            }
        }
    }

    fun generateThumbnailImage(prompt: String, style: ThumbnailStyle) {
        if (prompt.isBlank()) {
            _thumbnailImageState.value = AiTaskState.Error("Enter a thumbnail visual prompt first.")
            return
        }
        viewModelScope.launch {
            _thumbnailImageState.value = AiTaskState.Loading
            try {
                val enriched = "YouTube 16:9 thumbnail background, ${style.label} aesthetic, bold focal subject, clean negative space for text, no text baked in: $prompt"
                val bitmap = aiRepository.generateAiImage(enriched, isPortrait9x16 = false)
                _thumbnailImageState.value = AiTaskState.Success(bitmap)
            } catch (e: TimeoutCancellationException) {
                _thumbnailImageState.value = AiTaskState.Error("Thumbnail image generation timed out (60s).")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Thumbnail image generation failed", e)
                _thumbnailImageState.value = AiTaskState.Error(e.localizedMessage ?: "Thumbnail image generation failed.")
            }
        }
    }

    fun repurposeScript(longScript: String, language: ContentLanguage) {
        if (longScript.isBlank()) {
            _repurposeState.value = AiTaskState.Error("Paste a long video script to repurpose.")
            return
        }
        viewModelScope.launch {
            _repurposeState.value = AiTaskState.Loading
            try {
                val result = aiRepository.repurposeScript(longScript, language)
                _repurposeState.value = AiTaskState.Success(result)
            } catch (e: TimeoutCancellationException) {
                _repurposeState.value = AiTaskState.Error("Repurposing timed out.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Repurposing failed", e)
                _repurposeState.value = AiTaskState.Error(e.localizedMessage ?: "Repurposing failed.")
            }
        }
    }

    fun runCreatorUtility(toolTitle: String, input: String, language: ContentLanguage) {
        if (input.isBlank()) {
            _utilityState.value = AiTaskState.Error("Enter content for $toolTitle.")
            return
        }
        viewModelScope.launch {
            _utilityState.value = AiTaskState.Loading
            try {
                val result = aiRepository.runCreatorUtility(toolTitle, input, language)
                _utilityState.value = AiTaskState.Success(result)
            } catch (e: TimeoutCancellationException) {
                _utilityState.value = AiTaskState.Error("$toolTitle timed out.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "$toolTitle failed", e)
                _utilityState.value = AiTaskState.Error(e.localizedMessage ?: "$toolTitle failed.")
            }
        }
    }

    fun generate30DayCalendar(niche: String, language: ContentLanguage, category: ContentCategory) {
        val ytNote = (_youTubeState.value as? AiTaskState.Success)?.data?.let { report ->
            if (report.isConnected && report.topVideos.isNotEmpty()) {
                "Top recent videos: " + report.topVideos.take(3).joinToString("; ") { "${it.title} (${it.views} views)" }
            } else ""
        }.orEmpty()
        viewModelScope.launch {
            _calendarSuggestionsState.value = AiTaskState.Loading
            try {
                val list = aiRepository.generate30DayCalendar(
                    niche = niche.ifBlank { category.label },
                    language = language,
                    category = category,
                    performanceNote = ytNote
                )
                _calendarSuggestionsState.value = AiTaskState.Success(list)
            } catch (e: TimeoutCancellationException) {
                _calendarSuggestionsState.value = AiTaskState.Error("Calendar generation timed out.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Calendar generation failed", e)
                _calendarSuggestionsState.value = AiTaskState.Error(e.localizedMessage ?: "Calendar generation failed.")
            }
        }
    }

    fun saveProjectToFirestore(
        title: String,
        projectType: ProjectType,
        category: ContentCategory,
        language: ContentLanguage,
        format: ContentFormat,
        durationMinutes: Int,
        scriptContent: String,
        hookText: String? = null,
        visualStyle: String? = null,
        seoSummary: String? = null,
        status: ProjectStatus = ProjectStatus.DRAFT
    ) {
        viewModelScope.launch {
            val result = repository.saveProject(
                CreatorProject(
                    userId = currentUserId,
                    title = title,
                    projectType = projectType.name,
                    category = category.label,
                    language = language.label,
                    format = format.name,
                    durationMinutes = durationMinutes.toLong(),
                    visualStyle = visualStyle,
                    hookText = hookText,
                    scriptContent = scriptContent,
                    seoSummary = seoSummary,
                    status = status.name
                )
            )
            result.onSuccess {
                _bannerMessage.value = "Saved \"$title\" to My Projects."
            }.onFailure { err ->
                _bannerMessage.value = "Could not save project: ${err.localizedMessage ?: "Unknown error"}"
            }
        }
    }

    fun updateProjectStatus(projectId: String, status: ProjectStatus) {
        viewModelScope.launch {
            repository.updateProjectStatus(projectId, status).onFailure { err ->
                _bannerMessage.value = "Failed to update status: ${err.localizedMessage}"
            }
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            repository.deleteProject(projectId).onSuccess {
                _bannerMessage.value = "Project removed."
            }.onFailure { err ->
                _bannerMessage.value = "Failed to delete project: ${err.localizedMessage}"
            }
        }
    }

    fun saveCalendarEntry(
        dayNumber: Int,
        topicTitle: String,
        category: ContentCategory,
        format: ContentFormat,
        language: ContentLanguage,
        notes: String,
        status: ProjectStatus = ProjectStatus.DRAFT
    ) {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, (dayNumber - 1).coerceAtLeast(0))
        val scheduledDate = dateFormat.format(cal.time)

        viewModelScope.launch {
            repository.saveCalendarEntry(
                CalendarEntry(
                    userId = currentUserId,
                    dayNumber = dayNumber.toLong(),
                    scheduledDate = scheduledDate,
                    topicTitle = topicTitle,
                    category = category.label,
                    format = format.name,
                    language = language.label,
                    notes = notes,
                    status = status.name
                )
            ).onSuccess {
                _bannerMessage.value = "Scheduled Day $dayNumber: $topicTitle"
            }.onFailure { err ->
                _bannerMessage.value = "Could not save calendar item: ${err.localizedMessage}"
            }
        }
    }

    fun saveAllCalendarSuggestions(
        items: List<CalendarSuggestionItem>,
        language: ContentLanguage
    ) {
        viewModelScope.launch {
            val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            var savedCount = 0
            items.forEach { item ->
                val cal = Calendar.getInstance()
                cal.add(Calendar.DAY_OF_YEAR, (item.dayNumber - 1).coerceAtLeast(0))
                val res = repository.saveCalendarEntry(
                    CalendarEntry(
                        userId = currentUserId,
                        dayNumber = item.dayNumber.toLong(),
                        scheduledDate = dateFormat.format(cal.time),
                        topicTitle = item.topicTitle,
                        category = item.category,
                        format = item.format.name,
                        language = language.label,
                        notes = item.notes,
                        status = ProjectStatus.DRAFT.name
                    )
                )
                if (res.isSuccess) savedCount++
            }
            _bannerMessage.value = "Saved $savedCount planned topics to your Content Calendar."
        }
    }

    fun updateCalendarStatus(entryId: String, status: ProjectStatus) {
        viewModelScope.launch {
            repository.updateCalendarStatus(entryId, status).onFailure { err ->
                _bannerMessage.value = "Failed to update calendar status: ${err.localizedMessage}"
            }
        }
    }

    fun deleteCalendarEntry(entryId: String) {
        viewModelScope.launch {
            repository.deleteCalendarEntry(entryId).onFailure { err ->
                _bannerMessage.value = "Failed to remove calendar item: ${err.localizedMessage}"
            }
        }
    }

    // Voice Studio controls
    fun refreshVoices(language: ContentLanguage) = voiceManager.refreshAvailableVoices(language)
    fun selectVoice(voiceId: String) = voiceManager.selectVoice(voiceId)
    fun previewVoice(text: String, language: ContentLanguage, speed: Float, pitch: Float) =
        voiceManager.speakPreview(text, language, speed, pitch)
    fun synthesizeVoiceWav(text: String, language: ContentLanguage, speed: Float, pitch: Float) =
        voiceManager.synthesizeWavFile(text, language, speed, pitch)
    fun playSavedVoiceWav() = voiceManager.playSynthesizedAudio()
    fun stopVoice() = voiceManager.stopPlayback()

    // Preferences
    fun setDefaultLanguage(language: ContentLanguage) {
        viewModelScope.launch { prefsRepository.updateDefaultLanguage(language) }
    }

    fun setDefaultFormat(format: ContentFormat) {
        viewModelScope.launch { prefsRepository.updateDefaultFormat(format) }
    }

    fun setVoiceSettings(speed: Float, pitch: Float) {
        viewModelScope.launch { prefsRepository.updateVoiceSettings(speed, pitch) }
    }

    fun setChannelNiche(niche: String) {
        viewModelScope.launch { prefsRepository.updateChannelNiche(niche) }
    }

    // Official Google OAuth & YouTube Data / Analytics API
    fun connectYouTubeChannel(activity: Activity) {
        viewModelScope.launch {
            _youTubeState.value = AiTaskState.Loading
            when (val res = youTubeService.requestYouTubeAuthorization(activity)) {
                is YouTubeApiService.AuthStepResult.Authorized -> loadYouTubeReport(res.accessToken)
                is YouTubeApiService.AuthStepResult.NeedsConsent -> {
                    _pendingOAuthIntent.value = res.intentSenderRequest
                }
                is YouTubeApiService.AuthStepResult.Error -> {
                    _youTubeState.value = AiTaskState.Error(res.message)
                }
            }
        }
    }

    fun consumePendingOAuthIntent() {
        _pendingOAuthIntent.value = null
    }

    fun handleYouTubeConsentResult(activity: Activity, resultCode: Int, data: Intent?) {
        if (resultCode != Activity.RESULT_OK) {
            _youTubeState.value = AiTaskState.Error("YouTube OAuth consent was cancelled.")
            return
        }
        val token = youTubeService.extractTokenFromConsentResult(activity, data)
        if (token.isNullOrBlank()) {
            _youTubeState.value = AiTaskState.Error("Unable to extract YouTube OAuth access token.")
            return
        }
        viewModelScope.launch {
            loadYouTubeReport(token)
        }
    }

    private suspend fun loadYouTubeReport(accessToken: String) {
        try {
            val report = youTubeService.fetchChannelReport(accessToken)
            _youTubeState.value = AiTaskState.Success(report)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "YouTube API fetch failed", e)
            _youTubeState.value = AiTaskState.Error(
                "YouTube API call failed: ${e.localizedMessage ?: "Check OAuth scopes and Cloud Console APIs."}"
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceManager.release()
    }

    companion object {
        fun provideFactory(appContext: Context, currentUserId: String): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    val databaseId = appContext.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(databaseId)
                    NexaStudioViewModel(
                        repository = CreatorRepository(db),
                        aiRepository = NexaAiRepository(),
                        prefsRepository = StudioPreferencesRepository(appContext),
                        voiceManager = VoiceStudioManager(appContext),
                        youTubeService = YouTubeApiService(),
                        currentUserId = currentUserId
                    )
                }
            }
    }
}
