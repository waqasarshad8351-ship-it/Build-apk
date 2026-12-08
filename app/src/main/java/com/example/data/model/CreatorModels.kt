package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class CapabilityTier(val label: String) {
    FULLY_WORKING("Working via Firebase AI / On-Device"),
    REQUIRES_OAUTH_SETUP("Requires Google OAuth & YouTube API"),
    REQUIRES_PAID_BILLING("Requires Firebase Blaze / External Service"),
    REQUIRES_API_KEY("Requires External Render / TTS Key")
}

enum class ProjectType(val label: String) {
    SCRIPT("Script"),
    VIDEO_STUDIO("Video Studio"),
    WATCH_TIME("Watch Time"),
    SEO("SEO"),
    THUMBNAIL("Thumbnail"),
    VOICE("Voice"),
    REPURPOSE("Repurpose");

    companion object {
        fun fromRaw(raw: String): ProjectType =
            entries.firstOrNull { it.name == raw } ?: SCRIPT
    }
}

enum class ContentFormat(val label: String, val aspectLabel: String) {
    SHORTS_9_16("YouTube Shorts", "9:16"),
    LONG_16_9("Long Video", "16:9");

    companion object {
        fun fromRaw(raw: String): ContentFormat =
            entries.firstOrNull { it.name == raw } ?: LONG_16_9
    }
}

enum class ProjectStatus(val label: String) {
    DRAFT("Draft"),
    IN_PROGRESS("In Progress"),
    PUBLISHED("Published");

    companion object {
        fun fromRaw(raw: String): ProjectStatus =
            entries.firstOrNull { it.name == raw } ?: DRAFT
    }
}

enum class ContentLanguage(val label: String, val bcp47: String) {
    ENGLISH("English", "en-US"),
    URDU("Urdu", "ur-PK"),
    PUNJABI("Punjabi", "pa-IN"),
    ARABIC("Arabic", "ar-SA")
}

enum class ContentCategory(val label: String) {
    ISLAMIC("Islamic"),
    MOTIVATION("Motivation"),
    EDUCATION("Education"),
    KIDS("Kids"),
    NEWS("News"),
    ENTERTAINMENT("Entertainment"),
    STORIES("Stories"),
    DOCUMENTARY("Documentary"),
    BUSINESS("Business")
}

enum class VisualStyle(val label: String, val promptHint: String) {
    REALISTIC_HUMAN("Realistic Human-like AI", "photorealistic 8k DSLR portrait lighting, natural skin texture, authentic presenter expression"),
    CARTOON_3D("3D Cartoon Animation", "stylized 3D animated film render, expressive characters, vibrant volumetric lighting"),
    CINEMATIC_MOVIE("Cinematic Movie Style", "anamorphic cinema still, dramatic teal-and-violet rim light, shallow depth of field"),
    DOCUMENTARY("Documentary Style", "editorial documentary photography, atmospheric archival realism, crisp natural contrast")
}

enum class ThumbnailStyle(val label: String) {
    HIGH_CONTRAST_CREATOR("High-Contrast Creator"),
    CINEMATIC_DRAMA("Cinematic Drama"),
    MINIMAL_TECH("Minimal Tech Studio"),
    STORYTELLING_GLOW("Storytelling Glow")
}

@Keep
@IgnoreExtraProperties
data class CreatorProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val projectType: String = ProjectType.SCRIPT.name,
    val category: String = ContentCategory.EDUCATION.label,
    val language: String = ContentLanguage.ENGLISH.label,
    val format: String = ContentFormat.LONG_16_9.name,
    val durationMinutes: Long = 8L,
    val visualStyle: String? = null,
    val hookText: String? = null,
    val scriptContent: String = "",
    val seoSummary: String? = null,
    val status: String = ProjectStatus.DRAFT.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CalendarEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dayNumber: Long = 1L,
    val scheduledDate: String = "",
    val topicTitle: String = "",
    val category: String = ContentCategory.EDUCATION.label,
    val format: String = ContentFormat.LONG_16_9.name,
    val language: String = ContentLanguage.ENGLISH.label,
    val notes: String? = null,
    val status: String = ProjectStatus.DRAFT.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

// Structured AI output models

data class ScriptScene(
    val sceneNumber: Int,
    val timestampRange: String,
    val narration: String,
    val visualDirection: String,
    val retentionCue: String
)

data class GeneratedScriptResult(
    val title: String,
    val openingHook: String,
    val curiosityLoops: List<String>,
    val scenes: List<ScriptScene>,
    val endingCta: String,
    val alternateHooks: List<String>,
    val alternateVersionSummary: String
) {
    fun toFormattedText(): String = buildString {
        appendLine("# $title")
        appendLine()
        appendLine("## Opening Hook (0:00 - 0:10)")
        appendLine(openingHook)
        appendLine()
        if (curiosityLoops.isNotEmpty()) {
            appendLine("## Curiosity Loops")
            curiosityLoops.forEachIndexed { i, loop -> appendLine("${i + 1}. $loop") }
            appendLine()
        }
        appendLine("## Scene-by-Scene Script")
        scenes.forEach { scene ->
            appendLine("[Scene ${scene.sceneNumber} | ${scene.timestampRange}]")
            appendLine("Narration: ${scene.narration}")
            appendLine("Visual Direction: ${scene.visualDirection}")
            appendLine("Retention Cue: ${scene.retentionCue}")
            appendLine()
        }
        appendLine("## Engaging Ending & Call to Action")
        appendLine(endingCta)
        if (alternateHooks.isNotEmpty()) {
            appendLine()
            appendLine("## Alternative Hook Angles")
            alternateHooks.forEachIndexed { i, h -> appendLine("- Hook ${i + 1}: $h") }
        }
        if (alternateVersionSummary.isNotBlank()) {
            appendLine()
            appendLine("## Alternate Script Angle")
            appendLine(alternateVersionSummary)
        }
    }
}

data class StoryboardScene(
    val sceneIndex: Int,
    val durationSeconds: Int,
    val voiceoverLine: String,
    val imagePrompt: String,
    val subtitleText: String,
    val transitionType: String
)

data class VideoStoryboardResult(
    val title: String,
    val formatLabel: String,
    val visualStyleLabel: String,
    val scenes: List<StoryboardScene>,
    val transitionSummary: String
)

data class WatchTimeAuditResult(
    val engagementScore: Int,
    val hookRewrite5To10s: String,
    val strongerHooks: List<String>,
    val slowSections: List<String>,
    val pacingSuggestions: List<String>,
    val recommendedDuration: String,
    val averageViewDurationTips: List<String>,
    val retentionSummary: String
)

data class TitleIdea(
    val title: String,
    val strengthScore: Int,
    val rationale: String
)

data class SeoOptimizationResult(
    val titles: List<TitleIdea>,
    val description: String,
    val hashtags: List<String>,
    val tags: List<String>,
    val thumbnailTextIdeas: List<String>,
    val optimizationTips: List<String>,
    val clickbaitSafetyCheck: String
)

data class RepurposeResult(
    val youtubeShorts: List<String>,
    val instagramReels: List<String>,
    val facebookReels: List<String>,
    val tiktokScripts: List<String>,
    val socialCaptions: List<String>
)

data class CalendarSuggestionItem(
    val dayNumber: Int,
    val topicTitle: String,
    val category: String,
    val format: ContentFormat,
    val notes: String
)

data class YouTubeVideoMetric(
    val videoId: String,
    val title: String,
    val publishedAt: String,
    val views: Long,
    val likes: Long,
    val comments: Long,
    val durationLabel: String
)

data class DailyTrendPoint(
    val date: String,
    val views: Long,
    val watchMinutes: Long
)

data class YouTubeAnalyticsReport(
    val isConnected: Boolean = false,
    val channelTitle: String = "",
    val channelId: String = "",
    val subscriberCount: Long? = null,
    val totalChannelViews: Long? = null,
    val totalVideoCount: Long? = null,
    val last28DaysViews: Long? = null,
    val last28DaysWatchMinutes: Long? = null,
    val averageViewDurationSeconds: Long? = null,
    val averageViewPercentage: Double? = null,
    val subscribersGained: Long? = null,
    val returningViewersNote: String = "Returning viewers metric requires YouTube Analytics Studio / creator-level audience demographics report, which is not exposed on the standard v2 daily metrics query.",
    val retentionCurveNote: String = "Second-by-second audience retention curves require per-video elapsedVideoTimeRatio queries on YouTube Analytics API.",
    val topVideos: List<YouTubeVideoMetric> = emptyList(),
    val dailyTrends: List<DailyTrendPoint> = emptyList(),
    val statusMessage: String = "Not connected. Connect via Google OAuth to load your channel metrics."
)
