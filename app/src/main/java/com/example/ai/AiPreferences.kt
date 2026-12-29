package com.example.ai

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.aiDataStore: DataStore<Preferences> by preferencesDataStore(name = "chhavigram_ai_prefs")

data class AiSettings(
    val geminiApiKey: String = "",
    val selectedGeminiModel: String = AiModelCatalog.DEFAULT_GEMINI_MODEL,
    val autoDailyEnabled: Boolean = true,
    val dailyBatchSize: Int = 3,
    val autoEngagementEnabled: Boolean = true,
    val lastAutoRunEpochMs: Long = 0L,
    val totalAiPostsCreated: Int = 0
) {
    fun hasApiKey(): Boolean = geminiApiKey.trim().isNotEmpty()
}

class AiPreferences(private val context: Context) {

    private object Keys {
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val SELECTED_MODEL = stringPreferencesKey("selected_gemini_model")
        val AUTO_DAILY_ENABLED = booleanPreferencesKey("auto_daily_enabled")
        val DAILY_BATCH_SIZE = intPreferencesKey("daily_batch_size")
        val AUTO_ENGAGEMENT_ENABLED = booleanPreferencesKey("auto_engagement_enabled")
        val LAST_AUTO_RUN_MS = longPreferencesKey("last_auto_run_ms")
        val TOTAL_AI_POSTS = intPreferencesKey("total_ai_posts")
    }

    /**
     * Reads BuildConfig.GEMINI_API_KEY safely via reflection so builds without
     * a bundled .env key still compile cleanly.
     */
    private fun readBundledGeminiKey(): String {
        return runCatching {
            val field = BuildConfig::class.java.getField("GEMINI_API_KEY")
            (field.get(null) as? String)?.trim().orEmpty()
        }.getOrDefault("")
            .takeIf { it.isNotBlank() && it != "MY_GEMINI_API_KEY" && it != "null" }
            .orEmpty()
    }

    val settingsFlow: Flow<AiSettings> = context.aiDataStore.data.map { prefs ->
        val savedKey = prefs[Keys.GEMINI_API_KEY].orEmpty().trim()
        val effectiveKey = savedKey.ifBlank { readBundledGeminiKey() }
        AiSettings(
            geminiApiKey = effectiveKey,
            selectedGeminiModel = prefs[Keys.SELECTED_MODEL]
                ?.takeIf { it.isNotBlank() } ?: AiModelCatalog.DEFAULT_GEMINI_MODEL,
            autoDailyEnabled = prefs[Keys.AUTO_DAILY_ENABLED] ?: true,
            dailyBatchSize = (prefs[Keys.DAILY_BATCH_SIZE] ?: 3).coerceIn(1, 10),
            autoEngagementEnabled = prefs[Keys.AUTO_ENGAGEMENT_ENABLED] ?: true,
            lastAutoRunEpochMs = prefs[Keys.LAST_AUTO_RUN_MS] ?: 0L,
            totalAiPostsCreated = prefs[Keys.TOTAL_AI_POSTS] ?: 0
        )
    }

    suspend fun getSettings(): AiSettings = settingsFlow.first()

    suspend fun setApiKey(key: String) {
        context.aiDataStore.edit { it[Keys.GEMINI_API_KEY] = key.trim() }
    }

    suspend fun setSelectedModel(modelId: String) {
        context.aiDataStore.edit { it[Keys.SELECTED_MODEL] = modelId.trim() }
    }

    suspend fun setAutoDailyEnabled(enabled: Boolean) {
        context.aiDataStore.edit { it[Keys.AUTO_DAILY_ENABLED] = enabled }
    }

    suspend fun setDailyBatchSize(count: Int) {
        context.aiDataStore.edit { it[Keys.DAILY_BATCH_SIZE] = count.coerceIn(1, 10) }
    }

    suspend fun setAutoEngagementEnabled(enabled: Boolean) {
        context.aiDataStore.edit { it[Keys.AUTO_ENGAGEMENT_ENABLED] = enabled }
    }

    suspend fun recordAutoRunCompleted(postsAdded: Int, timestampMs: Long = System.currentTimeMillis()) {
        context.aiDataStore.edit { prefs ->
            prefs[Keys.LAST_AUTO_RUN_MS] = timestampMs
            prefs[Keys.TOTAL_AI_POSTS] = (prefs[Keys.TOTAL_AI_POSTS] ?: 0) + postsAdded
        }
    }
}
