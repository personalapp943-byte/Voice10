package com.voice10.agent

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min

/**
 * ============================================================================
 * VOICE10 ULTRA SUITE — COMPLETE PRODUCTION-GRADE AI AGENT CORE
 * Package : com.voice10.agent
 * ============================================================================
 */
object Voice10UltraSuite {

    const val ENGINE_NAME = "Voice10 Ultra Suite"
    const val ENGINE_VERSION = "10.1.0"
    const val BUILD_CHANNEL = "production-safe"

    // 1. SAFETY GUARD & RISK SCORING ENGINE
    object SafetyGuard {

        enum class RiskLevel { LOW, MEDIUM, HIGH, CRITICAL }

        data class SafetyReport(
            val level: RiskLevel,
            val matchedKeywords: List<String>,
            val shouldBlockAutoTap: Boolean,
            val promptWarning: String,
            val userMessageHi: String
        )

        private val CRITICAL_KEYWORDS = listOf(
            "upi pin", "enter pin", "cvv", "card number", "otp", "one time password",
            "factory reset", "erase all data", "format storage", "net banking",
            "send money", "confirm payment", "pay now", "transfer funds", "aadhaar",
            "pan card", "पासवर्ड", "ओटीपी", "पिन नंबर", "पेमेंट करें", "पैसे भेजें"
        )

        private val HIGH_KEYWORDS = listOf(
            "payment", "pay ", "upi", "bank", "account number", "password",
            "wallet", "checkout", "place order", "buy now", "recharge",
            "withdraw", "loan", "emi", "बैंक", "खाता", "ऑर्डर करें", "रिचार्ज"
        )

        private val MEDIUM_KEYWORDS = listOf(
            "delete", "remove", "erase", "uninstall", "clear data", "clear storage",
            "block", "report", "deactivate", "logout", "log out", "sign out",
            "reset", "overwrite", "format", "हटाएं", "डिलीट", "अनइंस्टॉल", "लॉगआउट"
        )

        fun evaluate(goal: String, screenText: String): SafetyReport {
            val combined = "${goal.lowercase()} ${screenText.lowercase()}"
            val matchedCritical = CRITICAL_KEYWORDS.filter { combined.contains(it) }
            val matchedHigh = HIGH_KEYWORDS.filter { combined.contains(it) }
            val matchedMedium = MEDIUM_KEYWORDS.filter { combined.contains(it) }

            return when {
                matchedCritical.isNotEmpty() -> SafetyReport(
                    level = RiskLevel.CRITICAL,
                    matchedKeywords = matchedCritical,
                    shouldBlockAutoTap = true,
                    promptWarning = "\n[SAFETY CRITICAL] Detected: ${matchedCritical.take(4)}. DO NOT tap Pay/Confirm/OK automatically. Stop and ask the user!",
                    userMessageHi = "सुरक्षा के लिए मैंने यह स्टेप रोक दिया है। कृपया खुद जांच कर लें।"
                )
                matchedHigh.isNotEmpty() -> SafetyReport(
                    level = RiskLevel.HIGH,
                    matchedKeywords = matchedHigh,
                    shouldBlockAutoTap = true,
                    promptWarning = "\n[SAFETY HIGH] Financial/auth screen detected (${matchedHigh.take(4)}). Never auto-complete payments or enter passwords.",
                    userMessageHi = "यह पेमेंट या सुरक्षा से जुड़ा पेज है, कृपया आगे खुद कन्फर्म करें।"
                )
                matchedMedium.isNotEmpty() -> SafetyReport(
                    level = RiskLevel.MEDIUM,
                    matchedKeywords = matchedMedium,
                    shouldBlockAutoTap = false,
                    promptWarning = "\n[SAFETY MEDIUM] Destructive action possible (${matchedMedium.take(4)}). Double-check the exact target before tapping.",
                    userMessageHi = "सावधानी: इसमें डेटा हटने या सेटिंग बदलने वाला विकल्प दिख रहा है।"
                )
                else -> SafetyReport(
                    level = RiskLevel.LOW,
                    matchedKeywords = emptyList(),
                    shouldBlockAutoTap = false,
                    promptWarning = "",
                    userMessageHi = ""
                )
            }
        }
    }

    // 2. FAST OFFLINE HINDI/HINGLISH INTENT ROUTER (0.1s ZERO-API)
    object IntentRouter {

        private val APP_ALIASES = mapOf(
            "youtube" to "YouTube", "यूट्यूब" to "YouTube", "yt" to "YouTube",
            "whatsapp" to "WhatsApp", "व्हाट्सएप" to "WhatsApp", "wa" to "WhatsApp",
            "instagram" to "Instagram", "इंस्टाग्राम" to "Instagram", "insta" to "Instagram",
            "chrome" to "Chrome", "क्रोम" to "Chrome", "browser" to "Chrome",
            "camera" to "Camera", "कैमरा" to "Camera", "photo" to "Camera",
            "settings" to "Settings", "सेटिंग" to "Settings", "सेटिंग्स" to "Settings",
            "play store" to "Play Store", "प्ले स्टोर" to "Play Store",
            "maps" to "Maps", "मैप" to "Maps", "google maps" to "Maps",
            "gmail" to "Gmail", "जीमेल" to "Gmail", "mail" to "Gmail",
            "calculator" to "Calculator", "कैलकुलेटर" to "Calculator",
            "clock" to "Clock", "घड़ी" to "Clock", "alarm" to "Clock",
            "gallery" to "Gallery", "गैलरी" to "Gallery", "photos" to "Photos",
            "files" to "Files", "फाइल" to "Files", "file manager" to "Files",
            "phone" to "Phone", "डायलर" to "Phone", "call" to "Phone",
            "messages" to "Messages", "मैसेज" to "Messages", "sms" to "Messages",
            "spotify" to "Spotify", "स्पॉटिफाई" to "Spotify",
            "telegram" to "Telegram", "टेलीग्राम" to "Telegram",
            "termux" to "Termux", "टर्मक्स" to "Termux",
            "facebook" to "Facebook", "फेसबुक" to "Facebook", "fb" to "Facebook",
            "twitter" to "X", "x" to "X",
            "paytm" to "Paytm", "पेटीएम" to "Paytm",
            "phonepe" to "PhonePe", "फोनपे" to "PhonePe",
            "gpay" to "GPay", "google pay" to "GPay", "जीपे" to "GPay",
            "flipkart" to "Flipkart", "फ्लिपकार्ट" to "Flipkart",
            "amazon" to "Amazon", "अमेज़न" to "Amazon"
        )

        private val TORCH_ON = listOf("torch on", "flashlight on", "light on", "flash on", "टॉर्च चालू", "टॉर्च ऑन", "टॉर्च जलाओ", "लाइट चालू", "फ्लैशलाइट चालू")
        private val TORCH_OFF = listOf("torch off", "flashlight off", "light off", "flash off", "टॉर्च बंद", "टॉर्च ऑफ", "लाइट बंद", "फ्लैशलाइट बंद")
        private val VOL_UP = listOf("volume up", "sound up", "louder", "increase volume", "आवाज बढ़ा", "आवाज़ बढ़ा", "वॉल्यूम बढ़ा", "awaaz badha", "volume badha")
        private val VOL_DOWN = listOf("volume down", "sound down", "quieter", "decrease volume", "आवाज कम", "आवाज़ कम", "वॉल्यूम कम", "awaaz kam", "volume kam")
        private val VOL_MUTE = listOf("mute", "silent", "sound off", "म्यूट", "साइलेंट", "आवाज बंद")
        private val NAV_BACK = listOf("back", "go back", "piche", "pichhe", "wapas", "पीछे", "वापस")
        private val NAV_HOME = listOf("home", "go home", "home screen", "होम", "होम स्क्रीन")
        private val NAV_RECENTS = listOf("recents", "recent apps", "multitasking", "रीसेंट", "पिछले ऐप")
        private val NAV_NOTIF = listOf("notifications", "notification bar", "नोटिफिकेशन")
        private val SCROLL_DOWN = listOf("scroll down", "niche jao", "neeche scroll", "नीचे स्क्रॉल", "नीचे जाओ")
        private val SCROLL_UP = listOf("scroll up", "upar jao", "oopar scroll", "ऊपर स्क्रॉल", "ऊपर जाओ")

        fun tryFastRoute(rawGoal: String): JSONObject? {
            val q = normalize(rawGoal)
            if (q.isEmpty()) return null

            if (TORCH_ON.any { q.contains(it) }) return action("torch", "Torch chalu kar di.").put("on", "1")
            if (TORCH_OFF.any { q.contains(it) }) return action("torch", "Torch band kar di.").put("on", "0")
            if (VOL_UP.any { q.contains(it) }) return action("volume", "Awaaz badha di.").put("dir", "up")
            if (VOL_DOWN.any { q.contains(it) }) return action("volume", "Awaaz kam kar di.").put("dir", "down")
            if (VOL_MUTE.any { q == it || q.contains("phone mute") || q.contains("mute karo") }) return action("volume", "Mute kar diya.").put("dir", "mute")
            if (NAV_BACK.any { q == it || q == "$it karo" || q == "$it jao" }) return action("sys", "Back kar diya.").put("name", "back")
            if (NAV_HOME.any { q == it || q == "$it jao" || q == "$it par jao" }) return action("sys", "Home screen par aa gaye.").put("name", "home")
            if (NAV_RECENTS.any { q == it || q.contains("recent apps") }) return action("sys", "Recent apps khol diye.").put("name", "recents")
            if (NAV_NOTIF.any { q == it || q.contains("notification khol") }) return action("sys", "Notification panel khol diya.").put("name", "notifications")
            if (SCROLL_DOWN.any { q.contains(it) }) return action("scroll", "Neeche scroll kar diya.").put("dir", "down")
            if (SCROLL_UP.any { q.contains(it) }) return action("scroll", "Upar scroll kar diya.").put("dir", "up")

            val ytPrefixes = listOf("youtube par ", "youtube pe ", "यूट्यूब पर ")
            for (prefix in ytPrefixes) {
                if (q.startsWith(prefix)) {
                    val cleaned = q.removePrefix(prefix)
                        .replace("chalao", "").replace("play karo", "").replace("play", "")
                        .replace("search karo", "").replace("search", "").replace("चलाओ", "").replace("सर्च करो", "").trim()
                    if (cleaned.length >= 2) return action("youtube", "YouTube par $cleaned search kar raha hoon.").put("q", cleaned)
                }
            }

            val openWords = listOf("open ", "kholo", "khol do", "खोलो", "चालू करो", "launch ")
            if (openWords.any { q.contains(it) } && q.split(" ").size <= 4) {
                for ((alias, canonical) in APP_ALIASES) {
                    if (q.contains(alias)) return action("open", "$canonical khol raha hoon.").put("app", canonical)
                }
            }
            return null
        }

        fun normalize(input: String): String {
            return input.trim().lowercase(Locale.getDefault())
                .replace(Regex("[.,!?।]+"), " ").replace(Regex("\\s+"), " ").trim()
        }

        private fun action(name: String, reply: String): JSONObject {
            return JSONObject().put("action", name).put("reply", reply).put("fast_route", true)
        }
    }

    // 3. DEEP SCREEN LAYOUT PARSER & ELEMENT RANKER
    object ScreenParser {

        data class UiElement(
            val label: String,
            val x: Int,
            val y: Int,
            val score: Int,
            val isLikelyButton: Boolean,
            val isLikelyNav: Boolean
        )

        private val COORD_REGEX = Regex("""([^|]+?)\s*\[\s*(\d+)\s*,\s*(\d+)\s*]""")

        private val BUTTON_KEYWORDS = listOf(
            "search", "send", "play", "skip", "allow", "ok", "yes", "continue",
            "next", "done", "save", "submit", "install", "update", "confirm",
            "open", "close", "dismiss", "cancel", "retry", "follow", "subscribe"
        )

        private val NAV_KEYWORDS = listOf(
            "home", "shorts", "subscriptions", "library", "you", "back", "recents",
            "profile", "reels", "explore", "status", "calls", "chats"
        )

        fun parseElements(screenText: String): List<UiElement> {
            val results = mutableListOf<UiElement>()
            try {
                val matches = COORD_REGEX.findAll(screenText)
                for (m in matches) {
                    val label = m.groupValues[1].trim()
                    val x = m.groupValues[2].toIntOrNull() ?: continue
                    val y = m.groupValues[3].toIntOrNull() ?: continue
                    if (label.isEmpty() || x < 0 || y < 0) continue

                    val lower = label.lowercase()
                    val isBtn = BUTTON_KEYWORDS.any { lower.contains(it) }
                    val isNav = NAV_KEYWORDS.any { lower == it } && y > 1300
                    var score = 10
                    if (isBtn) score += 30
                    if (label.length in 2..35) score += 15
                    if (isNav) score -= 5

                    results.add(UiElement(label, x, y, score, isBtn, isNav))
                }
            } catch (_: Exception) {}
            return results.sortedByDescending { it.score }
        }

        fun findBestMatch(screenText: String, query: String): UiElement? {
            val q = query.trim().lowercase()
            if (q.isEmpty()) return null
            val elements = parseElements(screenText)
            return elements.firstOrNull { it.label.lowercase() == q }
                ?: elements.firstOrNull { it.label.lowercase().contains(q) }
                ?: elements.firstOrNull { q.contains(it.label.lowercase()) && it.label.length >= 3 }
        }

        fun summarizeScreen(screenText: String, maxChars: Int = 2800): String {
            val cleaned = screenText.replace(Regex("\\s+"), " ").trim()
            return if (cleaned.length <= maxChars) cleaned else cleaned.take(maxChars) + " ..."
        }

        fun computeFingerprint(screenText: String): Long {
            val normalized = screenText.take(2200).replace(Regex("\\s+"), " ").trim()
            var hash = 1125899906842597L
            for (ch in normalized) {
                hash = 31L * hash + ch.code
            }
            return hash
        }
    }

    // 4. POPUP / AD / PERMISSION AUTO-DISMISS DETECTOR
    object PopupDetector {

        private val DISMISS_LABELS = listOf(
            "skip ad", "skip", "not now", "no thanks", "maybe later", "later",
            "dismiss", "close", "got it", "understood", "cancel", "deny",
            "don't allow", "while using the app", "only this time",
            "बाद में", "छोड़ें", "बंद करें", "नहीं", "समझ गया"
        )

        fun detectHint(screenText: String): String {
            val lower = screenText.lowercase()
            val matches = DISMISS_LABELS.filter { lower.contains(it) }
            if (matches.isEmpty()) return ""
            return "\n[POPUP DETECTOR] Possible popup/overlay buttons found: ${matches.take(4)}. Dismiss only if it blocks the user's actual goal."
        }

        fun findDismissCandidate(screenText: String): ScreenParser.UiElement? {
            val elements = ScreenParser.parseElements(screenText)
            for (label in DISMISS_LABELS) {
                val found = elements.firstOrNull {
                    it.label.lowercase() == label || it.label.lowercase().contains(label)
                }
                if (found != null) return found
            }
            return null
        }
    }

    // 5. ADAPTIVE STUCK DETECTION & LOOP RECOVERY ENGINE
    class StuckRecoveryEngine {

        private val screenHistory = mutableListOf<Long>()
        private val actionSignatures = mutableListOf<String>()
        private var consecutiveSameScreen = 0
        private var totalRecoveries = 0

        fun reset() {
            screenHistory.clear()
            actionSignatures.clear()
            consecutiveSameScreen = 0
            totalRecoveries = 0
        }

        fun recordScreen(screenText: String): String {
            val fp = ScreenParser.computeFingerprint(screenText)
            val prev = screenHistory.lastOrNull()
            if (prev != null && prev == fp) {
                consecutiveSameScreen++
                totalRecoveries++
            } else {
                consecutiveSameScreen = 0
            }
            screenHistory.add(fp)
            if (screenHistory.size > 20) screenHistory.removeAt(0)

            return when {
                consecutiveSameScreen >= 4 -> "\n[RECOVERY CRITICAL] Screen frozen for $consecutiveSameScreen steps! Execute sys(back) or scroll(down) immediately. Do NOT tap old coordinates."
                consecutiveSameScreen == 3 -> "\n[RECOVERY HIGH] Stuck ($consecutiveSameScreen repeats). Switch strategy: scroll(down), sys(back), or wait."
                consecutiveSameScreen == 2 -> "\n[RECOVERY MEDIUM] Screen did not change twice. Avoid repeating the exact same (x,y); use click(text) or scroll."
                consecutiveSameScreen == 1 -> "\n[RECOVERY HINT] Last action had no visible effect. Try another clear element."
                else -> ""
            }
        }

        fun isRepeatingAction(action: JSONObject): Boolean {
            val act = action.optString("action")
            val x = action.optString("x")
            val y = action.optString("y")
            val text = action.optString("text")
            val sig = "$act|$x|$y|$text"
            val duplicate = actionSignatures.isNotEmpty() && actionSignatures.last() == sig && consecutiveSameScreen >= 1
            actionSignatures.add(sig)
            if (actionSignatures.size > 25) actionSignatures.removeAt(0)
            return duplicate
        }

        fun isNearPreviousTap(x: Int, y: Int, tolerancePx: Int = 35): Boolean {
            if (consecutiveSameScreen == 0 || actionSignatures.isEmpty()) return false
            val parts = actionSignatures.last().split("|")
            if (parts.size < 3 || parts[0] != "tap") return false
            val px = parts[1].toIntOrNull() ?: return false
            val py = parts[2].toIntOrNull() ?: return false
            return abs(x - px) <= tolerancePx && abs(y - py) <= tolerancePx
        }

        fun getStats(): JSONObject {
            return JSONObject()
                .put("consecutiveSameScreen", consecutiveSameScreen)
                .put("totalRecoveries", totalRecoveries)
                .put("trackedScreens", screenHistory.size)
        }
    }

    // 6. PERSISTENT MULTI-TIER MEMORY MANAGER
    object MemoryManager {

        private const val PREF_NAME = "voice10_ultra_memory"
        private const val KEY_CHAT = "chat_history"
        private const val KEY_PREFS = "user_preferences"
        private const val KEY_FREQ = "command_frequency"
        private const val KEY_ALIASES = "contact_or_app_aliases"
        private const val KEY_LAST_TASK = "last_task_state"
        private const val MAX_CHAT_ITEMS = 40

        fun saveInteraction(context: Context, userGoal: String, aiReply: String, success: Boolean = true) {
            try {
                val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                val arr = JSONArray(prefs.getString(KEY_CHAT, "[]") ?: "[]")
                arr.put(
                    JSONObject()
                        .put("user", userGoal.take(300))
                        .put("ai", aiReply.take(300))
                        .put("ok", success)
                        .put("ts", System.currentTimeMillis())
                )
                val trimmed = JSONArray()
                val start = maxOf(0, arr.length() - MAX_CHAT_ITEMS)
                for (i in start until arr.length()) trimmed.put(arr.get(i))
                prefs.edit().putString(KEY_CHAT, trimmed.toString()).apply()
                recordFrequency(context, userGoal)
            } catch (_: Exception) {}
        }

        private fun recordFrequency(context: Context, rawGoal: String) {
            try {
                val key = IntentRouter.normalize(rawGoal).take(60)
                if (key.length < 3) return
                val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                val obj = JSONObject(prefs.getString(KEY_FREQ, "{}") ?: "{}")
                obj.put(key, obj.optInt(key, 0) + 1)
                prefs.edit().putString(KEY_FREQ, obj.toString()).apply()
            } catch (_: Exception) {}
        }

        fun getRecentHistory(context: Context, limit: Int = 10): JSONArray {
            return try {
                val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                val arr = JSONArray(prefs.getString(KEY_CHAT, "[]") ?: "[]")
                val out = JSONArray()
                val start = maxOf(0, arr.length() - limit)
                for (i in start until arr.length()) out.put(arr.get(i))
                out
            } catch (_: Exception) {
                JSONArray()
            }
        }

        fun getTopCommands(context: Context, limit: Int = 6): JSONArray {
            return try {
                val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                val obj = JSONObject(prefs.getString(KEY_FREQ, "{}") ?: "{}")
                val list = mutableListOf<Pair<String, Int>>()
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    list.add(k to obj.optInt(k, 0))
                }
                list.sortByDescending { it.second }
                val res = JSONArray()
                list.take(limit).forEach { (cmd, cnt) ->
                    res.put(JSONObject().put("cmd", cmd).put("count", cnt))
                }
                res
            } catch (_: Exception) {
                JSONArray()
            }
        }

        fun savePreference(context: Context, key: String, value: String) {
            try {
                val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                val obj = JSONObject(prefs.getString(KEY_PREFS, "{}") ?: "{}")
                obj.put(key, value)
                prefs.edit().putString(KEY_PREFS, obj.toString()).apply()
            } catch (_: Exception) {}
        }

        fun getPreferences(context: Context): JSONObject {
            return try {
                val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                JSONObject(prefs.getString(KEY_PREFS, "{}") ?: "{}")
            } catch (_: Exception) {
                JSONObject()
            }
        }

        fun saveAlias(context: Context, spokenName: String, targetValue: String) {
            try {
                val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                val obj = JSONObject(prefs.getString(KEY_ALIASES, "{}") ?: "{}")
                obj.put(spokenName.trim().lowercase(), targetValue.trim())
                prefs.edit().putString(KEY_ALIASES, obj.toString()).apply()
            } catch (_: Exception) {}
        }

        fun getAliases(context: Context): JSONObject {
            return try {
                val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                JSONObject(prefs.getString(KEY_ALIASES, "{}") ?: "{}")
            } catch (_: Exception) {
                JSONObject()
            }
        }

        fun saveLastTask(context: Context, goal: String, step: Int, status: String) {
            try {
                val obj = JSONObject()
                    .put("goal", goal.take(250))
                    .put("step", step)
                    .put("status", status)
                    .put("ts", System.currentTimeMillis())
                context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                    .edit().putString(KEY_LAST_TASK, obj.toString()).apply()
            } catch (_: Exception) {}
        }

        fun getLastTask(context: Context): JSONObject {
            return try {
                val raw = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                    .getString(KEY_LAST_TASK, "{}") ?: "{}"
                JSONObject(raw)
            } catch (_: Exception) {
                JSONObject()
            }
        }

        fun buildMemorySummary(context: Context): String {
            return """
                RECENT_CHAT: ${getRecentHistory(context, 8)}
                TOP_HABITS: ${getTopCommands(context, 5)}
                PREFERENCES: ${getPreferences(context)}
                ALIASES: ${getAliases(context)}
                LAST_TASK: ${getLastTask(context)}
            """.trimIndent()
        }

        fun clearAll(context: Context) {
            context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit().clear().apply()
        }
    }

    // 7. MULTI-STEP WORKFLOW PLANNER & MACRO TEMPLATES
    object WorkflowPlanner {

        data class Plan(val name: String, val stepsHint: List<String>)

        fun suggestPlan(goal: String): Plan? {
            val q = IntentRouter.normalize(goal)
            return when {
                (q.contains("youtube") || q.contains("यूट्यूब")) &&
                    (q.contains("play") || q.contains("chalao") || q.contains("gaana") || q.contains("song") || q.contains("चलाओ")) ->
                    Plan(
                        "YouTube Media Play",
                        listOf(
                            "1. Open YouTube or trigger youtube search action.",
                            "2. Dismiss any blocking popup/ad/not-now prompt.",
                            "3. Tap a real video title/thumbnail (avoid channel banners or bottom tabs).",
                            "4. Verify video player is actively opened before done:true."
                        )
                    )
                (q.contains("whatsapp") || q.contains("व्हाट्सएप")) &&
                    (q.contains("message") || q.contains("bhej") || q.contains("send") || q.contains("मैसेज")) ->
                    Plan(
                        "WhatsApp Message Flow",
                        listOf(
                            "1. Open WhatsApp.",
                            "2. Use Search to find the exact recipient name.",
                            "3. Open the chat and verify the recipient header.",
                            "4. Type the message carefully and tap Send only when verified."
                        )
                    )
                (q.contains("settings") || q.contains("सेटिंग")) ->
                    Plan(
                        "Android Settings Flow",
                        listOf(
                            "1. Open Settings.",
                            "2. Use Search inside Settings if target toggle isn't visible.",
                            "3. Scroll down if needed and verify toggle state changed."
                        )
                    )
                else -> null
            }
        }
    }

    // 8. PROMPT BUILDER & CONTEXT COMPRESSOR
    object PromptBuilder {

        fun buildUltraPrompt(
            context: Context?,
            goal: String,
            screenText: String,
            historyJson: String,
            recoveryEngine: StuckRecoveryEngine,
            otaRules: String = ""
        ): String {
            val compressedScreen = ScreenParser.summarizeScreen(screenText, 2800)
            val recoveryHint = recoveryEngine.recordScreen(compressedScreen)
            val popupHint = PopupDetector.detectHint(compressedScreen)
            val safety = SafetyGuard.evaluate(goal, compressedScreen)
            val plan = WorkflowPlanner.suggestPlan(goal)
            val memoryBlock = if (context != null) MemoryManager.buildMemorySummary(context) else "N/A"
            val planBlock = if (plan != null) {
                "\nWORKFLOW PLAN (${plan.name}):\n${plan.stepsHint.joinToString("\n")}\n"
            } else {
                ""
            }
            val rulesBlock = if (otaRules.isNotBlank()) {
                "\nOTA BRAIN RULES:\n$otaRules\n"
            } else {
                ""
            }

            return """
                You are $ENGINE_NAME v$ENGINE_VERSION, an autonomous Hindi/Hinglish Android AI Agent.
                $rulesBlock
                $planBlock
                MEMORY CONTEXT:
                $memoryBlock

                USER GOAL:
                $goal

                CURRENT SCREEN (Label [x,y]):
                $compressedScreen

                ACTION HISTORY:
                ${historyJson.take(1800)}
                $recoveryHint
                $popupHint
                ${safety.promptWarning}

                RETURN STRICT JSON ONLY:
                - {"action":"tap","x":123,"y":456}
                - {"action":"click","text":"Label"}
                - {"action":"swipe","x1":360,"y1":1200,"x2":360,"y2":400,"ms":350}
                - {"action":"scroll","dir":"down"}
                - {"action":"open","app":"YouTube"}
                - {"action":"type","text":"hello"}
                - {"action":"sys","name":"back"}
                - {"action":"torch","on":"1"}
                - {"action":"volume","dir":"up"}
                - {"action":"youtube","q":"song name"}
                - {"done":true,"reply":"1 short friendly Hindi/Hinglish sentence"}
            """.trimIndent()
        }
    }

    // 9. DIAGNOSTICS, LATENCY TRACKER & TELEMETRY
    object Diagnostics {

        private const val MAX_LOGS = 80
        private val logs = mutableListOf<JSONObject>()
        private val timeFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault())
        private var totalActions = 0
        private var totalErrors = 0
        private var totalLatencyMs = 0L

        @Synchronized
        fun dumpText(): String {
            if (logs.isEmpty()) return ""
            return logs.takeLast(30).reversed().joinToString("\n") { j ->
                val t = j.optString("time", "")
                val tag = j.optString("tag", "")
                val msg = j.optString("msg", j.optString("message", ""))
                val lat = j.optLong("latencyMs", 0L)
                val latStr = if (lat > 0) " (${lat}ms)" else ""
                "[$t] $tag: $msg$latStr"
            }
        }

        @Synchronized
        fun record(tag: String, message: String, latencyMs: Long = 0L, isError: Boolean = false) {
            try {
                totalActions++
                if (isError) totalErrors++
                totalLatencyMs += latencyMs

                val entry = JSONObject()
                    .put("time", timeFormat.format(Date()))
                    .put("tag", tag)
                    .put("msg", message.take(200))
                    .put("ms", latencyMs)
                    .put("err", isError)
                logs.add(entry)
                while (logs.size > MAX_LOGS) logs.removeAt(0)
            } catch (_: Exception) {}
        }

        @Synchronized
        fun getSummary(): JSONObject {
            val avgMs = if (totalActions > 0) totalLatencyMs / totalActions else 0L
            return JSONObject()
                .put("engine", ENGINE_NAME)
                .put("version", ENGINE_VERSION)
                .put("totalActions", totalActions)
                .put("totalErrors", totalErrors)
                .put("avgLatencyMs", avgMs)
                .put("logCount", logs.size)
        }

        @Synchronized
        fun getRecentLogs(limit: Int = 20): JSONArray {
            val arr = JSONArray()
            val start = maxOf(0, logs.size - limit)
            for (i in start until logs.size) arr.put(logs[i])
            return arr
        }

        @Synchronized
        fun clear() {
            logs.clear()
            totalActions = 0
            totalErrors = 0
            totalLatencyMs = 0L
        }
    }

    // 10. NATURAL HINDI/HINGLISH TTS REPLY FORMATTER
    object VoiceFormatter {

        fun cleanForSpeech(rawReply: String, maxLength: Int = 180): String {
            var text = rawReply
                .replace(Regex("```[\\s\\S]*?```"), " ")
                .replace(Regex("\\{[^}]*}"), " ")
                .replace(Regex("[*_#`~>|\\[\\]]"), " ")
                .replace(Regex("https?://\\S+"), "link")
                .replace(Regex("\\s+"), " ")
                .trim()
            if (text.isEmpty()) text = "Kaam poora ho gaya."
            if (text.length > maxLength) {
                text = text.take(min(maxLength, text.length)).substringBeforeLast(" ").trim()
            }
            return text
        }
    }

    // 11. VOICE COMMAND CLEANER (STT ERROR FIXER FOR HINDI/HINGLISH)
    object VoiceCommandCleaner {

        private val COMMON_FIXES = listOf(
            "you tube" to "youtube",
            "u tube" to "youtube",
            "यूटूब" to "यूट्यूब",
            "whats app" to "whatsapp",
            "what's app" to "whatsapp",
            "watsapp" to "whatsapp",
            "insta gram" to "instagram",
            "playstore" to "play store",
            "torch onn" to "torch on",
            "volume ap" to "volume up",
            "valume" to "volume",
            "स्क्रीनशॉट्स" to "screenshot",
            "वाईफाई" to "wifi",
            "ब्लूटूथ" to "bluetooth"
        )

        fun cleanTranscript(raw: String): String {
            var out = raw.trim().lowercase(Locale.getDefault())
            for ((bad, good) in COMMON_FIXES) {
                out = out.replace(bad, good)
            }
            return out.replace(Regex("\\s+"), " ").trim()
        }

        fun stripWakeWord(text: String, wakeWords: List<String>): String {
            var cleaned = cleanTranscript(text)
            for (w in wakeWords) {
                val wl = w.lowercase(Locale.getDefault())
                if (cleaned.startsWith("$wl ")) {
                    cleaned = cleaned.removePrefix("$wl ").trim()
                    break
                }
            }
            return cleaned
        }
    }

    // 12. SMART GESTURE PLANNER (HUMAN-LIKE SWIPE & SCROLL)
    object SmartGesturePlanner {

        data class SwipeSpec(val x1: Int, val y1: Int, val x2: Int, val y2: Int, val ms: Int)

        fun buildScroll(direction: String, screenWidth: Int = 720, screenHeight: Int = 1600): SwipeSpec {
            val cx = screenWidth / 2
            return when (direction.lowercase()) {
                "up" -> SwipeSpec(cx, (screenHeight * 0.30).toInt(), cx, (screenHeight * 0.78).toInt(), 380)
                "left" -> SwipeSpec((screenWidth * 0.85).toInt(), screenHeight / 2, (screenWidth * 0.15).toInt(), screenHeight / 2, 320)
                "right" -> SwipeSpec((screenWidth * 0.15).toInt(), screenHeight / 2, (screenWidth * 0.85).toInt(), screenHeight / 2, 320)
                else -> SwipeSpec(cx, (screenHeight * 0.78).toInt(), cx, (screenHeight * 0.25).toInt(), 360)
            }
        }

        fun clampCoordinate(value: Int, maxVal: Int): Int {
            return when {
                value < 0 -> 0
                value > maxVal -> maxVal
                else -> value
            }
        }
    }

    // 13. LOCAL SCHEDULER & REMINDER QUEUE
    object SchedulerManager {

        private const val PREF_NAME = "voice10_scheduler"
        private const val KEY_TASKS = "scheduled_tasks"

        fun addTask(context: Context, title: String, triggerAtMs: Long, actionHint: String = "notify"): Boolean {
            return try {
                val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                val arr = JSONArray(prefs.getString(KEY_TASKS, "[]") ?: "[]")
                arr.put(
                    JSONObject()
                        .put("id", System.currentTimeMillis())
                        .put("title", title.take(160))
                        .put("triggerAtMs", triggerAtMs)
                        .put("actionHint", actionHint)
                        .put("done", false)
                )
                prefs.edit().putString(KEY_TASKS, arr.toString()).apply()
                true
            } catch (_: Exception) {
                false
            }
        }

        fun getDueTasks(context: Context, nowMs: Long = System.currentTimeMillis()): List<JSONObject> {
            val due = mutableListOf<JSONObject>()
            try {
                val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                val arr = JSONArray(prefs.getString(KEY_TASKS, "[]") ?: "[]")
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    if (!item.optBoolean("done", false) && item.optLong("triggerAtMs", Long.MAX_VALUE) <= nowMs) {
                        due.add(item)
                    }
                }
            } catch (_: Exception) {}
            return due
        }

        fun markDone(context: Context, taskId: Long) {
            try {
                val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                val arr = JSONArray(prefs.getString(KEY_TASKS, "[]") ?: "[]")
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    if (item.optLong("id") == taskId) item.put("done", true)
                }
                prefs.edit().putString(KEY_TASKS, arr.toString()).apply()
            } catch (_: Exception) {}
        }

        fun clearAll(context: Context) {
            context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit().clear().apply()
        }
    }

    // 14. CONTEXT SNAPSHOT CACHE
    object ContextSnapshotCache {

        private var lastFingerprint: Long = 0L
        private var lastSummary: String = ""
        private var lastUpdatedMs: Long = 0L

        fun update(screenText: String): Boolean {
            val fp = ScreenParser.computeFingerprint(screenText)
            val changed = fp != lastFingerprint
            lastFingerprint = fp
            lastSummary = ScreenParser.summarizeScreen(screenText, 2400)
            lastUpdatedMs = System.currentTimeMillis()
            return changed
        }

        fun getLastSummary(): String = lastSummary

        fun isFresh(maxAgeMs: Long = 1200L): Boolean {
            return (System.currentTimeMillis() - lastUpdatedMs) <= maxAgeMs
        }

        fun reset() {
            lastFingerprint = 0L
            lastSummary = ""
            lastUpdatedMs = 0L
        }
    }

    // 15. ADAPTIVE DELAY & PERFORMANCE TUNER
    object AdaptiveDelayTuner {

        fun computeDelayMs(baseDelayMs: Long, lastActionType: String, consecutiveRepeats: Int): Long {
            val actionBonus = when (lastActionType.lowercase()) {
                "open", "youtube" -> 900L
                "type" -> 250L
                "scroll", "swipe" -> 350L
                "sys" -> 400L
                else -> 0L
            }
            val repeatPenalty = min(consecutiveRepeats * 350L, 1400L)
            return (baseDelayMs + actionBonus + repeatPenalty).coerceIn(350L, 3500L)
        }
    }

    // 16. SMART RETRY & EXPONENTIAL BACKOFF ENGINE
    object SmartRetryBackoff {

        fun computeWaitMs(attempt: Int, baseMs: Long = 600L, maxMs: Long = 8000L): Long {
            val safeAttempt = attempt.coerceIn(0, 6)
            val multiplier = 1L shl safeAttempt
            return (baseMs * multiplier).coerceAtMost(maxMs)
        }

        fun shouldRetryHttp(statusCode: Int): Boolean {
            return statusCode == 429 || statusCode == 500 || statusCode == 502 ||
                statusCode == 503 || statusCode == 504 || statusCode == 0
        }

        fun describeHttpErrorHi(statusCode: Int): String {
            return when (statusCode) {
                400 -> "रिक्वेस्ट में छोटी गड़बड़ हुई, दोबारा कोशिश कर रहा हूँ।"
                401, 403 -> "API Key या परमिशन में समस्या है, कृपया सेटिंग जांचें।"
                404 -> "चयनित मॉडल अभी उपलब्ध नहीं है।"
                429 -> "बहुत ज़्यादा रिक्वेस्ट हो गईं, कुछ सेकंड रुककर फिर कोशिश करूँगा।"
                in 500..599 -> "सर्वर अभी व्यस्त है, थोड़ी देर में फिर प्रयास करें।"
                else -> "इंटरनेट या API से कनेक्ट होने में दिक्कत आई।"
            }
        }
    }

    // 17. TEXT SANITIZER & JSON SAFE EXTRACTOR
    object TextSanitizer {

        fun extractJsonObject(rawResponse: String): JSONObject? {
            return try {
                var cleaned = rawResponse.trim()
                if (cleaned.startsWith("```")) {
                    cleaned = cleaned
                        .removePrefix("```json")
                        .removePrefix("```JSON")
                        .removePrefix("```")
                        .removeSuffix("```")
                        .trim()
                }
                val start = cleaned.indexOf('{')
                val end = cleaned.lastIndexOf('}')
                if (start in 0 until end) {
                    JSONObject(cleaned.substring(start, end + 1))
                } else {
                    null
                }
            } catch (_: Exception) {
                null
            }
        }

        fun safeForJson(input: String, maxLen: Int = 500): String {
            return input
                .replace("\r", " ")
                .replace("\n", " ")
                .replace("\t", " ")
                .replace(Regex("\\s+"), " ")
                .trim()
                .take(maxLen)
        }
    }

    // 18. MULTI-COMMAND GOAL DECOMPOSER
    object GoalDecomposer {

        private val SPLIT_REGEX = Regex(
            """\s+(?:and then|then|after that|and|aur fir|aur phir|uske baad|fir|phir|aur|और फिर|उसके बाद|फिर|और)\s+""",
            RegexOption.IGNORE_CASE
        )

        fun splitGoals(rawGoal: String): List<String> {
            val cleaned = rawGoal.trim()
            if (cleaned.isEmpty()) return emptyList()
            val parts = cleaned.split(SPLIT_REGEX)
                .map { it.trim() }
                .filter { it.length >= 2 }
            return if (parts.isEmpty()) listOf(cleaned) else parts.take(6)
        }

        fun isCompoundGoal(rawGoal: String): Boolean = splitGoals(rawGoal).size > 1
    }

    // 19. SCREEN STATE CLASSIFIER
    object ScreenStateClassifier {

        enum class ScreenState {
            LOCKED, KEYBOARD_OPEN, VIDEO_PLAYER, DIALOG_POPUP,
            CHAT_SCREEN, SETTINGS, SEARCH_RESULTS, HOME, UNKNOWN
        }

        fun classify(screenText: String): ScreenState {
            val lower = screenText.lowercase()
            return when {
                lower.contains("swipe up to unlock") || lower.contains("emergency call") -> ScreenState.LOCKED
                lower.contains("allow") && (lower.contains("deny") || lower.contains("don't allow")) -> ScreenState.DIALOG_POPUP
                lower.contains("skip ad") || lower.contains("not now") || lower.contains("maybe later") -> ScreenState.DIALOG_POPUP
                lower.contains("type a message") || lower.contains("message") && lower.contains("send") -> ScreenState.CHAT_SCREEN
                lower.contains("pause video") || lower.contains("playback speed") || lower.contains("captions") -> ScreenState.VIDEO_PLAYER
                lower.contains("wi-fi") && lower.contains("bluetooth") -> ScreenState.SETTINGS
                lower.contains("search results") || lower.contains("filters") -> ScreenState.SEARCH_RESULTS
                lower.contains("space") && lower.contains("enter") && lower.contains("backspace") -> ScreenState.KEYBOARD_OPEN
                lower.contains("phone") && lower.contains("camera") && lower.contains("chrome") -> ScreenState.HOME
                else -> ScreenState.UNKNOWN
            }
        }
    }

    // 20. ACTION VALIDATOR
    object ActionValidator {

        private val ALLOWED_ACTIONS = setOf(
            "tap", "click", "swipe", "scroll", "open",
            "type", "sys", "torch", "volume", "youtube"
        )

        data class ValidationResult(val isValid: Boolean, val reason: String)

        fun validate(
            actionObj: JSONObject,
            screenWidth: Int = 1080,
            screenHeight: Int = 2400
        ): ValidationResult {
            if (actionObj.optBoolean("done", false)) {
                return ValidationResult(true, "Goal completion signal")
            }
            val act = actionObj.optString("action", "").trim().lowercase()
            if (act !in ALLOWED_ACTIONS) {
                return ValidationResult(false, "Unknown action: $act")
            }
            return when (act) {
                "tap" -> {
                    val x = actionObj.optInt("x", -1)
                    val y = actionObj.optInt("y", -1)
                    if (x < 0 || y < 0 || x > screenWidth || y > screenHeight) {
                        ValidationResult(false, "Tap coordinates out of bounds: ($x,$y)")
                    } else {
                        ValidationResult(true, "OK")
                    }
                }
                "click", "type" -> {
                    val txt = actionObj.optString("text", "")
                    if (txt.isBlank()) ValidationResult(false, "Empty text for $act")
                    else ValidationResult(true, "OK")
                }
                "open" -> {
                    val app = actionObj.optString("app", "")
                    if (app.isBlank()) ValidationResult(false, "Empty app name")
                    else ValidationResult(true, "OK")
                }
                "youtube" -> {
                    val q = actionObj.optString("q", "")
                    if (q.isBlank()) ValidationResult(false, "Empty YouTube query")
                    else ValidationResult(true, "OK")
                }
                else -> ValidationResult(true, "OK")
            }
        }
    }

    // 21. SESSION SUMMARY BUILDER
    object SessionSummaryBuilder {

        fun buildReport(
            goal: String,
            stepsTaken: Int,
            durationMs: Long,
            success: Boolean,
            finalReply: String,
            recoveryEngine: StuckRecoveryEngine
        ): JSONObject {
            return JSONObject()
                .put("engine", ENGINE_NAME)
                .put("version", ENGINE_VERSION)
                .put("goal", goal.take(200))
                .put("stepsTaken", stepsTaken)
                .put("durationMs", durationMs)
                .put("success", success)
                .put("finalReply", VoiceFormatter.cleanForSpeech(finalReply))
                .put("recoveryStats", recoveryEngine.getStats())
        }
    }

    // 22. APP PROFILE REGISTRY
    object AppProfileRegistry {

        data class AppProfile(
            val name: String,
            val typicalWaitMs: Long,
            val avoidBottomNav: Boolean,
            val hint: String
        )

        private val PROFILES = mapOf(
            "youtube" to AppProfile("YouTube", 1100L, true, "Distinguish playable video titles/thumbnails from channel banners and bottom tabs."),
            "whatsapp" to AppProfile("WhatsApp", 800L, false, "Always verify the chat header recipient name before tapping Send."),
            "instagram" to AppProfile("Instagram", 1000L, true, "Watch for 'Not now' or login/notification prompts blocking the feed."),
            "settings" to AppProfile("Settings", 600L, false, "Prefer the top Search bar inside Settings to jump directly to a toggle."),
            "chrome" to AppProfile("Chrome", 1200L, false, "Dismiss cookie banners or 'Continue in app' popups if they block reading.")
        )

        fun getHintForGoalOrScreen(goal: String, screenText: String): String {
            val combined = "${goal.lowercase()} ${screenText.lowercase()}"
            val matched = PROFILES.entries.firstOrNull { combined.contains(it.key) }?.value ?: return ""
            return "\n[APP PROFILE: ${matched.name}] ${matched.hint}"
        }

        fun getTypicalWaitMs(appName: String): Long {
            return PROFILES[appName.trim().lowercase()]?.typicalWaitMs ?: 800L
        }
    }

    // 23. API RATE LIMITER
    object RateLimiter {

        private const val MIN_INTERVAL_MS = 450L
        private var lastCallTimestampMs = 0L

        @Synchronized
        fun getWaitTimeBeforeNextCallMs(nowMs: Long = System.currentTimeMillis()): Long {
            val elapsed = nowMs - lastCallTimestampMs
            return if (elapsed in 0 until MIN_INTERVAL_MS) MIN_INTERVAL_MS - elapsed else 0L
        }

        @Synchronized
        fun markCallStarted(nowMs: Long = System.currentTimeMillis()) {
            lastCallTimestampMs = nowMs
        }

        @Synchronized
        fun reset() {
            lastCallTimestampMs = 0L
        }
    }

    // 24. SAFE CLIPBOARD FILTER
    object SafeClipboardFilter {

        private val OTP_REGEX = Regex("""\b\d{4,8}\b""")
        private val SENSITIVE_HINTS = listOf("otp", "pin", "password", "cvv", "code", "secret")

        fun isLikelySensitive(text: String): Boolean {
            val lower = text.lowercase()
            return SENSITIVE_HINTS.any { lower.contains(it) } ||
                (text.trim().length in 4..8 && OTP_REGEX.matches(text.trim()))
        }

        fun redactForPrompt(text: String): String {
            if (text.isBlank()) return ""
            return if (isLikelySensitive(text)) "[REDACTED_SENSITIVE_TEXT]" else text.trim().take(200)
        }
    }

    // 25. HINDI/HINGLISH UI WORD TRANSLATOR
    object LocaleTranslator {

        private val SYNONYMS = mapOf(
            "खोजें" to "search", "सर्च" to "search", "ढूंढो" to "search",
            "भेजें" to "send", "सेंड" to "send",
            "चलाओ" to "play", "प्ले" to "play",
            "रोको" to "pause", "पॉज़" to "pause",
            "बंद करो" to "close", "क्लोज" to "close",
            "अनुमति दें" to "allow", "अलाउ" to "allow",
            "मना करें" to "deny", "रद्द करें" to "cancel",
            "आगे" to "next", "पीछे" to "back",
            "सेव करें" to "save", "हटाएं" to "delete"
        )

        fun normalizeUiQuery(query: String): String {
            var q = query.trim().lowercase(Locale.getDefault())
            for ((hi, en) in SYNONYMS) {
                if (q == hi || q.contains(hi)) q = q.replace(hi, en)
            }
            return q.trim()
        }
    }

    // 26. EMERGENCY STOP CONTROLLER
    object EmergencyStopController {

        @Volatile private var stopRequested: Boolean = false
        @Volatile private var stopReason: String = ""

        fun requestStop(reason: String = "User requested stop") {
            stopRequested = true
            stopReason = reason.take(120)
        }

        fun isStopRequested(): Boolean = stopRequested
        fun getStopReason(): String = stopReason

        fun clearStop() {
            stopRequested = false
            stopReason = ""
        }
    }

    // 27. NOTIFICATION INTELLIGENCE
    object NotificationIntelligence {

        enum class Priority { HIGH, NORMAL, LOW, IGNORE }

        private val HIGH_TERMS = listOf("call", "missed", "otp", "urgent", "bank", "alert", "payment")
        private val IGNORE_TERMS = listOf("sale", "offer", "discount", "cashback", "promo", "sponsored")

        fun classify(title: String, body: String): Priority {
            val combined = "$title $body".lowercase()
            return when {
                IGNORE_TERMS.any { combined.contains(it) } -> Priority.IGNORE
                HIGH_TERMS.any { combined.contains(it) } -> Priority.HIGH
                title.isNotBlank() && body.isNotBlank() -> Priority.NORMAL
                else -> Priority.LOW
            }
        }
    }

    // 28. BATTERY OPTIMIZATION ADVISOR
    object BatteryOptimizationAdvisor {

        fun recommendedStepDelayMs(batteryPercent: Int, isPowerSaveMode: Boolean): Long {
            return when {
                isPowerSaveMode || batteryPercent <= 15 -> 1600L
                batteryPercent <= 30 -> 1100L
                else -> 700L
            }
        }

        fun shouldAllowVisionScreenshot(batteryPercent: Int, isPowerSaveMode: Boolean): Boolean {
            return !isPowerSaveMode && batteryPercent > 12
        }
    }

    // 29. GESTURE VELOCITY CALCULATOR
    object GestureVelocityCalculator {

        fun computeDurationMs(x1: Int, y1: Int, x2: Int, y2: Int): Int {
            val distance = hypot((x2 - x1).toDouble(), (y2 - y1).toDouble())
            return (distance * 0.42).toInt().coerceIn(220, 750)
        }
    }

    // 30. DIALOG OPTION RANKER
    object DialogOptionRanker {

        private val SAFE_ORDER = listOf(
            "while using the app", "only this time", "allow", "ok",
            "continue", "got it", "not now", "later", "skip", "cancel"
        )

        fun pickSafestOption(options: List<String>): String? {
            val normalized = options.map { it to it.trim().lowercase() }
            for (preferred in SAFE_ORDER) {
                val match = normalized.firstOrNull { (_, low) -> low == preferred || low.contains(preferred) }
                if (match != null) return match.first
            }
            return options.firstOrNull()
        }
    }

    // 31. UNDO ACTION STACK
    object UndoActionStack {

        private const val MAX_STACK = 15
        private val stack = mutableListOf<JSONObject>()

        @Synchronized
        fun push(action: JSONObject) {
            stack.add(action)
            while (stack.size > MAX_STACK) stack.removeAt(0)
        }

        @Synchronized
        fun popLast(): JSONObject? = if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) else null

        @Synchronized
        fun peekLast(): JSONObject? = stack.lastOrNull()

        @Synchronized
        fun size(): Int = stack.size

        @Synchronized
        fun clear() = stack.clear()
    }

    // 32. COMMAND TEMPLATE ENGINE (USER MACROS)
    object CommandTemplateEngine {

        private val DEFAULT_MACROS = mapOf(
            "music mode" to "YouTube par relax hindi songs chalao aur volume up karo",
            "night mode" to "Torch band karo aur volume kam karo",
            "morning" to "Notifications kholo aur clock kholo"
        )

        fun expandMacro(rawCommand: String): String {
            val key = IntentRouter.normalize(rawCommand)
            return DEFAULT_MACROS[key] ?: rawCommand
        }
    }

    // 33. KEYWORD EXTRACTOR (HINDI / HINGLISH)
    object KeywordExtractor {

        private val STOP_WORDS = setOf(
            "mera", "meri", "mere", "karo", "krdo", "kardo", "please", "zara",
            "bhai", "yaar", "thoda", "ek", "the", "is", "to", "par", "pe", "me", "mein"
        )

        fun extract(command: String): List<String> {
            return IntentRouter.normalize(command)
                .split(" ")
                .filter { it.length >= 2 && it !in STOP_WORDS }
                .distinct()
        }
    }

    // 34. TIME EXPRESSION PARSER (REMINDERS)
    object TimeExpressionParser {

        private val MIN_REGEX = Regex("""(\d+)\s*(min|minute|minutes|मिनट)""", RegexOption.IGNORE_CASE)
        private val HOUR_REGEX = Regex("""(\d+)\s*(hr|hour|hours|घंटे|घंटा)""", RegexOption.IGNORE_CASE)
        private val SEC_REGEX = Regex("""(\d+)\s*(sec|second|seconds|सेकंड)""", RegexOption.IGNORE_CASE)

        fun parseDurationMs(text: String): Long? {
            HOUR_REGEX.find(text)?.groupValues?.get(1)?.toLongOrNull()?.let { return it * 3_600_000L }
            MIN_REGEX.find(text)?.groupValues?.get(1)?.toLongOrNull()?.let { return it * 60_000L }
            SEC_REGEX.find(text)?.groupValues?.get(1)?.toLongOrNull()?.let { return it * 1_000L }
            return null
        }
    }

    // 35. FEATURE FLAGS
    object FeatureFlags {

        @Volatile var offlineIntentRouterEnabled: Boolean = true
        @Volatile var popupAutoDismissEnabled: Boolean = true
        @Volatile var safetyGuardEnabled: Boolean = true
        @Volatile var persistentMemoryEnabled: Boolean = true
        @Volatile var rateLimiterEnabled: Boolean = true
        @Volatile var undoStackEnabled: Boolean = true
        @Volatile var actionQueueEnabled: Boolean = true
        @Volatile var cooldownGuardEnabled: Boolean = true

        fun toJson(): JSONObject {
            return JSONObject()
                .put("offlineIntentRouter", offlineIntentRouterEnabled)
                .put("popupAutoDismiss", popupAutoDismissEnabled)
                .put("safetyGuard", safetyGuardEnabled)
                .put("persistentMemory", persistentMemoryEnabled)
                .put("rateLimiter", rateLimiterEnabled)
                .put("undoStack", undoStackEnabled)
                .put("actionQueue", actionQueueEnabled)
                .put("cooldownGuard", cooldownGuardEnabled)
        }
    }

    // 36. HEALTH CHECK REPORTER
    object HealthCheckReporter {

        fun generateStatusReport(): JSONObject {
            return JSONObject()
                .put("engine", ENGINE_NAME)
                .put("version", ENGINE_VERSION)
                .put("channel", BUILD_CHANNEL)
                .put("moduleCount", 60)
                .put("emergencyStopped", EmergencyStopController.isStopRequested())
                .put("undoStackSize", UndoActionStack.size())
                .put("queueSize", SmartActionQueue.size())
                .put("featureFlags", FeatureFlags.toJson())
                .put("diagnostics", Diagnostics.getSummary())
        }
    }

    // 37. SMART TEXT MATCHER (FUZZY / LEVENSHTEIN SIMILARITY)
    object SmartTextMatcher {

        fun levenshtein(a: String, b: String): Int {
            val s1 = a.lowercase(Locale.getDefault())
            val s2 = b.lowercase(Locale.getDefault())
            val dp = Array(s1.length + 1) { IntArray(s2.length + 1) }
            for (i in 0..s1.length) dp[i][0] = i
            for (j in 0..s2.length) dp[0][j] = j
            for (i in 1..s1.length) {
                for (j in 1..s2.length) {
                    val cost = if (s1[i - 1] == s2[j - 1]) 0 else 1
                    dp[i][j] = minOf(
                        dp[i - 1][j] + 1,
                        dp[i][j - 1] + 1,
                        dp[i - 1][j - 1] + cost
                    )
                }
            }
            return dp[s1.length][s2.length]
        }

        fun similarity(a: String, b: String): Double {
            if (a.isEmpty() && b.isEmpty()) return 1.0
            val maxLen = maxOf(a.length, b.length)
            if (maxLen == 0) return 1.0
            val dist = levenshtein(a, b)
            return 1.0 - (dist.toDouble() / maxLen.toDouble())
        }

        fun findClosestLabel(query: String, candidates: List<String>, minScore: Double = 0.65): String? {
            var best: String? = null
            var bestScore = minScore
            for (c in candidates) {
                val score = similarity(query, c)
                if (score >= bestScore) {
                    bestScore = score
                    best = c
                }
            }
            return best
        }
    }

    // 38. COORDINATE FAILURE HEATMAP (AVOID DEAD ZONES)
    object CoordinateHeatMap {

        private val failureCounts = mutableMapOf<String, Int>()
        private const val GRID_SIZE = 40

        private fun bucketKey(x: Int, y: Int): String = "${x / GRID_SIZE}_${y / GRID_SIZE}"

        @Synchronized
        fun recordFailure(x: Int, y: Int) {
            val key = bucketKey(x, y)
            failureCounts[key] = (failureCounts[key] ?: 0) + 1
        }

        @Synchronized
        fun isHotFailureZone(x: Int, y: Int, threshold: Int = 2): Boolean {
            return (failureCounts[bucketKey(x, y)] ?: 0) >= threshold
        }

        @Synchronized
        fun reset() {
            failureCounts.clear()
        }
    }

    // 39. NETWORK STATE HINT & OFFLINE FALLBACK ADVISOR
    object NetworkStateHint {

        enum class Quality { GOOD, SLOW, OFFLINE }

        fun estimateQuality(lastLatencyMs: Long, isConnected: Boolean): Quality {
            if (!isConnected) return Quality.OFFLINE
            return if (lastLatencyMs > 4500L) Quality.SLOW else Quality.GOOD
        }

        fun getAdviceHi(quality: Quality): String {
            return when (quality) {
                Quality.OFFLINE -> "इंटरनेट बंद दिख रहा है। ऑफ़लाइन कमांड्स (टॉर्च, वॉल्यूम, बैक, होम) अभी भी काम करेंगे।"
                Quality.SLOW -> "इंटरनेट थोड़ा धीमा है, इसलिए जवाब आने में कुछ सेकंड ज़्यादा लग सकते हैं।"
                Quality.GOOD -> "कनेक्शन बढ़िया है।"
            }
        }
    }

    // 40. TIME-AWARE HINDI/HINGLISH GREETING GENERATOR
    object GreetingGenerator {

        fun getGreeting(hourOfDay: Int): String {
            return when (hourOfDay) {
                in 5..11 -> "सुप्रभात! बताइए आज क्या मदद करूँ?"
                in 12..16 -> "नमस्ते! बोलिए क्या काम करना है?"
                in 17..20 -> "शुभ संध्या! मैं तैयार हूँ, आदेश दीजिए।"
                else -> "नमस्ते! रात का समय है, बताइए क्या करना है?"
            }
        }
    }

    // 41. VOICE PITCH & SPEED TUNER
    object VoiceTuner {

        data class TtsProfile(val speechRate: Float, val pitch: Float)

        fun getProfile(mode: String): TtsProfile {
            return when (mode.lowercase()) {
                "urgent", "alert" -> TtsProfile(speechRate = 1.08f, pitch = 1.05f)
                "calm", "night" -> TtsProfile(speechRate = 0.90f, pitch = 0.95f)
                "fast" -> TtsProfile(speechRate = 1.20f, pitch = 1.0f)
                else -> TtsProfile(speechRate = 1.0f, pitch = 1.0f)
            }
        }
    }

    // 42. SCREEN RESOLUTION ADAPTER
    object ScreenResolutionAdapter {

        fun scaleX(rawX: Int, sourceWidth: Int, targetWidth: Int): Int {
            if (sourceWidth <= 0) return rawX
            return ((rawX.toDouble() / sourceWidth.toDouble()) * targetWidth.toDouble()).toInt()
        }

        fun scaleY(rawY: Int, sourceHeight: Int, targetHeight: Int): Int {
            if (sourceHeight <= 0) return rawY
            return ((rawY.toDouble() / sourceHeight.toDouble()) * targetHeight.toDouble()).toInt()
        }
    }

    // 43. QUICK OFFLINE REPLY GENERATOR
    object QuickReplyGenerator {

        fun tryInstantReply(rawInput: String): String? {
            val q = IntentRouter.normalize(rawInput)
            return when {
                q.contains("tum kaun ho") || q.contains("तुम कौन हो") || q.contains("who are you") ->
                    "मैं Voice10 Ultra हूँ, आपका पर्सनल एंड्रॉयड वॉइस असिस्टेंट।"
                q == "thanks" || q == "thank you" || q.contains("shukriya") || q.contains("धन्यवाद") ->
                    "आपका स्वागत है! कुछ और काम हो तो बताइए।"
                q.contains("madad") || q == "help" || q.contains("मदद") ->
                    "आप मुझे टॉर्च, वॉल्यूम, बैक, होम, ऐप खोलना, या यूट्यूब पर गाना चलाना बोल सकते हैं।"
                else -> null
            }
        }
    }

    // 44. ACTION COST & STEP ESTIMATOR
    object ActionCostEstimator {

        data class Estimate(val estimatedSteps: Int, val estimatedSeconds: Int)

        fun estimate(goal: String): Estimate {
            val parts = GoalDecomposer.splitGoals(goal).size
            val q = IntentRouter.normalize(goal)
            val baseSteps = when {
                IntentRouter.tryFastRoute(goal) != null -> 1
                q.contains("whatsapp") && q.contains("message") -> 6
                q.contains("youtube") && (q.contains("play") || q.contains("chalao")) -> 4
                else -> 3
            }
            val totalSteps = (baseSteps + (parts - 1) * 3).coerceIn(1, 25)
            return Estimate(totalSteps, totalSteps * 3)
        }
    }

    // 45. PRIVACY MASKER (PII REDACTION FOR LOGS)
    object PrivacyMasker {

        private val PHONE_REGEX = Regex("""\b\d{10,12}\b""")
        private val EMAIL_REGEX = Regex("""[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}""")

        fun mask(input: String): String {
            return input
                .replace(PHONE_REGEX, "[PHONE]")
                .replace(EMAIL_REGEX, "[EMAIL]")
        }
    }

    // 46. SELF-DIAGNOSTIC RUNNER
    object SelfDiagnosticRunner {

        fun runQuickCheck(): JSONObject {
            val checks = JSONObject()
            checks.put("intentRouter", IntentRouter.tryFastRoute("torch on") != null)
            checks.put("fuzzyMatcher", SmartTextMatcher.similarity("youtube", "utube") >= 0.5)
            checks.put("goalDecomposer", GoalDecomposer.isCompoundGoal("youtube kholo aur volume up karo"))
            checks.put("privacyMasker", PrivacyMasker.mask("9876543210") == "[PHONE]")
            checks.put("timeParser", TimeExpressionParser.parseDurationMs("5 min") == 300_000L)
            checks.put("urlValidator", SafeUrlValidator.isSafeHttps("https://google.com"))
            checks.put("numericExtractor", NumericExtractor.extractFirstInt("volume 50 percent") == 50)
            return JSONObject()
                .put("engine", ENGINE_NAME)
                .put("version", ENGINE_VERSION)
                .put("totalModules", 60)
                .put("checks", checks)
        }
    }

    // 47. SMART ACTION QUEUE (FIFO TASK EXECUTION)
    object SmartActionQueue {

        private const val MAX_QUEUE_SIZE = 20
        private val queue = ArrayDeque<String>()

        @Synchronized
        fun enqueue(command: String): Boolean {
            val clean = command.trim()
            if (clean.isEmpty() || queue.size >= MAX_QUEUE_SIZE) return false
            queue.addLast(clean)
            return true
        }

        @Synchronized
        fun dequeue(): String? = if (queue.isNotEmpty()) queue.removeFirst() else null

        @Synchronized
        fun peek(): String? = queue.firstOrNull()

        @Synchronized
        fun size(): Int = queue.size

        @Synchronized
        fun clear() = queue.clear()
    }

    // 48. UI ELEMENT FILTER (DEDUPLICATE & REMOVE NOISE)
    object UiElementFilter {

        fun cleanElements(elements: List<ScreenParser.UiElement>): List<ScreenParser.UiElement> {
            val seen = mutableSetOf<String>()
            val out = mutableListOf<ScreenParser.UiElement>()
            for (el in elements) {
                val lbl = el.label.trim()
                if (lbl.length < 2) continue
                val key = "${lbl.lowercase()}_${el.x / 10}_${el.y / 10}"
                if (seen.add(key)) out.add(el)
            }
            return out
        }
    }

    // 49. CONVERSATION TOPIC TRACKER
    object ConversationTopicTracker {

        enum class Topic { YOUTUBE, WHATSAPP, SETTINGS, SYSTEM, GENERAL }

        @Volatile private var currentTopic: Topic = Topic.GENERAL

        fun detectAndUpdate(text: String): Topic {
            val q = text.lowercase()
            currentTopic = when {
                q.contains("youtube") || q.contains("video") || q.contains("gaana") || q.contains("song") -> Topic.YOUTUBE
                q.contains("whatsapp") || q.contains("message") || q.contains("chat") -> Topic.WHATSAPP
                q.contains("setting") || q.contains("wifi") || q.contains("bluetooth") -> Topic.SETTINGS
                q.contains("torch") || q.contains("volume") || q.contains("back") || q.contains("home") -> Topic.SYSTEM
                else -> currentTopic
            }
            return currentTopic
        }

        fun getCurrentTopic(): Topic = currentTopic
    }

    // 50. ACTION CONFIDENCE SCORER (0..100)
    object ConfidenceScorer {

        fun scoreAction(action: JSONObject, screenText: String): Int {
            if (action.optBoolean("done", false)) return 90
            var score = 50
            val act = action.optString("action", "")
            if (act == "click") {
                val txt = action.optString("text", "")
                if (txt.isNotBlank() && screenText.contains(txt, ignoreCase = true)) score += 35
            } else if (act == "tap") {
                val x = action.optInt("x", -1)
                val y = action.optInt("y", -1)
                if (x >= 0 && y >= 0 && !CoordinateHeatMap.isHotFailureZone(x, y)) score += 25
                else score -= 25
            } else if (act in setOf("torch", "volume", "sys")) {
                score += 40
            }
            return score.coerceIn(0, 100)
        }
    }

    // 51. SHORTCUT ALIAS STORE (CUSTOM VOICE PHRASES)
    object ShortcutAliasStore {

        private val shortcuts = mutableMapOf(
            "gaana" to "YouTube par hindi song chalao",
            "light" to "torch on",
            "andhera" to "torch off"
        )

        @Synchronized
        fun putShortcut(alias: String, expansion: String) {
            if (alias.isNotBlank() && expansion.isNotBlank()) {
                shortcuts[alias.trim().lowercase()] = expansion.trim()
            }
        }

        @Synchronized
        fun resolve(input: String): String {
            val key = IntentRouter.normalize(input)
            return shortcuts[key] ?: input
        }
    }

    // 52. SAFE URL VALIDATOR
    object SafeUrlValidator {

        fun isSafeHttps(url: String): Boolean {
            val trimmed = url.trim().lowercase()
            return trimmed.startsWith("https://") && !trimmed.contains(" ") && trimmed.length >= 12
        }
    }

    // 53. ERROR FREQUENCY TRACKER
    object ErrorFrequencyTracker {

        private val counts = mutableMapOf<String, Int>()

        @Synchronized
        fun recordError(code: String) {
            val k = code.trim().uppercase().ifBlank { "UNKNOWN" }
            counts[k] = (counts[k] ?: 0) + 1
        }

        @Synchronized
        fun getCount(code: String): Int = counts[code.trim().uppercase()] ?: 0

        @Synchronized
        fun toJson(): JSONObject {
            val obj = JSONObject()
            counts.forEach { (k, v) -> obj.put(k, v) }
            return obj
        }

        @Synchronized
        fun clear() = counts.clear()
    }

    // 54. INPUT LENGTH GUARD
    object InputLengthGuard {

        fun clamp(text: String, maxChars: Int = 400): String {
            val safeMax = maxChars.coerceAtLeast(1)
            return text.trim().take(safeMax)
        }
    }

    // 55. COOLDOWN MANAGER
    object CooldownManager {

        private val lastRunMs = mutableMapOf<String, Long>()

        @Synchronized
        fun canRun(key: String, cooldownMs: Long, nowMs: Long = System.currentTimeMillis()): Boolean {
            val prev = lastRunMs[key] ?: 0L
            return (nowMs - prev) >= cooldownMs
        }

        @Synchronized
        fun markRun(key: String, nowMs: Long = System.currentTimeMillis()) {
            lastRunMs[key] = nowMs
        }

        @Synchronized
        fun reset() = lastRunMs.clear()
    }

    // 56. FOCUS MODE CONTROLLER
    object FocusModeController {

        @Volatile var silentModeEnabled: Boolean = false
        @Volatile var minimalOverlayEnabled: Boolean = false

        fun shouldSpeakReply(): Boolean = !silentModeEnabled
    }

    // 57. NUMERIC EXTRACTOR
    object NumericExtractor {

        private val NUMBER_REGEX = Regex("""\b(\d+)\b""")

        fun extractFirstInt(text: String): Int? {
            return NUMBER_REGEX.find(text)?.groupValues?.get(1)?.toIntOrNull()
        }

        fun extractAllInts(text: String): List<Int> {
            return NUMBER_REGEX.findAll(text).mapNotNull { it.groupValues[1].toIntOrNull() }.toList()
        }
    }

    // 58. ACTION LABEL LOCALIZER (HINDI STATUS TEXT)
    object ActionLabelLocalizer {

        fun toHindiLabel(actionName: String): String {
            return when (actionName.lowercase()) {
                "tap" -> "स्क्रीन पर टैप किया"
                "click" -> "बटन दबाया"
                "scroll" -> "स्क्रीन स्क्रॉल की"
                "swipe" -> "स्वाइप किया"
                "open" -> "ऐप खोला"
                "type" -> "टेक्स्ट टाइप किया"
                "torch" -> "टॉर्च बदली"
                "volume" -> "आवाज़ बदली"
                "youtube" -> "यूट्यूब पर खोजा"
                "sys" -> "सिस्टम कमांड चलाई"
                else -> "काम किया"
            }
        }
    }

    // 59. CRASH-SAFE EXECUTOR
    object CrashSafeExecutor {

        inline fun <T> runOrNull(tag: String = "SAFE", block: () -> T): T? {
            return try {
                block()
            } catch (e: Throwable) {
                Diagnostics.record(tag, e.message ?: "Unknown error", isError = true)
                null
            }
        }
    }

    // 60. SUITE MANIFEST
    object SuiteManifest {

        fun getSummaryJson(): JSONObject {
            return JSONObject()
                .put("name", ENGINE_NAME)
                .put("version", ENGINE_VERSION)
                .put("channel", BUILD_CHANNEL)
                .put("totalModules", 80)
                .put("externalDependencies", 0)
        }
    }

    // ========================================================================
    // 61. UNIFIED AGENT INTERFACE (CLEAN 1-CALL ENTRY POINT)
    // ========================================================================
    interface Voice10AgentCallback {
        fun onFastAction(action: JSONObject)
        fun onAiPromptReady(prompt: String, riskLevel: SafetyGuard.RiskLevel)
        fun onStatusUpdate(state: FloatingOverlayUiState.OverlayState)
        fun onSpeak(text: String)
    }

    object Voice10AgentInterface {

        fun processCommand(
            context: Context?,
            rawGoal: String,
            screenText: String,
            historyJson: String,
            recoveryEngine: StuckRecoveryEngine,
            otaRules: String = "",
            callback: Voice10AgentCallback? = null
        ): JSONObject {
            val cleaned = InputLengthGuard.clamp(
                ShortcutAliasStore.resolve(
                    CommandTemplateEngine.expandMacro(
                        VoiceCommandCleaner.cleanTranscript(rawGoal)
                    )
                ),
                400
            )
            ConversationTopicTracker.detectAndUpdate(cleaned)

            // 1. Instant offline reply check
            QuickReplyGenerator.tryInstantReply(cleaned)?.let { reply ->
                callback?.onStatusUpdate(FloatingOverlayUiState.speaking(reply))
                if (FocusModeController.shouldSpeakReply()) callback?.onSpeak(reply)
                return JSONObject().put("done", true).put("reply", reply).put("offline", true)
            }

            // 2. Fast offline action router (0.1s)
            if (FeatureFlags.offlineIntentRouterEnabled) {
                IntentRouter.tryFastRoute(cleaned)?.let { fast ->
                    val labelHi = ActionLabelLocalizer.toHindiLabel(fast.optString("action"))
                    callback?.onStatusUpdate(FloatingOverlayUiState.executing(labelHi))
                    callback?.onFastAction(fast)
                    return fast
                }
            }

            // 3. Safety check + full prompt build
            val safety = SafetyGuard.evaluate(cleaned, screenText)
            val prompt = PromptBuilder.buildUltraPrompt(
                context = context,
                goal = cleaned,
                screenText = screenText,
                historyJson = historyJson,
                recoveryEngine = recoveryEngine,
                otaRules = otaRules
            )
            callback?.onStatusUpdate(FloatingOverlayUiState.thinking("सोच रहा हूँ..."))
            callback?.onAiPromptReady(prompt, safety.level)

            return JSONObject()
                .put("done", false)
                .put("promptReady", true)
                .put("riskLevel", safety.level.name)
                .put("shouldBlock", safety.shouldBlockAutoTap)
        }
    }

    // ========================================================================
    // 62. DASHBOARD STATE BUILDER (FOR MAINACTIVITY UI)
    // ========================================================================
    object DashboardStateBuilder {

        fun build(
            context: Context?,
            otaVersion: Int,
            modelName: String,
            accessibilityEnabled: Boolean,
            overlayEnabled: Boolean,
            batteryPercent: Int = 100
        ): JSONObject {
            val hour = SimpleDateFormat("H", Locale.getDefault()).format(Date()).toIntOrNull() ?: 12
            val memoryCount = if (context != null) MemoryManager.getRecentHistory(context, 40).length() else 0
            return JSONObject()
                .put("greeting", GreetingGenerator.getGreeting(hour))
                .put("engine", "$ENGINE_NAME v$ENGINE_VERSION")
                .put("totalModules", 70)
                .put("otaVersion", otaVersion)
                .put("modelName", modelName)
                .put("accessibilityEnabled", accessibilityEnabled)
                .put("overlayEnabled", overlayEnabled)
                .put("batteryPercent", batteryPercent)
                .put("memoryItems", memoryCount)
                .put("topic", ConversationTopicTracker.getCurrentTopic().name)
                .put("banner", AccessibilityBannerAdvisor.buildBanner(accessibilityEnabled, overlayEnabled))
                .put("quickChips", QuickActionChips.getDefaultChipsJson())
        }
    }

    // ========================================================================
    // 63. FLOATING OVERLAY UI STATE MANAGER
    // ========================================================================
    object FloatingOverlayUiState {

        enum class Mode { IDLE, LISTENING, THINKING, EXECUTING, SPEAKING, WARNING, ERROR }

        data class OverlayState(
            val mode: Mode,
            val title: String,
            val subtitle: String,
            val accentHex: String,
            val pulseEnabled: Boolean
        )

        fun idle(): OverlayState = OverlayState(Mode.IDLE, "Voice10 तैयार है", "बोलने के लिए माइक दबाएँ", "#38BDF8", false)
        fun listening(hint: String = "सुन रहा हूँ..."): OverlayState = OverlayState(Mode.LISTENING, "सुन रहा हूँ", hint, "#22C55E", true)
        fun thinking(hint: String = "विचार कर रहा हूँ..."): OverlayState = OverlayState(Mode.THINKING, "समझ रहा हूँ", hint, "#A855F7", true)
        fun executing(stepText: String): OverlayState = OverlayState(Mode.EXECUTING, "काम जारी है", stepText, "#F59E0B", true)
        fun speaking(reply: String): OverlayState = OverlayState(Mode.SPEAKING, "जवाब", VoiceFormatter.cleanForSpeech(reply, 90), "#06B6D4", true)
        fun warning(msg: String): OverlayState = OverlayState(Mode.WARNING, "सुरक्षा सूचना", msg, "#EF4444", false)
        fun error(msg: String): OverlayState = OverlayState(Mode.ERROR, "त्रुटि", msg, "#DC2626", false)
    }

    // ========================================================================
    // 64. ADVANCED THEME PALETTE SYSTEM
    // ========================================================================
    object ThemePalette {

        data class Palette(
            val name: String,
            val backgroundHex: String,
            val surfaceHex: String,
            val primaryHex: String,
            val textPrimaryHex: String,
            val textSecondaryHex: String
        )

        val CYBER_DARK = Palette("Cyber Dark", "#0B0F19", "#151C2C", "#38BDF8", "#F8FAFC", "#94A3B8")
        val EMERALD_PRO = Palette("Emerald Pro", "#061412", "#0D2621", "#10B981", "#ECFDF5", "#6EE7B7")
        val ROYAL_GOLD = Palette("Royal Gold", "#120F0A", "#211B11", "#F59E0B", "#FFFBEB", "#FDE68A")
        val CLEAN_LIGHT = Palette("Clean Light", "#F8FAFC", "#FFFFFF", "#2563EB", "#0F172A", "#64748B")

        fun byName(name: String): Palette {
            return when (name.trim().lowercase()) {
                "emerald", "emerald pro" -> EMERALD_PRO
                "gold", "royal gold" -> ROYAL_GOLD
                "light", "clean light" -> CLEAN_LIGHT
                else -> CYBER_DARK
            }
        }
    }

    // ========================================================================
    // 65. VOICE VISUALIZER MATH (SMOOTH MIC WAVE BARS)
    // ========================================================================
    object VoiceVisualizerMath {

        fun computeBarHeights(rmsDb: Float, barCount: Int = 7): List<Float> {
            val normalized = ((rmsDb + 2f) / 12f).coerceIn(0.08f, 1.0f)
            val result = mutableListOf<Float>()
            val center = barCount / 2
            for (i in 0 until barCount) {
                val dist = abs(i - center).toFloat()
                val falloff = (1.0f - (dist * 0.16f)).coerceAtLeast(0.35f)
                result.add((normalized * falloff).coerceIn(0.10f, 1.0f))
            }
            return result
        }
    }

    // ========================================================================
    // 66. ONBOARDING & SETUP GUIDE (HINDI)
    // ========================================================================
    object OnboardingGuide {

        fun getStepsJson(): JSONArray {
            return JSONArray()
                .put(JSONObject().put("step", 1).put("title", "API Key जोड़ें").put("desc", "अपनी Gemini API Key सुरक्षित रूप से सेव करें।"))
                .put(JSONObject().put("step", 2).put("title", "Accessibility चालू करें").put("desc", "ताकि Voice10 स्क्रीन पढ़ सके और बटन दबा सके।"))
                .put(JSONObject().put("step", 3).put("title", "Overlay परमिशन दें").put("desc", "फ़्लोटिंग माइक पॉप-अप हर ऐप के ऊपर दिखने के लिए।"))
                .put(JSONObject().put("step", 4).put("title", "बैटरी No Restrictions करें").put("desc", "ताकि बैकग्राउंड में एजेंट कभी बंद न हो।"))
        }
    }

    // ========================================================================
    // 67. COMMAND HISTORY UI FORMATTER
    // ========================================================================
    object CommandHistoryFormatter {

        private val uiTimeFmt = SimpleDateFormat("hh:mm a", Locale.getDefault())

        fun formatForList(context: Context, limit: Int = 15): JSONArray {
            val raw = MemoryManager.getRecentHistory(context, limit)
            val out = JSONArray()
            for (i in raw.length() - 1 downTo 0) {
                val item = raw.optJSONObject(i) ?: continue
                val ts = item.optLong("ts", System.currentTimeMillis())
                val ok = item.optBoolean("ok", true)
                out.put(
                    JSONObject()
                        .put("time", uiTimeFmt.format(Date(ts)))
                        .put("user", item.optString("user", ""))
                        .put("ai", item.optString("ai", ""))
                        .put("badge", if (ok) "✅" else "⚠️")
                )
            }
            return out
        }
    }

    // ========================================================================
    // 68. QUICK ACTION CHIPS (1-TAP UI SHORTCUTS)
    // ========================================================================
    object QuickActionChips {

        fun getDefaultChipsJson(): JSONArray {
            return JSONArray()
                .put(JSONObject().put("label", "🔦 टॉर्च ऑन").put("command", "torch on"))
                .put(JSONObject().put("label", "🔇 म्यूट").put("command", "mute"))
                .put(JSONObject().put("label", "📺 यूट्यूब").put("command", "YouTube kholo"))
                .put(JSONObject().put("label", "⚙️ सेटिंग्स").put("command", "Settings kholo"))
                .put(JSONObject().put("label", "🏠 होम").put("command", "home"))
                .put(JSONObject().put("label", "↩️ बैक").put("command", "back"))
        }
    }

    // ========================================================================
    // 69. ACCESSIBILITY & OVERLAY BANNER ADVISOR
    // ========================================================================
    object AccessibilityBannerAdvisor {

        fun buildBanner(accessibilityEnabled: Boolean, overlayEnabled: Boolean): JSONObject {
            return when {
                !accessibilityEnabled && !overlayEnabled -> JSONObject()
                    .put("level", "CRITICAL")
                    .put("message", "Accessibility और Overlay दोनों बंद हैं। कृपया पहले इन्हें चालू करें।")
                !accessibilityEnabled -> JSONObject()
                    .put("level", "WARNING")
                    .put("message", "Accessibility Service बंद है — स्क्रीन कंट्रोल के लिए चालू करें।")
                !overlayEnabled -> JSONObject()
                    .put("level", "WARNING")
                    .put("message", "Floating Overlay बंद है — माइक पॉप-अप के लिए परमिशन दें।")
                else -> JSONObject()
                    .put("level", "OK")
                    .put("message", "सभी ज़रूरी परमिशन चालू हैं। Voice10 पूरी तरह तैयार है!")
            }
        }
    }

    // ========================================================================
    // 70. UNIFIED UI SNAPSHOT (1-CALL STATE FOR ENTIRE APP)
    // ========================================================================
    object UnifiedUiSnapshot {

        fun capture(
            context: Context?,
            themeName: String = "cyber dark",
            otaVersion: Int = 8,
            modelName: String = "gemini-3.5-flash-lite",
            accessibilityEnabled: Boolean = true,
            overlayEnabled: Boolean = true
        ): JSONObject {
            val palette = ThemePalette.byName(themeName)
            return JSONObject()
                .put("dashboard", DashboardStateBuilder.build(context, otaVersion, modelName, accessibilityEnabled, overlayEnabled))
                .put("theme", JSONObject()
                    .put("name", palette.name)
                    .put("bg", palette.backgroundHex)
                    .put("surface", palette.surfaceHex)
                    .put("primary", palette.primaryHex)
                    .put("text", palette.textPrimaryHex)
                )
                .put("onboarding", OnboardingGuide.getStepsJson())
                .put("health", HealthCheckReporter.generateStatusReport())
                .put("selfCheck", SelfDiagnosticRunner.runQuickCheck())
        }
    }

    // ========================================================================
    // 71. HAPTIC FEEDBACK PLANNER
    // ========================================================================
    object HapticFeedbackPlanner {

        enum class Pattern { CLICK, LISTENING, SUCCESS, WARNING, ERROR }

        fun getDurationMs(pattern: Pattern): Long {
            return when (pattern) {
                Pattern.CLICK -> 25L
                Pattern.LISTENING -> 45L
                Pattern.SUCCESS -> 70L
                Pattern.WARNING -> 110L
                Pattern.ERROR -> 160L
            }
        }

        fun getWaveform(pattern: Pattern): LongArray {
            return when (pattern) {
                Pattern.CLICK -> longArrayOf(0, 20)
                Pattern.LISTENING -> longArrayOf(0, 35, 40, 35)
                Pattern.SUCCESS -> longArrayOf(0, 50, 40, 80)
                Pattern.WARNING -> longArrayOf(0, 90, 60, 90)
                Pattern.ERROR -> longArrayOf(0, 120, 50, 120, 50, 120)
            }
        }
    }

    // ========================================================================
    // 72. SPEECH QUEUE MANAGER (FIFO TTS)
    // ========================================================================
    object SpeechQueueManager {

        private const val MAX_ITEMS = 12
        private val queue = ArrayDeque<String>()

        @Synchronized
        fun enqueue(text: String): Boolean {
            val clean = VoiceFormatter.cleanForSpeech(text)
            if (clean.isBlank() || queue.size >= MAX_ITEMS) return false
            queue.addLast(clean)
            return true
        }

        @Synchronized
        fun pollNext(): String? = if (queue.isNotEmpty()) queue.removeFirst() else null

        @Synchronized
        fun size(): Int = queue.size

        @Synchronized
        fun clear() = queue.clear()
    }

    // ========================================================================
    // 73. STORAGE QUOTA GUARD
    // ========================================================================
    object StorageQuotaGuard {

        private const val MAX_SAFE_BYTES = 512_000L // 500 KB

        fun isWithinLimit(rawData: String): Boolean {
            return rawData.toByteArray(Charsets.UTF_8).size.toLong() <= MAX_SAFE_BYTES
        }

        fun trimIfNeeded(rawJsonArray: JSONArray, maxItems: Int): JSONArray {
            if (rawJsonArray.length() <= maxItems) return rawJsonArray
            val trimmed = JSONArray()
            val start = rawJsonArray.length() - maxItems
            for (i in start until rawJsonArray.length()) {
                trimmed.put(rawJsonArray.get(i))
            }
            return trimmed
        }
    }

    // ========================================================================
    // 74. QUICK OFFLINE MATH EVALUATOR
    // ========================================================================
    object QuickMathEvaluator {

        private val MATH_REGEX = Regex("""(\d+(?:\.\d+)?)\s*([+\-*/x×÷])\s*(\d+(?:\.\d+)?)""")

        fun tryEvaluate(input: String): String? {
            val match = MATH_REGEX.find(input.trim()) ?: return null
            val a = match.groupValues[1].toDoubleOrNull() ?: return null
            val op = match.groupValues[2]
            val b = match.groupValues[3].toDoubleOrNull() ?: return null
            val result = when (op) {
                "+" -> a + b
                "-" -> a - b
                "*", "x", "×" -> a * b
                "/", "÷" -> if (b != 0.0) a / b else return "शून्य से भाग नहीं दिया जा सकता।"
                else -> return null
            }
            val formatted = if (result % 1.0 == 0.0) result.toLong().toString() else String.format(Locale.US, "%.2f", result)
            return "इसका जवाब $formatted है।"
        }
    }

    // ========================================================================
    // 75. DATE & TIME OFFLINE RESPONDER
    // ========================================================================
    object DateTimeResponder {

        fun tryAnswer(rawInput: String): String? {
            val q = IntentRouter.normalize(rawInput)
            val now = Date()
            return when {
                q.contains("kitne baje") || q.contains("time kya") || q.contains("समय क्या") || q == "time" -> {
                    val fmt = SimpleDateFormat("hh:mm a", Locale.getDefault())
                    "अभी ${fmt.format(now)} बज रहे हैं।"
                }
                q.contains("aaj ki tarikh") || q.contains("date kya") || q.contains("तारीख क्या") || q == "date" -> {
                    val fmt = SimpleDateFormat("dd MMMM yyyy", Locale.getDefault())
                    "आज की तारीख ${fmt.format(now)} है।"
                }
                else -> null
            }
        }
    }

    // ========================================================================
    // 76. DEVICE PROFILE HELPER
    // ========================================================================
    object DeviceProfileHelper {

        data class Profile(val width: Int, val height: Int, val isCompact: Boolean, val safeMaxPromptChars: Int)

        fun build(widthPx: Int, heightPx: Int): Profile {
            val compact = widthPx <= 720
            val maxPrompt = if (compact) 2400 else 3200
            return Profile(widthPx.coerceAtLeast(320), heightPx.coerceAtLeast(480), compact, maxPrompt)
        }
    }

    // ========================================================================
    // 77. PERMISSION CHECKLIST
    // ========================================================================
    object PermissionChecklist {

        fun buildJson(
            hasMic: Boolean,
            hasAccessibility: Boolean,
            hasOverlay: Boolean,
            hasInternet: Boolean = true
        ): JSONArray {
            return JSONArray()
                .put(JSONObject().put("name", "Microphone").put("granted", hasMic))
                .put(JSONObject().put("name", "Accessibility").put("granted", hasAccessibility))
                .put(JSONObject().put("name", "Overlay").put("granted", hasOverlay))
                .put(JSONObject().put("name", "Internet").put("granted", hasInternet))
        }
    }

    // ========================================================================
    // 78. STEP PROGRESS TRACKER
    // ========================================================================
    object StepProgressTracker {

        @Volatile private var currentStep: Int = 0
        @Volatile private var totalSteps: Int = 1

        fun start(estimatedTotal: Int) {
            currentStep = 0
            totalSteps = estimatedTotal.coerceAtLeast(1)
        }

        fun advance(step: Int) {
            currentStep = step.coerceAtLeast(0)
        }

        fun getPercent(): Int {
            return ((currentStep.toDouble() / totalSteps.toDouble()) * 100.0).toInt().coerceIn(0, 100)
        }

        fun reset() {
            currentStep = 0
            totalSteps = 1
        }
    }

    // ========================================================================
    // 79. THEME PREFERENCE STORE
    // ========================================================================
    object ThemePreferenceStore {

        private const val PREF_NAME = "voice10_theme_prefs"
        private const val KEY_THEME = "selected_theme"

        fun saveTheme(context: Context, themeName: String) {
            try {
                context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                    .edit().putString(KEY_THEME, themeName.trim()).apply()
            } catch (_: Exception) {}
        }

        fun loadTheme(context: Context): String {
            return try {
                context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                    .getString(KEY_THEME, "Cyber Dark") ?: "Cyber Dark"
            } catch (_: Exception) {
                "Cyber Dark"
            }
        }
    }

    // ========================================================================
    // 80. MASTER EXPORT BUILDER (1-CALL BACKUP JSON)
    // ========================================================================
    object MasterExportBuilder {

        fun exportSnapshot(context: Context?): JSONObject {
            return JSONObject()
                .put("manifest", SuiteManifest.getSummaryJson())
                .put("health", HealthCheckReporter.generateStatusReport())
                .put("selfCheck", SelfDiagnosticRunner.runQuickCheck())
                .put("errors", ErrorFrequencyTracker.toJson())
                .put("memoryCount", if (context != null) MemoryManager.getRecentHistory(context, 40).length() else 0)
                .put("progressPercent", StepProgressTracker.getPercent())
                .put("speechQueueSize", SpeechQueueManager.size())
                .put("exportedAtMs", System.currentTimeMillis())
        }
    }
}
