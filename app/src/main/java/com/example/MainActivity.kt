package com.example

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.attemptAutoSignIn
import com.example.core.configureAppCheck
import com.example.core.signOut
import com.example.data.model.ContentCategory
import com.example.data.model.ContentFormat
import com.example.data.model.ProjectStatus
import com.example.data.model.ProjectType
import com.example.data.model.YouTubeAnalyticsReport
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ContentCalendarScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MyProjectsScreen
import com.example.ui.screens.ScriptGeneratorScreen
import com.example.ui.screens.SeoAndToolsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudioDestination
import com.example.ui.screens.ThumbnailStudioScreen
import com.example.ui.screens.VideoStudioScreen
import com.example.ui.screens.VoiceStudioScreen
import com.example.ui.screens.WatchTimeBoosterScreen
import com.example.ui.screens.YouTubeAnalyticsScreen
import com.example.ui.theme.NexaAiStudioTheme
import com.example.ui.theme.NexaBlue
import com.example.ui.theme.NexaObsidian
import com.example.ui.theme.NexaPurple
import com.example.ui.theme.NexaPurpleContainer
import com.example.ui.theme.NexaSurface
import com.example.ui.theme.NexaTextMuted
import com.example.ui.viewmodel.AiTaskState
import com.example.ui.viewmodel.DataState
import com.example.ui.viewmodel.NexaStudioViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent BEFORE UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            NexaAiStudioTheme {
                NexaAppRoot()
            }
        }
    }
}

@Composable
private fun NexaAppRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    LaunchedEffect(Unit) {
        androidx.compose.runtime.withFrameNanos { }
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
            onUnauthenticated = {},
            scope = scope
        )
    }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            val viewModel: NexaStudioViewModel = viewModel(
                key = user.uid,
                factory = NexaStudioViewModel.provideFactory(context.applicationContext, user.uid)
            )
            NexaDashboardShell(
                viewModel = viewModel,
                userName = user.displayName ?: "Creator",
                userEmail = user.email ?: "",
                onSignOut = {
                    signOut(credentialManager, scope) {
                        currentUser = null
                    }
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NexaDashboardShell(
    viewModel: NexaStudioViewModel,
    userName: String,
    userEmail: String,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val snackbarHostState = remember { SnackbarHostState() }
    var currentDestination by remember { mutableStateOf(StudioDestination.HOME) }
    var showStudioDrawerSheet by remember { mutableStateOf(false) }

    if (currentDestination != StudioDestination.HOME) {
        BackHandler { currentDestination = StudioDestination.HOME }
    }

    val projectsState by viewModel.projectsState.collectAsStateWithLifecycle()
    val calendarState by viewModel.calendarState.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val scriptState by viewModel.scriptState.collectAsStateWithLifecycle()
    val sharedScriptDraft by viewModel.sharedScriptDraft.collectAsStateWithLifecycle()
    val storyboardState by viewModel.storyboardState.collectAsStateWithLifecycle()
    val sceneImages by viewModel.sceneImages.collectAsStateWithLifecycle()
    val watchTimeState by viewModel.watchTimeState.collectAsStateWithLifecycle()
    val seoState by viewModel.seoState.collectAsStateWithLifecycle()
    val thumbnailConceptsState by viewModel.thumbnailConceptsState.collectAsStateWithLifecycle()
    val thumbnailImageState by viewModel.thumbnailImageState.collectAsStateWithLifecycle()
    val repurposeState by viewModel.repurposeState.collectAsStateWithLifecycle()
    val utilityState by viewModel.utilityState.collectAsStateWithLifecycle()
    val calendarSuggestionsState by viewModel.calendarSuggestionsState.collectAsStateWithLifecycle()
    val youTubeState by viewModel.youTubeState.collectAsStateWithLifecycle()
    val pendingOAuthIntent by viewModel.pendingOAuthIntent.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()

    var localToastMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(bannerMessage, localToastMessage) {
        val msg = bannerMessage ?: localToastMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
            localToastMessage = null
        }
    }

    val consentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (activity != null) {
            viewModel.handleYouTubeConsentResult(activity, result.resultCode, result.data)
        }
    }

    LaunchedEffect(pendingOAuthIntent) {
        val req = pendingOAuthIntent
        if (req != null) {
            viewModel.consumePendingOAuthIntent()
            consentLauncher.launch(req)
        }
    }

    val compactNavItems = listOf(
        StudioDestination.HOME,
        StudioDestination.SCRIPT,
        StudioDestination.VIDEO,
        StudioDestination.WATCH_TIME,
        StudioDestination.ANALYTICS
    )

    if (showStudioDrawerSheet) {
        ModalBottomSheet(
            onDismissRequest = { showStudioDrawerSheet = false },
            containerColor = NexaSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "All Nexa AI Studio Modules",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                StudioDestination.entries.forEach { dest ->
                    val selected = dest == currentDestination
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                currentDestination = dest
                                showStudioDrawerSheet = false
                            },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) NexaPurpleContainer else NexaObsidian
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = dest.icon,
                                contentDescription = dest.label,
                                tint = if (selected) NexaPurple else NexaTextMuted
                            )
                            Text(
                                text = dest.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(NexaObsidian)
    ) {
        val isExpandedOrMedium = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = NexaObsidian,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = currentDestination.label,
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = "Nexa AI Studio",
                                style = MaterialTheme.typography.labelSmall,
                                color = NexaPurple
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = { showStudioDrawerSheet = true }) {
                            Icon(Icons.Default.Menu, contentDescription = "Open Studio Modules")
                        }
                    },
                    actions = {
                        Surface(
                            modifier = Modifier
                                .padding(end = 12.dp)
                                .clickable { currentDestination = StudioDestination.PROJECTS },
                            shape = RoundedCornerShape(999.dp),
                            color = NexaPurpleContainer
                        ) {
                            Text(
                                text = "Projects",
                                style = MaterialTheme.typography.labelMedium,
                                color = NexaPurple,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = NexaSurface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    )
                )
            },
            bottomBar = {
                if (!isExpandedOrMedium) {
                    NavigationBar(
                        containerColor = NexaSurface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        compactNavItems.forEach { dest ->
                            NavigationBarItem(
                                selected = currentDestination == dest,
                                onClick = { currentDestination = dest },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.shortLabel, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = NexaPurple,
                                    selectedTextColor = NexaPurple,
                                    indicatorColor = NexaPurpleContainer,
                                    unselectedIconColor = NexaTextMuted,
                                    unselectedTextColor = NexaTextMuted
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isExpandedOrMedium) {
                    NavigationRail(
                        containerColor = NexaSurface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                    ) {
                        StudioDestination.entries.forEach { dest ->
                            NavigationRailItem(
                                selected = currentDestination == dest,
                                onClick = { currentDestination = dest },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.shortLabel, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = NexaPurple,
                                    selectedTextColor = NexaPurple,
                                    indicatorColor = NexaPurpleContainer,
                                    unselectedIconColor = NexaTextMuted,
                                    unselectedTextColor = NexaTextMuted
                                )
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val contentModifier = Modifier
                        .widthIn(max = 920.dp)
                        .fillMaxSize()

                    val projects = (projectsState as? DataState.Success)?.data.orEmpty()
                    val calendarItems = (calendarState as? DataState.Success)?.data.orEmpty()
                    val ytReport = (youTubeState as? AiTaskState.Success)?.data ?: YouTubeAnalyticsReport()

                    when (currentDestination) {
                        StudioDestination.HOME -> HomeScreen(
                            userName = userName,
                            projects = projects,
                            calendarEntries = calendarItems,
                            youTubeReport = ytReport,
                            onNavigate = { currentDestination = it },
                            modifier = contentModifier
                        )
                        StudioDestination.SCRIPT -> ScriptGeneratorScreen(
                            scriptState = scriptState,
                            defaultLanguage = preferences.defaultLanguage,
                            defaultFormat = preferences.defaultFormat,
                            onGenerate = viewModel::generateScript,
                            onSaveProject = { title, cat, lang, fmt, dur, body, hook ->
                                viewModel.saveProjectToFirestore(
                                    title = title,
                                    projectType = ProjectType.SCRIPT,
                                    category = cat,
                                    language = lang,
                                    format = fmt,
                                    durationMinutes = dur,
                                    scriptContent = body,
                                    hookText = hook
                                )
                            },
                            onSendToVideoStudio = { body ->
                                viewModel.setSharedScriptDraft(body)
                                currentDestination = StudioDestination.VIDEO
                            },
                            onSendToWatchTime = { body ->
                                viewModel.setSharedScriptDraft(body)
                                currentDestination = StudioDestination.WATCH_TIME
                            },
                            onShowMessage = { localToastMessage = it },
                            modifier = contentModifier
                        )
                        StudioDestination.VIDEO -> VideoStudioScreen(
                            sharedScriptDraft = sharedScriptDraft,
                            storyboardState = storyboardState,
                            sceneImages = sceneImages,
                            defaultLanguage = preferences.defaultLanguage,
                            defaultFormat = preferences.defaultFormat,
                            onGenerateStoryboard = viewModel::generateVideoStoryboard,
                            onGenerateSceneImage = viewModel::generateSceneImage,
                            onSpeakSceneVoiceover = { vo, lang ->
                                viewModel.setSharedScriptDraft(vo)
                                viewModel.previewVoice(vo, lang, preferences.voiceSpeed, preferences.voicePitch)
                            },
                            onSaveStoryboard = { sb, fmt, lang, styleLabel ->
                                val text = sb.scenes.joinToString("\n\n") {
                                    "Scene ${it.sceneIndex} (${it.durationSeconds}s | ${it.transitionType})\nVO: ${it.voiceoverLine}\nSubtitle: ${it.subtitleText}\nPrompt: ${it.imagePrompt}"
                                }
                                viewModel.saveProjectToFirestore(
                                    title = sb.title,
                                    projectType = ProjectType.VIDEO_STUDIO,
                                    category = ContentCategory.ENTERTAINMENT,
                                    language = lang,
                                    format = fmt,
                                    durationMinutes = 3,
                                    scriptContent = text,
                                    visualStyle = styleLabel
                                )
                            },
                            modifier = contentModifier
                        )
                        StudioDestination.WATCH_TIME -> WatchTimeBoosterScreen(
                            sharedScriptDraft = sharedScriptDraft,
                            watchTimeState = watchTimeState,
                            youTubeReport = ytReport,
                            onAnalyze = viewModel::analyzeWatchTime,
                            onSaveAudit = { audit, fmt ->
                                val content = "Score: ${audit.engagementScore}/100\nHook Rewrite: ${audit.hookRewrite5To10s}\nSummary: ${audit.retentionSummary}"
                                viewModel.saveProjectToFirestore(
                                    title = "Watch Time Audit (${audit.engagementScore}/100)",
                                    projectType = ProjectType.WATCH_TIME,
                                    category = ContentCategory.EDUCATION,
                                    language = preferences.defaultLanguage,
                                    format = fmt,
                                    durationMinutes = 8,
                                    scriptContent = content,
                                    hookText = audit.hookRewrite5To10s
                                )
                            },
                            onShowMessage = { localToastMessage = it },
                            modifier = contentModifier
                        )
                        StudioDestination.ANALYTICS -> YouTubeAnalyticsScreen(
                            youTubeState = youTubeState,
                            onConnectYouTube = viewModel::connectYouTubeChannel,
                            modifier = contentModifier
                        )
                        StudioDestination.THUMBNAIL -> ThumbnailStudioScreen(
                            conceptsState = thumbnailConceptsState,
                            thumbnailImageState = thumbnailImageState,
                            onGenerateConcepts = viewModel::generateThumbnailConcepts,
                            onGenerateImage = viewModel::generateThumbnailImage,
                            onShowMessage = { localToastMessage = it },
                            modifier = contentModifier
                        )
                        StudioDestination.VOICE -> VoiceStudioScreen(
                            sharedScriptDraft = sharedScriptDraft,
                            voiceState = voiceState,
                            defaultLanguage = preferences.defaultLanguage,
                            defaultSpeed = preferences.voiceSpeed,
                            defaultPitch = preferences.voicePitch,
                            onRefreshVoices = viewModel::refreshVoices,
                            onSelectVoice = viewModel::selectVoice,
                            onPreviewVoice = viewModel::previewVoice,
                            onSynthesizeWav = viewModel::synthesizeVoiceWav,
                            onPlaySavedWav = viewModel::playSavedVoiceWav,
                            onStop = viewModel::stopVoice,
                            onShowMessage = { localToastMessage = it },
                            modifier = contentModifier
                        )
                        StudioDestination.SEO_TOOLS -> SeoAndToolsScreen(
                            sharedScriptDraft = sharedScriptDraft,
                            seoState = seoState,
                            repurposeState = repurposeState,
                            utilityState = utilityState,
                            defaultLanguage = preferences.defaultLanguage,
                            onGenerateSeo = viewModel::generateSeoPackage,
                            onSaveSeo = { seo, lang, cat ->
                                val summary = seo.titles.joinToString("\n") { it.title } + "\n\n" + seo.description
                                viewModel.saveProjectToFirestore(
                                    title = seo.titles.firstOrNull()?.title ?: "SEO Package",
                                    projectType = ProjectType.SEO,
                                    category = cat,
                                    language = lang,
                                    format = preferences.defaultFormat,
                                    durationMinutes = 8,
                                    scriptContent = summary,
                                    seoSummary = seo.hashtags.joinToString(" ")
                                )
                            },
                            onRepurpose = viewModel::repurposeScript,
                            onSaveRepurpose = { rep, lang ->
                                val body = (rep.youtubeShorts + rep.instagramReels + rep.tiktokScripts).joinToString("\n\n")
                                viewModel.saveProjectToFirestore(
                                    title = "Repurposed Short Scripts",
                                    projectType = ProjectType.REPURPOSE,
                                    category = ContentCategory.EDUCATION,
                                    language = lang,
                                    format = ContentFormat.SHORTS_9_16,
                                    durationMinutes = 1,
                                    scriptContent = body
                                )
                            },
                            onRunUtility = viewModel::runCreatorUtility,
                            onShowMessage = { localToastMessage = it },
                            modifier = contentModifier
                        )
                        StudioDestination.CALENDAR -> ContentCalendarScreen(
                            calendarState = calendarState,
                            suggestionsState = calendarSuggestionsState,
                            defaultLanguage = preferences.defaultLanguage,
                            defaultNiche = preferences.channelNiche,
                            onGenerate30DayPlan = viewModel::generate30DayCalendar,
                            onSaveEntry = viewModel::saveCalendarEntry,
                            onSaveAllSuggestions = viewModel::saveAllCalendarSuggestions,
                            onUpdateStatus = viewModel::updateCalendarStatus,
                            onDeleteEntry = viewModel::deleteCalendarEntry,
                            modifier = contentModifier
                        )
                        StudioDestination.PROJECTS -> MyProjectsScreen(
                            projectsState = projectsState,
                            onUpdateStatus = viewModel::updateProjectStatus,
                            onDeleteProject = viewModel::deleteProject,
                            onLoadIntoScriptStudio = { body ->
                                viewModel.setSharedScriptDraft(body)
                                currentDestination = StudioDestination.SCRIPT
                            },
                            onShowMessage = { localToastMessage = it },
                            modifier = contentModifier
                        )
                        StudioDestination.SETTINGS -> SettingsScreen(
                            userEmail = userEmail,
                            userName = userName,
                            preferences = preferences,
                            onSetDefaultLanguage = viewModel::setDefaultLanguage,
                            onSetDefaultFormat = viewModel::setDefaultFormat,
                            onSetNiche = viewModel::setChannelNiche,
                            onSignOut = onSignOut,
                            modifier = contentModifier
                        )
                    }
                }
            }
        }
    }
}
