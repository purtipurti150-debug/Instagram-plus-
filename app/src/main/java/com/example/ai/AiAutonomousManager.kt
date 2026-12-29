package com.example.ai

import com.example.data.LocalSocialRepository
import com.example.data.PostType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

data class AiRunStatus(
    val isRunning: Boolean = false,
    val progressText: String = "",
    val lastSummary: String = "",
    val lastError: String? = null,
    val liveModels: List<GeminiModelOption> = AiModelCatalog.GEMINI_MODELS,
    val isLoadingModels: Boolean = false,
    val connectionTestStatus: String? = null
)

/**
 * Coordinates autonomous daily posting & reel generation for all 50 AI model
 * creator profiles using the app's Gemini API key (with graceful local fallback).
 */
class AiAutonomousManager(
    private val aiPreferences: AiPreferences,
    private val apiClient: GeminiApiClient = GeminiApiClient()
) {
    private val _status = MutableStateFlow(AiRunStatus())
    val status: StateFlow<AiRunStatus> = _status.asStateFlow()

    private val dayMillis = 24L * 60L * 60L * 1000L

    suspend fun maybeRunDailyAutoPosts(localRepo: LocalSocialRepository): Int {
        val settings = aiPreferences.getSettings()
        if (!settings.autoDailyEnabled) return 0
        val now = System.currentTimeMillis()
        if (settings.lastAutoRunEpochMs > 0L && (now - settings.lastAutoRunEpochMs) < dayMillis) {
            return 0
        }
        return runBatch(
            localRepo = localRepo,
            count = settings.dailyBatchSize,
            isDailyAuto = true
        )
    }

    suspend fun runBatch(
        localRepo: LocalSocialRepository,
        count: Int,
        isDailyAuto: Boolean = false
    ): Int {
        if (_status.value.isRunning) return 0
        val settings = aiPreferences.getSettings()
        val safeCount = count.coerceIn(1, 10)
        val pickedCreators = AiModelCatalog.AI_CREATORS.shuffled().take(safeCount)

        _status.update {
            it.copy(
                isRunning = true,
                lastError = null,
                progressText = if (isDailyAuto) "रोज़ाना AI पोस्ट शुरू हो रही हैं..." else "AI क्रिएटर्स तैयार हो रहे हैं..."
            )
        }

        var createdCount = 0
        var liveApiCount = 0
        try {
            pickedCreators.forEachIndexed { idx, creator ->
                val postType = if (idx % 3 == 2) PostType.REEL else PostType.PHOTO
                val typeLabel = if (postType == PostType.REEL) "रील" else "पोस्ट"
                _status.update {
                    it.copy(progressText = "${creator.displayName} $typeLabel बना रहा है (${idx + 1}/$safeCount)...")
                }

                val generated = apiClient.generateCreatorContent(
                    apiKey = settings.geminiApiKey,
                    preferredModelId = settings.selectedGeminiModel,
                    creator = creator,
                    postType = postType
                )
                if (generated.isLiveApi) liveApiCount++

                withContext(Dispatchers.Default) {
                    localRepo.publishAsAiCreator(
                        creator = creator,
                        postType = postType,
                        generated = generated,
                        addPeerEngagement = settings.autoEngagementEnabled
                    )
                }
                createdCount++
            }

            aiPreferences.recordAutoRunCompleted(postsAdded = createdCount)
            val modeSummary = if (liveApiCount > 0) {
                "$liveApiCount लाइव Gemini API से"
            } else if (settings.hasApiKey()) {
                "बैकअप टेम्प्लेट से (API जांचें)"
            } else {
                "ऑफ़लाइन डेमो से (लाइव के लिए API Key जोड़ें)"
            }
            _status.update {
                it.copy(
                    isRunning = false,
                    progressText = "",
                    lastSummary = "$createdCount नई AI पोस्ट/रील अपलोड हुईं ($modeSummary)।"
                )
            }
        } catch (e: Exception) {
            _status.update {
                it.copy(
                    isRunning = false,
                    progressText = "",
                    lastError = e.localizedMessage ?: "AI पोस्ट बनाते समय समस्या आई।"
                )
            }
        }
        return createdCount
    }

    suspend fun generateSingle(
        localRepo: LocalSocialRepository,
        creator: AiCreatorProfile,
        postType: PostType
    ): Result<String> {
        if (_status.value.isRunning) {
            return Result.failure(IllegalStateException("कृपया पिछली AI प्रक्रिया पूरी होने दें।"))
        }
        val settings = aiPreferences.getSettings()
        val label = if (postType == PostType.REEL) "रील" else "पोस्ट"
        _status.update {
            it.copy(
                isRunning = true,
                lastError = null,
                progressText = "${creator.displayName} नई $label तैयार कर रहा है..."
            )
        }
        return try {
            val generated = apiClient.generateCreatorContent(
                apiKey = settings.geminiApiKey,
                preferredModelId = settings.selectedGeminiModel,
                creator = creator,
                postType = postType
            )
            withContext(Dispatchers.Default) {
                localRepo.publishAsAiCreator(
                    creator = creator,
                    postType = postType,
                    generated = generated,
                    addPeerEngagement = settings.autoEngagementEnabled
                )
            }
            aiPreferences.recordAutoRunCompleted(postsAdded = 1)
            val src = if (generated.isLiveApi) "Gemini (${generated.usedModelId})" else "लोकल टेम्प्लेट"
            val summary = "${creator.displayName} ने नई $label अपलोड की · $src"
            _status.update {
                it.copy(
                    isRunning = false,
                    progressText = "",
                    lastSummary = summary
                )
            }
            Result.success(summary)
        } catch (e: Exception) {
            val msg = e.localizedMessage ?: "पोस्ट नहीं बन सकी।"
            _status.update { it.copy(isRunning = false, progressText = "", lastError = msg) }
            Result.failure(e)
        }
    }

    suspend fun refreshModelsFromApi(apiKey: String): Result<Int> {
        _status.update { it.copy(isLoadingModels = true, lastError = null) }
        val res = apiClient.fetchAvailableModels(apiKey)
        return res.map { live ->
            val merged = (live + AiModelCatalog.GEMINI_MODELS).distinctBy { it.id }
            _status.update {
                it.copy(
                    isLoadingModels = false,
                    liveModels = merged,
                    lastSummary = "API से ${live.size} लाइव Gemini मॉडल लोड हो गए!"
                )
            }
            live.size
        }.onFailure { err ->
            _status.update {
                it.copy(
                    isLoadingModels = false,
                    lastError = err.localizedMessage ?: "मॉडल सूची लोड नहीं हो सकी।"
                )
            }
        }
    }

    suspend fun testConnection(apiKey: String, preferredModelId: String): Result<String> {
        _status.update { it.copy(connectionTestStatus = "कनेक्शन जाँचा जा रहा है...") }
        val res = apiClient.testConnection(apiKey, preferredModelId)
        res.onSuccess { msg ->
            _status.update { it.copy(connectionTestStatus = msg) }
        }.onFailure { err ->
            _status.update {
                it.copy(connectionTestStatus = "त्रुटि: ${err.localizedMessage ?: "API Key या नेटवर्क जांचें।"}")
            }
        }
        return res
    }
}
