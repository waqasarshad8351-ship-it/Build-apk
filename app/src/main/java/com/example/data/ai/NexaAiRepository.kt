package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.CalendarSuggestionItem
import com.example.data.model.ContentCategory
import com.example.data.model.ContentFormat
import com.example.data.model.ContentLanguage
import com.example.data.model.GeneratedScriptResult
import com.example.data.model.RepurposeResult
import com.example.data.model.ScriptScene
import com.example.data.model.SeoOptimizationResult
import com.example.data.model.StoryboardScene
import com.example.data.model.ThumbnailStyle
import com.example.data.model.TitleIdea
import com.example.data.model.VideoStoryboardResult
import com.example.data.model.VisualStyle
import com.example.data.model.WatchTimeAuditResult
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "NexaAiRepository"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val IMAGE_MODEL = "gemini-nano-banana-2.1"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class NexaAiRepository {

    private val systemPrompt = content {
        text(
            "You are Nexa AI Studio, an ethical YouTube creation and audience-retention strategist. " +
                "Never suggest misleading clickbait, bots, fake views, artificial watch time, or engagement manipulation. " +
                "Never promise guaranteed views, subscribers, or monetization. Focus strictly on storytelling quality, " +
                "honest curiosity loops, pacing, clarity, and genuine viewer value."
        )
    }

    private fun createTextModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema? = null,
        maxTokens: Int = 8192
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = systemPrompt,
        generationConfig = generationConfig {
            if (schema != null) {
                responseMimeType = "application/json"
                responseSchema = schema
            }
            maxOutputTokens = maxTokens
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private val primaryFreeTextModel by lazy {
        createTextModel(PRIMARY_MODEL, ThinkingLevel.LOW, schema = null, maxTokens = 4096)
    }

    private val fallbackFreeTextModel by lazy {
        createTextModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, schema = null, maxTokens = 4096)
    }

    private val scriptSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string("Compelling, honest YouTube video title"),
            "openingHook" to Schema.string("High-retention 0-10 second opening hook"),
            "curiosityLoops" to Schema.array(
                items = Schema.string(),
                description = "2 to 4 open curiosity loops woven across the video"
            ),
            "scenes" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "sceneNumber" to Schema.integer(),
                        "timestampRange" to Schema.string("e.g. 0:00 - 0:25"),
                        "narration" to Schema.string("Spoken voiceover/script lines in requested language"),
                        "visualDirection" to Schema.string("Camera framing, b-roll, graphics, or on-screen action"),
                        "retentionCue" to Schema.string("Pattern interrupt, audio cue, or pacing note")
                    )
                ),
                description = "Sequential scene-by-scene breakdown"
            ),
            "endingCta" to Schema.string("Rewarding payoff and natural call to action"),
            "alternateHooks" to Schema.array(
                items = Schema.string(),
                description = "2 alternative opening hooks to test"
            ),
            "alternateVersionSummary" to Schema.string("A concise alternate script angle or variation")
        )
    )

    private val primaryScriptModel by lazy {
        createTextModel(PRIMARY_MODEL, ThinkingLevel.LOW, schema = scriptSchema, maxTokens = 8192)
    }

    private val fallbackScriptModel by lazy {
        createTextModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, schema = scriptSchema, maxTokens = 8192)
    }

    private val storyboardSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(),
            "transitionSummary" to Schema.string(),
            "scenes" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "sceneIndex" to Schema.integer(),
                        "durationSeconds" to Schema.integer(),
                        "voiceoverLine" to Schema.string(),
                        "imagePrompt" to Schema.string("Detailed visual prompt for generating this scene"),
                        "subtitleText" to Schema.string("Short crisp subtitle overlay"),
                        "transitionType" to Schema.string("e.g. Match Cut, Whip Pan, Cross Dissolve")
                    )
                )
            )
        )
    )

    private val primaryStoryboardModel by lazy {
        createTextModel(PRIMARY_MODEL, ThinkingLevel.LOW, schema = storyboardSchema, maxTokens = 8192)
    }

    private val fallbackStoryboardModel by lazy {
        createTextModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, schema = storyboardSchema, maxTokens = 8192)
    }

    private val watchTimeSchema = Schema.obj(
        properties = mapOf(
            "engagementScore" to Schema.integer("Honest retention readiness score 1-100"),
            "hookRewrite5To10s" to Schema.string("Rewritten first 5-10 seconds for higher viewer retention"),
            "strongerHooks" to Schema.array(items = Schema.string()),
            "slowSections" to Schema.array(items = Schema.string()),
            "pacingSuggestions" to Schema.array(items = Schema.string()),
            "recommendedDuration" to Schema.string(),
            "averageViewDurationTips" to Schema.array(items = Schema.string()),
            "retentionSummary" to Schema.string()
        )
    )

    private val primaryWatchTimeModel by lazy {
        createTextModel(PRIMARY_MODEL, ThinkingLevel.LOW, schema = watchTimeSchema, maxTokens = 4096)
    }

    private val fallbackWatchTimeModel by lazy {
        createTextModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, schema = watchTimeSchema, maxTokens = 4096)
    }

    private val seoSchema = Schema.obj(
        properties = mapOf(
            "titles" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(),
                        "strengthScore" to Schema.integer("1-100 honest clarity & CTR potential score"),
                        "rationale" to Schema.string()
                    )
                )
            ),
            "description" to Schema.string(),
            "hashtags" to Schema.array(items = Schema.string()),
            "tags" to Schema.array(items = Schema.string()),
            "thumbnailTextIdeas" to Schema.array(items = Schema.string()),
            "optimizationTips" to Schema.array(items = Schema.string()),
            "clickbaitSafetyCheck" to Schema.string()
        )
    )

    private val primarySeoModel by lazy {
        createTextModel(PRIMARY_MODEL, ThinkingLevel.LOW, schema = seoSchema, maxTokens = 4096)
    }

    private val fallbackSeoModel by lazy {
        createTextModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, schema = seoSchema, maxTokens = 4096)
    }

    private val repurposeSchema = Schema.obj(
        properties = mapOf(
            "youtubeShorts" to Schema.array(items = Schema.string()),
            "instagramReels" to Schema.array(items = Schema.string()),
            "facebookReels" to Schema.array(items = Schema.string()),
            "tiktokScripts" to Schema.array(items = Schema.string()),
            "socialCaptions" to Schema.array(items = Schema.string())
        )
    )

    private val primaryRepurposeModel by lazy {
        createTextModel(PRIMARY_MODEL, ThinkingLevel.LOW, schema = repurposeSchema, maxTokens = 8192)
    }

    private val fallbackRepurposeModel by lazy {
        createTextModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, schema = repurposeSchema, maxTokens = 8192)
    }

    private val calendarSchema = Schema.obj(
        properties = mapOf(
            "suggestions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "dayNumber" to Schema.integer(),
                        "topicTitle" to Schema.string(),
                        "category" to Schema.string(),
                        "format" to Schema.enumeration(listOf("SHORTS_9_16", "LONG_16_9")),
                        "notes" to Schema.string()
                    )
                )
            )
        )
    )

    private val primaryCalendarModel by lazy {
        createTextModel(PRIMARY_MODEL, ThinkingLevel.LOW, schema = calendarSchema, maxTokens = 8192)
    }

    private val fallbackCalendarModel by lazy {
        createTextModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, schema = calendarSchema, maxTokens = 8192)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private suspend fun streamText(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        prompt: String
    ): String = runWithFallback(primary, fallback) { model ->
        val buffer = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                buffer.append(delta)
            }
        }
        buffer.toString().also {
            if (it.isBlank()) throw IllegalStateException("AI model returned an empty response.")
        }
    }

    suspend fun generateScript(
        topic: String,
        language: ContentLanguage,
        category: ContentCategory,
        format: ContentFormat,
        durationMinutes: Int,
        existingScriptToImprove: String = ""
    ): GeneratedScriptResult {
        val modeInstruction = if (existingScriptToImprove.isBlank()) {
            "Create a brand-new original script on topic: \"$topic\"."
        } else {
            "Improve and upgrade this existing script while keeping the creator's core voice:\n$existingScriptToImprove\nTopic focus: \"$topic\"."
        }
        val prompt = """
            $modeInstruction
            Language: ${language.label} (write narration and hooks naturally in ${language.label}; keep visual directions clear).
            Category: ${category.label}
            Format: ${format.label} (${format.aspectLabel})
            Target Duration: $durationMinutes minute(s)
            Requirements:
            - Include a high-impact 0-10 second opening hook.
            - Include 2-4 curiosity loops that encourage natural retention.
            - Provide 4-8 scene-by-scene segments with timestamps, narration, visual direction, and retention cues.
            - Provide an engaging ending & honest CTA.
            - Provide 2 alternative hooks and 1 alternate script angle summary.
        """.trimIndent()

        val rawJson = streamText(primaryScriptModel, fallbackScriptModel, prompt)
        val obj = JSONObject(rawJson)
        val scenesArr = obj.optJSONArray("scenes")
        val scenes = buildList {
            if (scenesArr != null) {
                for (i in 0 until scenesArr.length()) {
                    val s = scenesArr.getJSONObject(i)
                    add(
                        ScriptScene(
                            sceneNumber = s.optInt("sceneNumber", i + 1),
                            timestampRange = s.optString("timestampRange", ""),
                            narration = s.optString("narration", ""),
                            visualDirection = s.optString("visualDirection", ""),
                            retentionCue = s.optString("retentionCue", "")
                        )
                    )
                }
            }
        }
        return GeneratedScriptResult(
            title = obj.optString("title", topic),
            openingHook = obj.optString("openingHook", ""),
            curiosityLoops = obj.optJSONArray("curiosityLoops").toStringList(),
            scenes = scenes,
            endingCta = obj.optString("endingCta", ""),
            alternateHooks = obj.optJSONArray("alternateHooks").toStringList(),
            alternateVersionSummary = obj.optString("alternateVersionSummary", "")
        )
    }

    suspend fun generateVideoStoryboard(
        scriptText: String,
        style: VisualStyle,
        format: ContentFormat,
        language: ContentLanguage
    ): VideoStoryboardResult {
        val prompt = """
            Convert the following video script into a 4-to-6 scene production storyboard.
            Visual Style: ${style.label} (${style.promptHint})
            Format: ${format.label} (${format.aspectLabel})
            Language: ${language.label}
            Script:
            $scriptText

            For each scene, provide durationSeconds, voiceoverLine (in ${language.label}), a vivid imagePrompt matching "${style.label}", crisp subtitleText, and transitionType.
        """.trimIndent()

        val rawJson = streamText(primaryStoryboardModel, fallbackStoryboardModel, prompt)
        val obj = JSONObject(rawJson)
        val arr = obj.optJSONArray("scenes")
        val scenes = buildList {
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val s = arr.getJSONObject(i)
                    add(
                        StoryboardScene(
                            sceneIndex = s.optInt("sceneIndex", i + 1),
                            durationSeconds = s.optInt("durationSeconds", 8),
                            voiceoverLine = s.optString("voiceoverLine", ""),
                            imagePrompt = s.optString("imagePrompt", ""),
                            subtitleText = s.optString("subtitleText", ""),
                            transitionType = s.optString("transitionType", "Smooth Cut")
                        )
                    )
                }
            }
        }
        return VideoStoryboardResult(
            title = obj.optString("title", "AI Video Storyboard"),
            formatLabel = "${format.label} (${format.aspectLabel})",
            visualStyleLabel = style.label,
            scenes = scenes,
            transitionSummary = obj.optString("transitionSummary", "")
        )
    }

    suspend fun generateThumbnailConcepts(
        videoTitle: String,
        style: ThumbnailStyle,
        category: ContentCategory
    ): List<String> {
        val prompt = """
            Generate 3 distinct, high-contrast YouTube thumbnail visual concepts for:
            Video Title: "$videoTitle"
            Style: ${style.label}
            Category: ${category.label}
            Return a clean numbered list with exact composition, subject pose/expression, lighting, color palette, and 2-4 word overlay text idea. Avoid misleading clickbait.
        """.trimIndent()
        val text = streamText(primaryFreeTextModel, fallbackFreeTextModel, prompt)
        return text.split(Regex("\n(?=\\d+\\.)")).map { it.trim() }.filter { it.isNotBlank() }
    }

    suspend fun generateAiImage(
        prompt: String,
        isPortrait9x16: Boolean
    ): Bitmap {
        val ratio = if (isPortrait9x16) AspectRatio.PORTRAIT_9x16 else AspectRatio.LANDSCAPE_16x9
        val config = generationConfig {
            responseModalities = listOf(ResponseModality.IMAGE)
            imageConfig = ImageConfig.builder()
                .setAspectRatio(ratio)
                .setImageSize(ImageSize.SIZE_1K)
                .build()
        }
        val imageModel = Firebase.ai.generativeModel(
            modelName = IMAGE_MODEL,
            generationConfig = config
        )
        return withTimeout(IMAGE_TIMEOUT_MS) {
            val response = imageModel.generateContent(prompt)
            val imagePart = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
            imagePart?.image ?: throw IllegalStateException(
                "No image returned. Note: Gemini image generation ($IMAGE_MODEL) requires Firebase Blaze billing."
            )
        }
    }

    suspend fun analyzeWatchTime(
        scriptOrIdea: String,
        format: ContentFormat,
        channelContextNote: String = ""
    ): WatchTimeAuditResult {
        val prompt = """
            Analyze this YouTube ${format.label} script/outline for genuine audience retention and watch time (no bots, no fake metrics, no misleading clickbait).
            ${if (channelContextNote.isNotBlank()) "Channel Context: $channelContextNote\n" else ""}
            Script / Outline:
            $scriptOrIdea

            Provide:
            - engagementScore (1-100)
            - hookRewrite5To10s (rewritten opening 5-10 seconds)
            - strongerHooks (3 alternative hook lines)
            - slowSections (boring or slow areas to trim or tighten)
            - pacingSuggestions (scene changes & rhythm improvements)
            - recommendedDuration (ideal target duration with reason)
            - averageViewDurationTips (actionable genuine AVD tips)
            - retentionSummary (concise overview)
        """.trimIndent()

        val rawJson = streamText(primaryWatchTimeModel, fallbackWatchTimeModel, prompt)
        val obj = JSONObject(rawJson)
        return WatchTimeAuditResult(
            engagementScore = obj.optInt("engagementScore", 70).coerceIn(1, 100),
            hookRewrite5To10s = obj.optString("hookRewrite5To10s", ""),
            strongerHooks = obj.optJSONArray("strongerHooks").toStringList(),
            slowSections = obj.optJSONArray("slowSections").toStringList(),
            pacingSuggestions = obj.optJSONArray("pacingSuggestions").toStringList(),
            recommendedDuration = obj.optString("recommendedDuration", ""),
            averageViewDurationTips = obj.optJSONArray("averageViewDurationTips").toStringList(),
            retentionSummary = obj.optString("retentionSummary", "")
        )
    }

    suspend fun generateSeoPackage(
        topicOrScript: String,
        language: ContentLanguage,
        category: ContentCategory
    ): SeoOptimizationResult {
        val prompt = """
            Act as an ethical YouTube SEO strategist. Avoid misleading clickbait.
            Topic / Script Summary:
            $topicOrScript
            Language: ${language.label}
            Category: ${category.label}

            Return:
            - 5 SEO-friendly titles with honest strengthScore (1-100) and rationale
            - Complete YouTube description with keywords and chapter structure
            - 8 relevant hashtags
            - 15 YouTube search tags/keywords
            - 4 concise thumbnail text suggestions (2-4 words each)
            - 4 content optimization suggestions
            - clickbaitSafetyCheck confirming titles match content honestly
        """.trimIndent()

        val rawJson = streamText(primarySeoModel, fallbackSeoModel, prompt)
        val obj = JSONObject(rawJson)
        val titlesArr = obj.optJSONArray("titles")
        val titles = buildList {
            if (titlesArr != null) {
                for (i in 0 until titlesArr.length()) {
                    val item = titlesArr.getJSONObject(i)
                    add(
                        TitleIdea(
                            title = item.optString("title", ""),
                            strengthScore = item.optInt("strengthScore", 75).coerceIn(1, 100),
                            rationale = item.optString("rationale", "")
                        )
                    )
                }
            }
        }
        return SeoOptimizationResult(
            titles = titles,
            description = obj.optString("description", ""),
            hashtags = obj.optJSONArray("hashtags").toStringList(),
            tags = obj.optJSONArray("tags").toStringList(),
            thumbnailTextIdeas = obj.optJSONArray("thumbnailTextIdeas").toStringList(),
            optimizationTips = obj.optJSONArray("optimizationTips").toStringList(),
            clickbaitSafetyCheck = obj.optString("clickbaitSafetyCheck", "")
        )
    }

    suspend fun repurposeScript(
        longScript: String,
        language: ContentLanguage
    ): RepurposeResult {
        val prompt = """
            Repurpose this long-form YouTube script into multi-platform short-form scripts in ${language.label}:
            $longScript

            Generate:
            - 2 YouTube Shorts scripts (30-55s with 2s hook)
            - 2 Instagram Reels scripts (fast visual punch + saveable takeaway)
            - 2 Facebook Reels scripts (relatable storytelling + comment question)
            - 2 TikTok scripts (pattern interrupt + punchy payoff)
            - 4 short social captions & posts
        """.trimIndent()

        val rawJson = streamText(primaryRepurposeModel, fallbackRepurposeModel, prompt)
        val obj = JSONObject(rawJson)
        return RepurposeResult(
            youtubeShorts = obj.optJSONArray("youtubeShorts").toStringList(),
            instagramReels = obj.optJSONArray("instagramReels").toStringList(),
            facebookReels = obj.optJSONArray("facebookReels").toStringList(),
            tiktokScripts = obj.optJSONArray("tiktokScripts").toStringList(),
            socialCaptions = obj.optJSONArray("socialCaptions").toStringList()
        )
    }

    suspend fun generate30DayCalendar(
        niche: String,
        language: ContentLanguage,
        category: ContentCategory,
        performanceNote: String = ""
    ): List<CalendarSuggestionItem> {
        val prompt = """
            Create a 30-day YouTube content calendar (days 1 to 30) mixing Long Videos (LONG_16_9) and Shorts (SHORTS_9_16).
            Niche: $niche
            Primary Category: ${category.label}
            Language: ${language.label}
            ${if (performanceNote.isNotBlank()) "Channel Performance Context: $performanceNote\n" else ""}
            Return 15 high-impact scheduled slots covering days 1..30 (e.g. days 1,3,5,...,29) or up to 30 concise topics with dayNumber (1-30), topicTitle, category, format, and practical production notes.
        """.trimIndent()

        val rawJson = streamText(primaryCalendarModel, fallbackCalendarModel, prompt)
        val obj = JSONObject(rawJson)
        val arr = obj.optJSONArray("suggestions")
        return buildList {
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val item = arr.getJSONObject(i)
                    add(
                        CalendarSuggestionItem(
                            dayNumber = item.optInt("dayNumber", i + 1).coerceIn(1, 30),
                            topicTitle = item.optString("topicTitle", "Creator Video Idea"),
                            category = item.optString("category", category.label),
                            format = ContentFormat.fromRaw(item.optString("format", "LONG_16_9")),
                            notes = item.optString("notes", "")
                        )
                    )
                }
            }
        }
    }

    suspend fun runCreatorUtility(
        toolTitle: String,
        input: String,
        language: ContentLanguage
    ): String {
        val prompt = """
            Tool: $toolTitle
            Language: ${language.label}
            Input:
            $input

            Provide a structured, immediately usable creator result. If checking originality or copyright/licensing, give clear educational guidance and checklist items without claiming legal certification.
        """.trimIndent()
        return streamText(primaryFreeTextModel, fallbackFreeTextModel, prompt)
    }

    private fun org.json.JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { optString(it).takeIf { s -> s.isNotBlank() } }
    }
}
