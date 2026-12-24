
package com.voice10.agent

import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

class GeminiAgent(private val apiKey: String) {

    // Persistent Stuck Recovery Engine from your 80-module Voice10UltraSuite
    private val recoveryEngine = Voice10UltraSuite.StuckRecoveryEngine()

    fun resetSession() {
        recoveryEngine.reset()
        Voice10UltraSuite.Diagnostics.record("SESSION", "Recovery engine reset")
    }

    fun decideNextAction(
        goal: String,
        screenText: String,
        historyJson: String,
        memoryContext: String = ""
    ): JSONObject {
        val startMs = System.currentTimeMillis()
        val cleanGoal = Voice10UltraSuite.VoiceCommandCleaner.cleanTranscript(
            Voice10UltraSuite.CommandTemplateEngine.expandMacro(goal)
        )

        // 1. Offline Instant Reply / Math / Date-Time (0.01s, Zero API)
        Voice10UltraSuite.QuickReplyGenerator.tryInstantReply(cleanGoal)?.let { reply ->
            Voice10UltraSuite.Diagnostics.record("OFFLINE_REPLY", reply, System.currentTimeMillis() - startMs)
            return JSONObject().put("done", true).put("reply", reply).put("offline", true)
        }
        Voice10UltraSuite.QuickMathEvaluator.tryEvaluate(cleanGoal)?.let { reply ->
            return JSONObject().put("done", true).put("reply", reply).put("offline", true)
        }
        Voice10UltraSuite.DateTimeResponder.tryAnswer(cleanGoal)?.let { reply ->
            return JSONObject().put("done", true).put("reply", reply).put("offline", true)
        }

        // 2. Fast Offline Intent Router (0.1s, Zero API)
        if (Voice10UltraSuite.FeatureFlags.offlineIntentRouterEnabled) {
            Voice10UltraSuite.IntentRouter.tryFastRoute(cleanGoal)?.let { fast ->
                Voice10UltraSuite.Diagnostics.record("FAST_ROUTE", fast.optString("action"), System.currentTimeMillis() - startMs)
                return fast
            }
        }

        // 3. Safety Guard Risk Check
        val safety = Voice10UltraSuite.SafetyGuard.evaluate(cleanGoal, screenText)
        if (safety.shouldBlockAutoTap && safety.level == Voice10UltraSuite.SafetyGuard.RiskLevel.CRITICAL) {
            Voice10UltraSuite.Diagnostics.record("SAFETY_BLOCK", safety.matchedKeywords.joinToString(), isError = true)
            return JSONObject().put("done", true).put("reply", safety.userMessageHi)
        }

        // 4. Smart Hints from Voice10UltraSuite (Popup + Recovery + App Profile + Workflow Plan)
        val compressedScreen = Voice10UltraSuite.ScreenParser.summarizeScreen(screenText, 2800)
        val recoveryHint = recoveryEngine.recordScreen(compressedScreen)
        val popupHint = Voice10UltraSuite.PopupDetector.detectHint(compressedScreen)
        val appHint = Voice10UltraSuite.AppProfileRegistry.getHintForGoalOrScreen(cleanGoal, compressedScreen)
        val plan = Voice10UltraSuite.WorkflowPlanner.suggestPlan(cleanGoal)
        val planBlock = if (plan != null) {
            "\nWORKFLOW PLAN (${plan.name}):\n${plan.stepsHint.joinToString("\n")}\n"
        } else {
            ""
        }

        val model = OtaConfig.geminiModel.ifBlank { "gemini-3.5-flash-lite" }
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")

        val prompt = """
            You are Voice10 (${Voice10UltraSuite.ENGINE_NAME} v${Voice10UltraSuite.ENGINE_VERSION}), an ALL-IN-ONE Android Phone Voice Agent.
            Complete the user's goal step-by-step using the available actions.
            ${if (OtaConfig.systemRules.isNotBlank()) "\nOTA BRAIN RULES (Follow strictly):\n${OtaConfig.systemRules}\n" else ""}
            $planBlock$appHint$recoveryHint$popupHint${safety.promptWarning}

            IMPORTANT COORDINATE RULE:
            The screen items below include their exact [x,y] center coordinates in the format:
            Label [x,y] | Label2 [x,y]
            When clicking a button, icon, or item visible on screen, PREFER using {"action":"tap","x":123,"y":456} with those exact [x,y] coordinates!

            Available actions (return STRICT JSON ONLY, no markdown, no extra text):
            - {"action": "tap", "x": "215", "y": "1440"}
            - {"action": "click", "text": "Search"}
            - {"action": "doubleclick", "text": "Photo"}
            - {"action": "longclick", "text": "Message"}
            - {"action": "swipe", "x1": "360", "y1": "1200", "x2": "360", "y2": "400", "ms": "350"}
            - {"action": "scroll", "dir": "down"}
            - {"action": "open", "app": "YouTube"}
            - {"action": "numbers"}
            - {"action": "clicknum", "n": "3"}
            - {"action": "grid"} (ONLY to show 3x3 grid overlay when user says grid/show grid)
            - {"action": "grid", "cell": "5"} (ONLY when user says grid <number> 1-9)
            - {"action": "type", "text": "Hello"}
            - {"action": "sys", "name": "back"}
            - {"action": "sys", "name": "home"}
            - {"action": "sys", "name": "recents"}
            - {"action": "sys", "name": "notifications"}
            - {"action": "torch", "on": "1"}
            - {"action": "volume", "dir": "up"}
            - {"action": "ringer", "mode": "vibrate"}
            - {"action": "battery"}
            - {"action": "info"}
            - {"action": "youtube", "q": "Aaj Tak Live"}
            - {"action": "whatsapp", "num": "9876543210", "text": "Hello"}
            - {"action": "sms", "num": "9876543210", "text": "Hello"}
            - {"action": "call", "num": "9876543210"}
            - {"action": "map", "q": "Bhopal"}
            - {"action": "google", "q": "Weather today"}
            - {"action": "url", "link": "https://google.com"}
            - {"action": "camera"}
            - {"action": "gallery"}
            - {"action": "alarm", "h": "7", "m": "30", "label": "Wake up"}
            - {"action": "timer", "sec": "60"}
            - {"action": "calendar", "title": "Meeting"}
            - {"action": "settings", "page": "wifi"}
            - {"action": "clip", "text": "Hello"}
            - {"action": "speak", "text": "Namaste"}
            - {"action": "toast", "msg": "Done"}
            - {"action": "wait", "ms": "1200"}
            - {"done": true, "reply": "Short Hinglish summary of what was completed"}

            LONG-TERM TASK MEMORY:
            $memoryContext

            Current User Goal: $cleanGoal
            Current Screen: $compressedScreen
            Previous Steps Taken: $historyJson

            Decide the SINGLE best next action. Return ONLY valid JSON.
        """.trimIndent()

        // 5. Rate Limiter + API Call
        val waitMs = Voice10UltraSuite.RateLimiter.getWaitTimeBeforeNextCallMs()
        if (waitMs > 0) try { Thread.sleep(waitMs) } catch (_: Exception) {}
        Voice10UltraSuite.RateLimiter.markCallStarted()

        val body = JSONObject().put(
            "contents", JSONArray().put(
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))
            )
        )

        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("x-goog-api-key", apiKey.trim())
            doOutput = true
            connectTimeout = 15000
            readTimeout = 20000
        }

        OutputStreamWriter(conn.outputStream).use { it.write(body.toString()) }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val response = stream.bufferedReader().readText()

        if (code !in 200..299) {
            Voice10UltraSuite.ErrorFrequencyTracker.recordError("HTTP_$code")
            Voice10UltraSuite.Diagnostics.record("HTTP_ERR", "HTTP $code", System.currentTimeMillis() - startMs, isError = true)
            return JSONObject()
                .put("done", false)
                .put("error", true)
                .put("reply", Voice10UltraSuite.SmartRetryBackoff.describeHttpErrorHi(code))
        }

        val rawText = JSONObject(response)
            .getJSONArray("candidates").getJSONObject(0)
            .getJSONObject("content").getJSONArray("parts")
            .getJSONObject(0).getString("text").trim()

        val parsed = Voice10UltraSuite.TextSanitizer.extractJsonObject(rawText)
            ?: JSONObject().put("done", true).put("reply", Voice10UltraSuite.VoiceFormatter.cleanForSpeech(rawText))

        // 6. Prevent blind repeated action when stuck
        if (!parsed.optBoolean("done", false) && recoveryEngine.isRepeatingAction(parsed)) {
            Voice10UltraSuite.Diagnostics.record("ANTI_LOOP", "Blocked duplicate action, switching to scroll down")
            return JSONObject().put("action", "scroll").put("dir", "down")
        }

        Voice10UltraSuite.Diagnostics.record("AI_ACTION", parsed.optString("action", "done"), System.currentTimeMillis() - startMs)
        return parsed
    }
}
