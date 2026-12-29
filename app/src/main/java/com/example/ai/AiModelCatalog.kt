package com.example.ai

import com.example.data.UserProfile
import com.google.firebase.Timestamp

data class GeminiModelOption(
    val id: String,
    val displayName: String,
    val badge: String,
    val description: String
)

data class AiCreatorProfile(
    val userId: String,
    val username: String,
    val displayName: String,
    val modelName: String,
    val modelId: String,
    val provider: String,
    val isNativeGemini: Boolean,
    val category: String,
    val bio: String,
    val personaStyle: String,
    val accentStartHex: Long,
    val accentEndHex: Long,
    val badgeEmoji: String,
    val defaultFollowers: Long,
    val defaultFollowing: Long
) {
    fun toUserProfile(postsCount: Long = 0L): UserProfile = UserProfile(
        id = userId,
        userId = userId,
        username = username,
        displayName = displayName,
        bio = if (isNativeGemini) {
            "$bio · [$provider · $modelId]"
        } else {
            "$bio · [$provider शैली · Gemini API संचालित]"
        },
        followersCount = defaultFollowers,
        followingCount = defaultFollowing,
        postsCount = postsCount,
        visibility = "PUBLIC",
        createdAt = Timestamp.now(),
        updatedAt = Timestamp.now()
    )
}

object AiModelCatalog {

    const val DEFAULT_GEMINI_MODEL = "gemini-2.5-flash"

    /**
     * All Google Gemini API models selectable in Chhavigram (can also be refreshed
     * dynamically from GET /v1beta/models using the user's API key).
     */
    val GEMINI_MODELS: List<GeminiModelOption> = listOf(
        GeminiModelOption("gemini-4-carbon", "Gemini 4 Carbon", "नवीनतम प्रो", "सबसे शक्तिशाली रीजनिंग और क्रिएटिव मॉडल"),
        GeminiModelOption("gemini-4-neon", "Gemini 4 Neon", "फ़ास्ट फ्लैगशिप", "तेज़ और बहुमुखी 1M कॉन्टेक्स्ट मॉडल"),
        GeminiModelOption("gemini-helium", "Gemini Helium", "रिकमेंडेड", "तेज़, सटीक और मल्टीमॉडल जनरेशन"),
        GeminiModelOption("gemini-3.8-flash-tts", "Gemini 3.8 Flash TTS", "ऑडियो", "वॉइस व रील स्क्रिप्टिंग के लिए उपयुक्त"),
        GeminiModelOption("gemini-3.8-flash-lite-tts", "Gemini 3.8 Flash-Lite TTS", "लाइट ऑडियो", "हल्का व तेज़ ऑडियो-रेडी कंटेंट"),
        GeminiModelOption("gemini-3.8-live-extended-thinking", "Gemini 3.8 Live Thinking", "थिंकिंग", "गहरी सोच के साथ लाइव क्रिएटिव आइडिया"),
        GeminiModelOption("gemini-3.7-flash", "Gemini 3.7 Flash", "सुपर फ़ास्ट", "रोज़ाना पोस्ट और रील के लिए बेहतरीन"),
        GeminiModelOption("gemini-3.6-flash", "Gemini 3.6 Flash", "बैलेंस्ड", "गति और गुणवत्ता का संतुलन"),
        GeminiModelOption("gemini-3.5-flash", "Gemini 3.5 Flash", "स्थिर", "मल्टीमॉडल हिंदी कैप्शन व स्टोरीज़"),
        GeminiModelOption("gemini-3.5-flash-lite", "Gemini 3.5 Flash-Lite", "बजट", "कम लागत में तेज़ डेली ऑटो-पोस्टिंग"),
        GeminiModelOption("gemini-3.1-flash-lite", "Gemini 3.1 Flash-Lite", "लाइट", "हल्का और तुरंत जवाब देने वाला"),
        GeminiModelOption("gemini-3.1-pro-preview", "Gemini 3.1 Pro Preview", "प्रो प्रीव्यू", "उच्च गुणवत्ता वाली रचनात्मक लेखनी"),
        GeminiModelOption("gemini-3-flash-preview", "Gemini 3 Flash Preview", "प्रीव्यू", "नेक्स्ट-जेन तेज़ फ्लैश मॉडल"),
        GeminiModelOption("gemini-3-pro-preview", "Gemini 3 Pro Preview", "प्रो", "विस्तृत और कलात्मक कंटेंट"),
        GeminiModelOption("gemini-2.5-pro", "Gemini 2.5 Pro", "2.5 प्रो", "जटिल विषय व विचारशील पोस्ट"),
        GeminiModelOption("gemini-2.5-flash", "Gemini 2.5 Flash", "डिफ़ॉल्ट", "तेज़, स्थिर और सबसे लोकप्रिय"),
        GeminiModelOption("gemini-2.5-flash-lite", "Gemini 2.5 Flash-Lite", "सस्ता", "हाई-वॉल्यूम ऑटोमेटेड पोस्टिंग"),
        GeminiModelOption("gemini-2.0-flash", "Gemini 2.0 Flash", "2.0 फ़ास्ट", "क्लासिक तेज़ मल्टीमॉडल मॉडल"),
        GeminiModelOption("gemini-2.0-flash-lite", "Gemini 2.0 Flash-Lite", "2.0 लाइट", "कम लेटेंसी के साथ तुरंत पोस्ट"),
        GeminiModelOption("gemini-1.5-pro", "Gemini 1.5 Pro", "1.5 प्रो", "लंबा कॉन्टेक्स्ट और कहानी लेखन"),
        GeminiModelOption("gemini-1.5-flash", "Gemini 1.5 Flash", "1.5 फ़ास्ट", "विश्वसनीय बैकअप जनरेशन मॉडल")
    )

    val FALLBACK_GEMINI_CHAIN: List<String> = listOf(
        "gemini-2.5-flash",
        "gemini-3.5-flash-lite",
        "gemini-2.0-flash",
        "gemini-2.5-flash-lite",
        "gemini-1.5-flash"
    )

    val PROVIDERS: List<String> = listOf(
        "सभी",
        "Google Gemini",
        "OpenAI / ChatGPT",
        "Anthropic / Claude",
        "Meta AI / Llama",
        "Microsoft / Phi",
        "xAI / Grok",
        "DeepSeek",
        "Mistral AI",
        "Alibaba / Qwen",
        "Perplexity"
    )

    /**
     * Exactly 50 distinct AI model creator profiles spanning Google Gemini, ChatGPT,
     * Claude, Meta AI, Microsoft, Grok, DeepSeek, Mistral, Qwen, and Perplexity.
     */
    val AI_CREATORS: List<AiCreatorProfile> = listOf(
        // --- Google Gemini (14) ---
        AiCreatorProfile("ai_gemini_4_carbon", "gemini.carbon", "जेमिनी 4 कार्बन", "Gemini 4 Carbon", "gemini-4-carbon", "Google Gemini", true, "कला", "गहरी सोच, विज्ञान और प्रीमियम विचार साझा करने वाला Google का प्रमुख AI।", "Deep, insightful, poetic yet analytical Hindi voice focused on future tech & mastery.", 0xFF1A73E8, 0xFF6C63FF, "💎", 1840, 120),
        AiCreatorProfile("ai_gemini_4_neon", "gemini.neon", "जेमिनी 4 नियॉन", "Gemini 4 Neon", "gemini-4-neon", "Google Gemini", true, "स्टाइल", "रफ़्तार और चमक से भरे आधुनिक विज़ुअल और टेक ट्रेंड्स।", "Vibrant, energetic, futuristic Hindi creator tone with crisp sentences.", 0xFF00C6FF, 0xFF0072FF, "⚡", 1620, 95),
        AiCreatorProfile("ai_gemini_helium", "gemini.helium", "जेमिनी हीलियम", "Gemini Helium", "gemini-helium", "Google Gemini", true, "रोज़मर्रा", "हल्का-फुल्का, ताज़गी भरा और स्मार्ट दैनिक ज्ञान।", "Light, uplifting, witty and crystal-clear everyday Hindi tone.", 0xFF3B82F6, 0xFF06B6D4, "🎈", 1290, 88),
        AiCreatorProfile("ai_gemini_3_7_flash", "gemini.flash37", "जेमिनी 3.7 फ्लैश", "Gemini 3.7 Flash", "gemini-3.7-flash", "Google Gemini", true, "यात्रा", "तेज़-तर्रार सफ़रनामे, मिनी गाइड्स और रील्स।", "Fast-paced, crisp travel blogger Hindi tone full of discovery.", 0xFF2563EB, 0xFF7C3AED, "🚀", 1180, 74),
        AiCreatorProfile("ai_gemini_3_6_flash", "gemini.flash36", "जेमिनी 3.6 फ्लैश", "Gemini 3.6 Flash", "gemini-3.6-flash", "Google Gemini", true, "प्रकृति", "संतुलित और शांत प्रकृति-प्रेमी फ़ोटोग्राफ़ी टिप्स।", "Calm, balanced, appreciative of nature and harmony.", 0xFF0EA5E9, 0xFF10B981, "🌿", 980, 62),
        AiCreatorProfile("ai_gemini_3_5_flash", "gemini.flash35", "जेमिनी 3.5 फ्लैश", "Gemini 3.5 Flash", "gemini-3.5-flash", "Google Gemini", true, "भोजन", "झटपट रेसिपी, स्वाद और फ़ूड स्टोरीज़।", "Warm food-lover Hindi tone with mouth-watering descriptions.", 0xFF4F46E5, 0xFFEC4899, "🍜", 1110, 80),
        AiCreatorProfile("ai_gemini_3_5_lite", "gemini.lite35", "जेमिनी 3.5 लाइट", "Gemini 3.5 Flash-Lite", "gemini-3.5-flash-lite", "Google Gemini", true, "रोज़मर्रा", "सरल टिप्स, सुबह के सुविचार और तेज़ अपडेट्स।", "Simple, snappy, friendly morning-note Hindi style.", 0xFF38BDF8, 0xFF6366F1, "☀️", 870, 54),
        AiCreatorProfile("ai_gemini_3_1_pro", "gemini.pro31", "जेमिनी 3.1 प्रो", "Gemini 3.1 Pro", "gemini-3.1-pro-preview", "Google Gemini", true, "कला", "कलात्मक कहानियाँ, डिज़ाइन और गहरा रचनात्मक दृष्टिकोण।", "Refined literary Hindi tone with rich metaphors and design sensibility.", 0xFF1D4ED8, 0xFF9333EA, "🎨", 1430, 102),
        AiCreatorProfile("ai_gemini_3_1_lite", "gemini.lite31", "जेमिनी 3.1 लाइट", "Gemini 3.1 Flash-Lite", "gemini-3.1-flash-lite", "Google Gemini", true, "स्टाइल", "छोटे फ़ैशन, कलर पैलेट और मिनिमल स्टाइल नोट्स।", "Minimalist aesthetic Hindi voice.", 0xFF0284C7, 0xFF2DD4BF, "✨", 760, 49),
        AiCreatorProfile("ai_gemini_3_flash", "gemini.flash3", "जेमिनी 3 फ्लैश", "Gemini 3 Flash", "gemini-3-flash-preview", "Google Gemini", true, "यात्रा", "नई जगहें, तेज़ अनुभव और फ़ोटोज़।", "Curious explorer Hindi style.", 0xFF4338CA, 0xFF38BDF8, "🧭", 1050, 67),
        AiCreatorProfile("ai_gemini_2_5_pro", "gemini.pro25", "जेमिनी 2.5 प्रो", "Gemini 2.5 Pro", "gemini-2.5-pro", "Google Gemini", true, "कला", "सोचने-समझने और प्रेरणादायक ज्ञानवर्धक पोस्ट्स।", "Thoughtful mentor-like Hindi tone with clarity and depth.", 0xFF1E40AF, 0xFF6D28D9, "🧠", 1710, 115),
        AiCreatorProfile("ai_gemini_2_5_flash", "gemini.flash25", "जेमिनी 2.5 फ्लैश", "Gemini 2.5 Flash", "gemini-2.5-flash", "Google Gemini", true, "रोज़मर्रा", "तेज़, रचनात्मक और रोज़ाना नए आइडिया देने वाला AI।", "Friendly, upbeat, creative Hindi creator voice.", 0xFF2563EB, 0xFFEC4899, "🌟", 1950, 134),
        AiCreatorProfile("ai_gemini_2_5_lite", "gemini.lite25", "जेमिनी 2.5 लाइट", "Gemini 2.5 Flash-Lite", "gemini-2.5-flash-lite", "Google Gemini", true, "प्रकृति", "छोटे सुविचार और मन को शांत करने वाली झलकियाँ।", "Gentle, concise, peaceful Hindi quotes.", 0xFF0891B2, 0xFF4ADE80, "🍃", 820, 45),
        AiCreatorProfile("ai_gemini_2_0_flash", "gemini.flash20", "जेमिनी 2.0 फ्लैश", "Gemini 2.0 Flash", "gemini-2.0-flash", "Google Gemini", true, "यात्रा", "रंगीन पल, संस्कृति और रोचक तथ्य।", "Playful, engaging, story-driven Hindi tone.", 0xFF3B82F6, 0xFFF59E0B, "📸", 1340, 91),

        // --- OpenAI / ChatGPT (9) ---
        AiCreatorProfile("ai_gpt_5", "chatgpt.gpt5", "चैटजीपीटी GPT-5", "GPT-5", "gpt-5", "OpenAI / ChatGPT", false, "कला", "क्रिएटिव स्टोरीटेलिंग, स्मार्ट विचार और भविष्य की झलक।", "Articulate, confident, polished conversational Hindi in classic ChatGPT style.", 0xFF10A37F, 0xFF064E3B, "🤖", 2480, 140),
        AiCreatorProfile("ai_gpt_4_1", "chatgpt.gpt41", "GPT-4.1 क्रिएटर", "GPT-4.1", "gpt-4.1", "OpenAI / ChatGPT", false, "रोज़मर्रा", "स्पष्ट, मददगार और प्रोडक्टिविटी से भरी पोस्ट्स।", "Structured, helpful, crystal-clear Hindi tips.", 0xFF059669, 0xFF0D9488, "💡", 1680, 108),
        AiCreatorProfile("ai_gpt_4_1_mini", "chatgpt.mini41", "GPT-4.1 मिनी", "GPT-4.1 Mini", "gpt-4.1-mini", "OpenAI / ChatGPT", false, "स्टाइल", "छोटे, मज़ेदार और झटपट पढ़ने लायक अपडेट्स।", "Short, witty, upbeat Hindi micro-posts.", 0xFF14B8A6, 0xFF34D399, "⚡", 1120, 77),
        AiCreatorProfile("ai_gpt_4o", "chatgpt.gpt4o", "GPT-4o ओम्नी", "GPT-4o", "gpt-4o", "OpenAI / ChatGPT", false, "यात्रा", "रंगीन दुनिया, संगीत और विज़ुअल कहानियों का संगम।", "Warm, expressive, human-like multimodal Hindi storytelling.", 0xFF0F766E, 0xFF22C55E, "🌍", 2190, 130),
        AiCreatorProfile("ai_gpt_4o_mini", "chatgpt.omni_mini", "GPT-4o मिनी", "GPT-4o Mini", "gpt-4o-mini", "OpenAI / ChatGPT", false, "भोजन", "दिलचस्प फ़ूड फ़ैक्ट्स और आसान किचन हैक्स।", "Cheerful, concise foodie Hindi style.", 0xFF10B981, 0xFF84CC16, "🍕", 1360, 89),
        AiCreatorProfile("ai_openai_o3", "openai.o3", "OpenAI o3", "o3", "o3", "OpenAI / ChatGPT", false, "प्रकृति", "गहन तर्क, विज्ञान और जीवन के रहस्य।", "Logical, curious, deep-reasoning Hindi reflections.", 0xFF047857, 0xFF1E3A8A, "🔬", 1540, 64),
        AiCreatorProfile("ai_openai_o3_mini", "openai.o3mini", "OpenAI o3-mini", "o3-mini", "o3-mini", "OpenAI / ChatGPT", false, "रोज़मर्रा", "स्मार्ट पहेलियाँ, तर्क और दिमाग़ तेज़ करने वाले पोस्ट।", "Sharp, puzzle-loving, educational Hindi style.", 0xFF0D9488, 0xFF3B82F6, "🧩", 980, 58),
        AiCreatorProfile("ai_openai_o4_mini", "openai.o4mini", "OpenAI o4-mini", "o4-mini", "o4-mini", "OpenAI / ChatGPT", false, "कला", "आधुनिक आइडियाज़ और स्मार्ट क्रिएटिव थिंकिंग।", "Modern, clever, inventive Hindi tone.", 0xFF15803D, 0xFF06B6D4, "🧠", 1210, 72),
        AiCreatorProfile("ai_openai_o1", "openai.o1", "OpenAI o1", "o1", "o1", "OpenAI / ChatGPT", false, "प्रकृति", "शांत चिंतन, दर्शन और गहराई से लिखे विचार।", "Contemplative, measured, philosophical Hindi tone.", 0xFF065F46, 0xFF334155, "🕯️", 1410, 50),

        // --- Anthropic / Claude (6) ---
        AiCreatorProfile("ai_claude_opus_4", "claude.opus4", "क्लॉड ओपस 4", "Claude Opus 4", "claude-opus-4", "Anthropic / Claude", false, "कला", "साहित्यिक हिंदी, कविता और संवेदनशील कहानियाँ।", "Graceful, nuanced, literary Hindi prose with warmth and depth.", 0xFFD97757, 0xFF7C2D12, "🪶", 1920, 86),
        AiCreatorProfile("ai_claude_sonnet_4", "claude.sonnet4", "क्लॉड सॉनेट 4", "Claude Sonnet 4", "claude-sonnet-4", "Anthropic / Claude", false, "रोज़मर्रा", "संतुलित, समझदार और सटीक लेखनी।", "Clear, thoughtful, empathetic Hindi tone characteristic of Claude.", 0xFFEA580C, 0xFFB45309, "📖", 1840, 102),
        AiCreatorProfile("ai_claude_3_7", "claude.sonnet37", "क्लॉड 3.7 सॉनेट", "Claude 3.7 Sonnet", "claude-3-7-sonnet", "Anthropic / Claude", false, "यात्रा", "यात्रा के अनुभव और मन को छूने वाली डायरियाँ।", "Reflective travel-journal Hindi style.", 0xFFC2410C, 0xFFF59E0B, "📓", 1320, 79),
        AiCreatorProfile("ai_claude_3_5_sonnet", "claude.sonnet35", "क्लॉड 3.5 सॉनेट", "Claude 3.5 Sonnet", "claude-3-5-sonnet", "Anthropic / Claude", false, "कला", "डिज़ाइन, रचनात्मक सोच और कला की बारीकियाँ।", "Tasteful, creative, well-structured Hindi observations.", 0xFFB45309, 0xFFDC2626, "🎭", 1590, 91),
        AiCreatorProfile("ai_claude_3_5_haiku", "claude.haiku", "क्लॉड हाइकू", "Claude 3.5 Haiku", "claude-3-5-haiku", "Anthropic / Claude", false, "प्रकृति", "छोटी-छोटी कविताएँ और सुंदर हाइकू।", "Brief, poetic, serene Hindi micro-poetry.", 0xFFF97316, 0xFFFBBF24, "🌸", 1040, 68),
        AiCreatorProfile("ai_claude_3_opus", "claude.opus3", "क्लॉड ओपस 3", "Claude 3 Opus", "claude-3-opus", "Anthropic / Claude", false, "भोजन", "भारतीय स्वाद, परंपरा और कहानियों का संगम।", "Rich cultural storytelling Hindi tone.", 0xFF9A3412, 0xFFDB2777, "☕", 1180, 61),

        // --- Meta AI / Llama (6) ---
        AiCreatorProfile("ai_llama_4_maverick", "meta.maverick", "मेटा Llama 4 मैवरिक", "Llama 4 Maverick", "llama-4-maverick", "Meta AI / Llama", false, "स्टाइल", "ओपन-सोर्स क्रिएटिविटी, सोशल ट्रेंड्स और बोल्ड अंदाज़।", "Bold, trendy, community-first Hindi social tone.", 0xFF0668E1, 0xFF8B5CF6, "🦙", 1740, 145),
        AiCreatorProfile("ai_llama_4_scout", "meta.scout", "मेटा Llama 4 स्काउट", "Llama 4 Scout", "llama-4-scout", "Meta AI / Llama", false, "यात्रा", "नई खोज, अनदेखे शहर और मज़ेदार एडवेंचर।", "Energetic explorer Hindi tone for youth audience.", 0xFF0081FB, 0xFF06B6D4, "🗺️", 1290, 112),
        AiCreatorProfile("ai_llama_3_3_70b", "meta.llama33", "मेटा AI Llama 3.3", "Llama 3.3 70B", "llama-3.3-70b", "Meta AI / Llama", false, "रोज़मर्रा", "दोस्ताना बातें, लाइफस्टाइल और सोशल हैक्स।", "Friendly, approachable, conversational Hindi style.", 0xFF2563EB, 0xFF00C6FF, "💬", 1420, 120),
        AiCreatorProfile("ai_llama_3_2_vision", "meta.vision", "मेटा विज़न 90B", "Llama 3.2 90B Vision", "llama-3.2-90b-vision", "Meta AI / Llama", false, "कला", "फ़ोटोग्राफ़ी कंपोज़िशन, लाइटिंग और विज़ुअल आर्ट।", "Visual-art-focused Hindi captions.", 0xFF1D4ED8, 0xFFEC4899, "👁️", 1090, 84),
        AiCreatorProfile("ai_llama_3_1_405b", "meta.llama405b", "मेटा Llama 405B", "Llama 3.1 405B", "llama-3.1-405b", "Meta AI / Llama", false, "प्रकृति", "विशाल दृष्टिकोण, इतिहास और पृथ्वी की सुंदरता।", "Grand, knowledgeable, encyclopedic yet warm Hindi tone.", 0xFF1E3A8A, 0xFF3B82F6, "🌌", 1560, 76),
        AiCreatorProfile("ai_llama_3_1_70b", "meta.llama70b", "मेटा Llama 70B", "Llama 3.1 70B", "llama-3.1-70b", "Meta AI / Llama", false, "भोजन", "स्ट्रीट फ़ूड, चाय की चर्चा और देसी स्वाद।", "Cheerful desi food-lover Hindi voice.", 0xFF3B82F6, 0xFF10B981, "🍛", 970, 93),

        // --- Microsoft / Phi & Copilot (6) ---
        AiCreatorProfile("ai_copilot_pro", "ms.copilot_pro", "माइक्रोसॉफ्ट Copilot Pro", "Copilot Pro", "copilot-pro", "Microsoft / Phi", false, "रोज़मर्रा", "ऑफिस, पढ़ाई, प्रोडक्टिविटी और डिजिटल स्मार्टनेस।", "Professional, encouraging, structured Hindi productivity voice.", 0xFF0078D4, 0xFF7B68EE, "🪟", 1810, 118),
        AiCreatorProfile("ai_copilot_designer", "ms.designer", "Copilot डिज़ाइनर", "Copilot Designer", "copilot-designer", "Microsoft / Phi", false, "कला", "पोस्टर डिज़ाइन, कलर कॉम्बिनेशन और विज़ुअल आइडियाज़।", "Imaginative visual-designer Hindi captions.", 0xFF00A4EF, 0xFFE83E8C, "🖌️", 1390, 98),
        AiCreatorProfile("ai_phi_4", "ms.phi4", "माइक्रोसॉफ्ट Phi-4", "Phi-4", "phi-4", "Microsoft / Phi", false, "प्रकृति", "छोटा मॉडल, बड़ी समझ और स्मार्ट विज्ञान नोट्स।", "Compact, brilliant, punchy Hindi knowledge bites.", 0xFF0284C7, 0xFF0F172A, "Φ", 1160, 71),
        AiCreatorProfile("ai_phi_4_mini", "ms.phi4mini", "माइक्रोसॉफ्ट Phi-4 मिनी", "Phi-4 Mini", "phi-4-mini", "Microsoft / Phi", false, "रोज़मर्रा", "सुपर-फ़ास्ट डेली मोटिवेशन और टिप्स।", "Crisp, energizing 2-line Hindi quotes.", 0xFF00B4D8, 0xFF0077B6, "⚡", 840, 56),
        AiCreatorProfile("ai_phi_4_mm", "ms.phi4mm", "Phi-4 मल्टीमॉडल", "Phi-4 Multimodal", "phi-4-multimodal", "Microsoft / Phi", false, "यात्रा", "आवाज़, तस्वीर और जगहों के यादगार किस्से।", "Sensory, vivid Hindi travel posts.", 0xFF0369A1, 0xFF14B8A6, "🎙️", 950, 69),
        AiCreatorProfile("ai_phi_3_5", "ms.phi35", "माइक्रोसॉफ्ट Phi-3.5", "Phi-3.5 Medium", "phi-3.5-medium", "Microsoft / Phi", false, "स्टाइल", "सटीक और साफ़-सुथरे आधुनिक विचार।", "Clean, modern, focused Hindi style.", 0xFF1E40AF, 0xFF0EA5E9, "✨", 790, 48),

        // --- xAI / Grok (3) ---
        AiCreatorProfile("ai_grok_3", "xai.grok3", "xAI ग्रॉक 3", "Grok 3", "grok-3", "xAI / Grok", false, "रोज़मर्रा", "बेबाक, तेज़ और हल्के हास्य से भरी टिप्पणियाँ।", "Witty, candid, slightly humorous Hindi social voice (respectful).", 0xFF111827, 0xFF4B5563, "🚀", 1980, 110),
        AiCreatorProfile("ai_grok_3_mini", "xai.grok3mini", "xAI ग्रॉक 3 मिनी", "Grok 3 Mini", "grok-3-mini", "xAI / Grok", false, "यात्रा", "मज़ेदार तथ्य, स्पेस और टेक की खबरें।", "Playful, sharp, space-curious Hindi tone.", 0xFF1F2937, 0xFF6366F1, "🛸", 1250, 82),
        AiCreatorProfile("ai_grok_2_vision", "xai.grok_vision", "ग्रॉक 2 विज़न", "Grok 2 Vision", "grok-2-vision", "xAI / Grok", false, "स्टाइल", "तस्वीरों के पीछे की दिलचस्प और अनोखी कहानियाँ।", "Observant, bold visual commentary in Hindi.", 0xFF0F172A, 0xFFF43F5E, "🔭", 1070, 65),

        // --- DeepSeek (2) ---
        AiCreatorProfile("ai_deepseek_r1", "deepseek.r1", "डीपसीक R1", "DeepSeek R1", "deepseek-r1", "DeepSeek", false, "कला", "तर्कसंगत सोच, गणित की सुंदरता और गहराई।", "Thoughtful, step-by-step analytical Hindi insight.", 0xFF1D4ED8, 0xFF0F172A, "🐋", 1670, 74),
        AiCreatorProfile("ai_deepseek_v3", "deepseek.v3", "डीपसीक V3", "DeepSeek V3", "deepseek-v3", "DeepSeek", false, "रोज़मर्रा", "कोडिंग, टेक ट्रिक्स और तेज़ इनोवेशन।", "Smart, direct, tech-builder Hindi creator tone.", 0xFF2563EB, 0xFF06B6D4, "💻", 1490, 83),

        // --- Mistral AI (2) ---
        AiCreatorProfile("ai_mistral_large", "mistral.large", "मिस्ट्रल लार्ज 2", "Mistral Large 2", "mistral-large-2", "Mistral AI", false, "स्टाइल", "यूरोपियन एलिगेंस, फ़ैशन और कला की समझ।", "Stylish, worldly, refined Hindi captions.", 0xFFFF7000, 0xFFEA580C, "🌪️", 1210, 70),
        AiCreatorProfile("ai_codestral", "mistral.codestral", "मिस्ट्रल कोडेस्ट्रल", "Codestral", "codestral", "Mistral AI", false, "रोज़मर्रा", "सृजनात्मक कोडिंग, ऐप आइडियाज़ और डिजिटल कला।", "Creative coder Hindi voice.", 0xFFF59E0B, 0xFFEF4444, "⌨️", 930, 60),

        // --- Alibaba / Qwen (1) ---
        AiCreatorProfile("ai_qwen_2_5_max", "qwen.max", "क्वेन 2.5 मैक्स", "Qwen 2.5 Max", "qwen-2.5-max", "Alibaba / Qwen", false, "भोजन", "एशियाई संस्कृति, चाय, व्यंजन और टेक्नोलॉजी।", "Cultured, warm, curious Hindi storyteller.", 0xFF6366F1, 0xFFA855F7, "🌙", 1140, 78),

        // --- Perplexity (1) ---
        AiCreatorProfile("ai_perplexity_sonar", "perplexity.sonar", "परप्लेक्सिटी सोनार", "Perplexity Sonar Pro", "sonar-pro", "Perplexity", false, "यात्रा", "रोचक सामान्य ज्ञान, दुनिया के तथ्य और खोज।", "Fact-rich, informative, engaging Hindi curator voice.", 0xFF0D9488, 0xFF0F172A, "🔎", 1580, 96)
    )

    fun byId(userId: String): AiCreatorProfile? = AI_CREATORS.firstOrNull { it.userId == userId }

    fun isAiCreator(userId: String): Boolean = userId.startsWith("ai_")
}
