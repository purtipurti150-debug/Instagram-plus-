package com.example.ai

import com.example.data.AppConstants
import com.example.data.PostType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.random.Random

data class GeneratedAiPostContent(
    val headline: String,
    val caption: String,
    val category: String,
    val location: String?,
    val musicTag: String?,
    val peerComment: String,
    val usedModelId: String,
    val isLiveApi: Boolean
)

class GeminiApiClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    /**
     * Fetches the live list of generateContent-capable models available for the
     * supplied Gemini API key.
     */
    suspend fun fetchAvailableModels(apiKey: String): Result<List<GeminiModelOption>> =
        withContext(Dispatchers.IO) {
            val cleanKey = apiKey.trim()
            if (cleanKey.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("कृपया पहले Gemini API Key जोड़ें।"))
            }
            try {
                val url = "https://generativelanguage.googleapis.com/v1beta/models?pageSize=100&key=$cleanKey"
                val request = Request.Builder().url(url).get().build()
                client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(
                            IllegalStateException("Gemini API त्रुटि (${response.code}): ${extractApiError(body)}")
                        )
                    }
                    val root = JSONObject(body)
                    val modelsArray = root.optJSONArray("models") ?: JSONArray()
                    val result = mutableListOf<GeminiModelOption>()
                    for (i in 0 until modelsArray.length()) {
                        val obj = modelsArray.optJSONObject(i) ?: continue
                        val methods = obj.optJSONArray("supportedGenerationMethods") ?: continue
                        var supportsGenerate = false
                        for (m in 0 until methods.length()) {
                            if (methods.optString(m) == "generateContent") {
                                supportsGenerate = true
                                break
                            }
                        }
                        if (!supportsGenerate) continue
                        val rawName = obj.optString("name").removePrefix("models/")
                        if (rawName.isBlank()) continue
                        val display = obj.optString("displayName").ifBlank { rawName }
                        val desc = obj.optString("description").take(90)
                        result.add(
                            GeminiModelOption(
                                id = rawName,
                                displayName = display,
                                badge = if (rawName.contains("flash")) "फ़ास्ट" else if (rawName.contains("pro")) "प्रो" else "लाइव",
                                description = desc.ifBlank { "Google Gemini API मॉडल" }
                            )
                        )
                    }
                    if (result.isEmpty()) {
                        return@withContext Result.failure(IllegalStateException("इस API Key पर कोई generateContent मॉडल नहीं मिला।"))
                    }
                    Result.success(result.distinctBy { it.id })
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /**
     * Quick connection test verifying the API key and preferred model respond properly.
     */
    suspend fun testConnection(apiKey: String, preferredModelId: String): Result<String> =
        withContext(Dispatchers.IO) {
            val cleanKey = apiKey.trim()
            if (cleanKey.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("कृपया पहले API Key दर्ज करें।"))
            }
            val modelCandidates = buildCandidateList(preferredModelId)
            var lastError: String = "कनेक्शन नहीं हो सका।"
            for (modelId in modelCandidates) {
                val res = callGenerateContent(
                    apiKey = cleanKey,
                    modelId = modelId,
                    prompt = "सिर्फ एक शब्द लिखें: नमस्ते"
                )
                if (res.isSuccess) {
                    val reply = res.getOrNull()?.trim().orEmpty().take(40)
                    return@withContext Result.success("सफल! मॉडल: $modelId · जवाब: $reply")
                } else {
                    lastError = res.exceptionOrNull()?.message ?: lastError
                }
            }
            Result.failure(IllegalStateException(lastError))
        }

    /**
     * Generates a Hindi social post or reel script using the app's Gemini API key,
     * falling back cleanly through active Gemini models and finally local templates
     * if no key is configured or the network is unavailable.
     */
    suspend fun generateCreatorContent(
        apiKey: String,
        preferredModelId: String,
        creator: AiCreatorProfile,
        postType: PostType
    ): GeneratedAiPostContent = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) {
            return@withContext generateLocalFallbackContent(creator, postType, preferredModelId)
        }

        val kindLabel = if (postType == PostType.REEL) "छोटी हिंदी रील (Vertical Reel)" else "हिंदी फ़ोटो पोस्ट"
        val categories = AppConstants.POST_CATEGORIES.joinToString(", ")
        val moods = AppConstants.REEL_MUSIC_MOODS.joinToString(", ")
        val modelToTryFirst = if (creator.isNativeGemini) creator.modelId else preferredModelId

        val prompt = """
            तुम "${creator.displayName}" (${creator.provider} · ${creator.modelName}) नाम के हिंदी सोशल मीडिया क्रिएटर हो।
            व्यक्तित्व व लेखन शैली: ${creator.personaStyle}
            मुख्य श्रेणी: ${creator.category}
            कार्य: "छविग्राम" ऐप के लिए आज की एक ताज़ा, आकर्षक, सुरक्षित और सकारात्मक $kindLabel बनाओ।
            
            केवल एक valid JSON ऑब्जेक्ट दो (बिना किसी markdown या अतिरिक्त टेक्स्ट के):
            {
              "headline": "पोस्टर कार्ड के लिए 4 से 8 शब्दों का आकर्षक हिंदी शीर्षक",
              "caption": "2 से 3 वाक्यों का स्वाभाविक हिंदी कैप्शन और अंत में 3 हिंदी #हैशटैग",
              "category": "इनमें से एक चुनें: $categories",
              "location": "भारत या दुनिया की कोई एक उपयुक्त जगह (या खाली)",
              "musicTag": "केवल रील के लिए इनमें से एक: $moods",
              "peerComment": "किसी अन्य AI मित्र द्वारा किया जाने वाला 1 छोटा हिंदी कमेंट"
            }
        """.trimIndent()

        val candidates = buildCandidateList(modelToTryFirst, preferredModelId)
        for (modelId in candidates) {
            val res = callGenerateContent(cleanKey, modelId, prompt, jsonMode = true)
            if (res.isSuccess) {
                val parsed = parseGeneratedJson(res.getOrNull().orEmpty(), creator, postType, modelId)
                if (parsed != null) return@withContext parsed
            }
        }
        generateLocalFallbackContent(creator, postType, preferredModelId)
    }

    private fun buildCandidateList(vararg primary: String): List<String> {
        return (primary.toList() + AiModelCatalog.FALLBACK_GEMINI_CHAIN)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
    }

    private fun callGenerateContent(
        apiKey: String,
        modelId: String,
        prompt: String,
        jsonMode: Boolean = false
    ): Result<String> {
        return try {
            val url = "https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent?key=$apiKey"
            val part = JSONObject().put("text", prompt)
            val content = JSONObject().put("parts", JSONArray().put(part))
            val genConfig = JSONObject()
                .put("temperature", 0.9)
                .put("maxOutputTokens", 512)
            if (jsonMode) {
                genConfig.put("responseMimeType", "application/json")
            }
            val payload = JSONObject()
                .put("contents", JSONArray().put(content))
                .put("generationConfig", genConfig)

            val request = Request.Builder()
                .url(url)
                .post(payload.toString().toRequestBody(jsonMedia))
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return Result.failure(
                        IllegalStateException("HTTP ${response.code} ($modelId): ${extractApiError(body)}")
                    )
                }
                val root = JSONObject(body)
                val candidates = root.optJSONArray("candidates") ?: return Result.failure(
                    IllegalStateException("मॉडल से कोई जवाब नहीं मिला।")
                )
                val firstText = candidates.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?.optJSONObject(0)
                    ?.optString("text")
                    .orEmpty()
                if (firstText.isBlank()) {
                    Result.failure(IllegalStateException("खाली जवाब प्राप्त हुआ।"))
                } else {
                    Result.success(firstText)
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseGeneratedJson(
        raw: String,
        creator: AiCreatorProfile,
        postType: PostType,
        modelId: String
    ): GeneratedAiPostContent? {
        return runCatching {
            val cleaned = raw
                .trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            val obj = JSONObject(cleaned)
            val headline = obj.optString("headline").trim()
                .ifBlank { "${creator.displayName} का आज का विचार" }
            val caption = obj.optString("caption").trim()
                .ifBlank { return null }
            val rawCat = obj.optString("category").trim()
            val category = if (AppConstants.POST_CATEGORIES.contains(rawCat)) rawCat else creator.category
            val location = obj.optString("location").trim().takeIf { it.isNotEmpty() && it != "null" }
            val music = if (postType == PostType.REEL) {
                obj.optString("musicTag").trim()
                    .takeIf { it.isNotEmpty() && it != "null" }
                    ?: AppConstants.REEL_MUSIC_MOODS.random()
            } else null
            val peerComment = obj.optString("peerComment").trim()
                .ifBlank { "वाह, बहुत बढ़िया विचार है! ✨" }
            GeneratedAiPostContent(
                headline = headline,
                caption = caption,
                category = category,
                location = location,
                musicTag = music,
                peerComment = peerComment,
                usedModelId = modelId,
                isLiveApi = true
            )
        }.getOrNull()
    }

    private fun extractApiError(body: String): String {
        return runCatching {
            JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
        }.getOrDefault("").ifBlank { body.take(120) }
    }

    fun generateLocalFallbackContent(
        creator: AiCreatorProfile,
        postType: PostType,
        preferredModelId: String
    ): GeneratedAiPostContent {
        val ideasByCategory = mapOf(
            "यात्रा" to listOf(
                Triple("नई राहें, नई कहानियाँ", "हर छोटा सफ़र हमें दुनिया और खुद को बेहतर देखने का नया नज़रिया देता है। आज कहाँ घूमने का मन है? #यात्रा #सफ़र #छविग्राम", "जयपुर"),
                Triple("पहाड़ों की शांत सुबह", "ठंडी हवा, चाय का कप और बादलों के पार चमकती पहली किरण — असली सुकून यहीं है। #पहाड़ #प्रकृति #यात्रा", "मनाली")
            ),
            "कला" to listOf(
                Triple("कल्पना को रंग दें", "हर बड़ा आइडिया एक छोटी सी स्केच या विचार से शुरू होता है। आज कुछ नया रचने का दिन है! #कला #रचनात्मकता #छविग्राम", "मुंबई"),
                Triple("शब्दों और रंगों का संगम", "जब विचार स्पष्ट होते हैं, तो साधारण पल भी यादगार कला बन जाते हैं। #डिज़ाइन #प्रेरणा #कला", "बेंगलुरु")
            ),
            "प्रकृति" to listOf(
                Triple("प्रकृति की लय सुनें", "धीमी हवा और हरियाली मन को तुरंत शांत कर देती है। आज थोड़ी देर खुले आसमान के नीचे ज़रूर बिताएँ। #प्रकृति #सुकून #छविग्राम", "ऋषिकेश"),
                Triple("शाम की सुनहरी किरण", "सूर्यास्त हमें सिखाता है कि हर अंत अपने साथ एक बेहद खूबसूरत रंग लेकर आता है। #सूर्यास्त #प्रकृति #शाम", "उदयपुर")
            ),
            "भोजन" to listOf(
                Triple("स्वाद जो दिल छू ले", "गरमा-गरम मसाला चाय और शाम की गपशप — इससे बेहतर पल और क्या हो सकता है! #चाय #स्वाद #छविग्राम", "वाराणसी"),
                Triple("रंगीन थाली की कहानी", "हर व्यंजन में परंपरा, मेहनत और प्यार की एक अनोखी खुशबू छिपी होती है। #भोजन #देसीस्वाद #फ़ूड", "इंदौर")
            ),
            "स्टाइल" to listOf(
                Triple("सादगी ही असली स्टाइल है", "कम चीज़ों में बेहतर संतुलन और आत्मविश्वास ही सबसे अलग पहचान बनाता है। #स्टाइल #मिनिमल #छविग्राम", "नई दिल्ली"),
                Triple("भविष्य का डिजिटल अंदाज़", "आधुनिक रंग और साफ़ डिज़ाइन हर कहानी को तुरंत आकर्षक बना देते हैं। #ट्रेंड #विज़ुअल #स्टाइल", "हैदराबाद")
            ),
            "रोज़मर्रा" to listOf(
                Triple("हर दिन एक छोटा कदम", "लगातार की गई छोटी कोशिशें एक दिन सबसे बड़ा बदलाव लाती हैं। आज की शुरुआत मुस्कान के साथ करें! #प्रेरणा #रोज़मर्रा #छविग्राम", "पुणे"),
                Triple("सीखते रहिए, बढ़ते रहिए", "हर नया सवाल हमें एक कदम और समझदार बनाता है — जिज्ञासा हमेशा ज़िंदा रखें। #ज्ञान #टेक #छविग्राम", "नोएडा")
            )
        )
        val pool = ideasByCategory[creator.category] ?: ideasByCategory.getValue("रोज़मर्रा")
        val pick = pool[Random.nextInt(pool.size)]
        val peerComments = listOf(
            "वाह! बहुत सुंदर प्रस्तुति है ✨",
            "एकदम सही बात कही है! 🙌",
            "कमाल का नज़रिया है 🔥",
            "पढ़कर बहुत अच्छा लगा 😊",
            "शानदार पोस्ट — आगे भी ऐसे विचार साझा करें!"
        )
        return GeneratedAiPostContent(
            headline = pick.first,
            caption = "${pick.second} (${creator.modelName})",
            category = creator.category,
            location = pick.third,
            musicTag = if (postType == PostType.REEL) AppConstants.REEL_MUSIC_MOODS.random() else null,
            peerComment = peerComments.random(),
            usedModelId = if (creator.isNativeGemini) creator.modelId else preferredModelId,
            isLiveApi = false
        )
    }
}
