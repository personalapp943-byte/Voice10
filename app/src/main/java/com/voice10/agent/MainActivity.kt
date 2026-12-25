package com.voice10.agent

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.widget.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private val prefsName = "voice10_prefs"
    private val logHandler = Handler(Looper.getMainLooper())
    private var logRunnable: Runnable? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences(prefsName, MODE_PRIVATE)
        val savedKey = prefs.getString("gemini_api_key", "") ?: ""

        val pkgInfo = try { packageManager.getPackageInfo(packageName, 0) } catch (_: Exception) { null }
        val fmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
        val firstInstallStr = pkgInfo?.firstInstallTime?.let { fmt.format(Date(it)) } ?: "Unknown"
        val lastUpdateStr = pkgInfo?.lastUpdateTime?.let { fmt.format(Date(it)) } ?: "Unknown"
        val appVerName = pkgInfo?.versionName ?: "1.0"
        val appVerCode = pkgInfo?.longVersionCode?.toString() ?: "1"

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#0B0F19"))
            isFillViewport = true
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 48, 40, 48)
        }
        scroll.addView(root)

        root.addView(TextView(this).apply {
            text = "⚡ Voice10 Ultra"
            textSize = 26f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#38BDF8"))
        })
        root.addView(TextView(this).apply {
            text = "App v$appVerName (Build #$appVerCode) • Engine v${Voice10UltraSuite.ENGINE_VERSION} • OTA: v${OtaConfig.version}"
            textSize = 12f
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(0, 6, 0, 24)
        })

        val statusCard = card("#151C2C", "#22C55E")
        val statusTitle = TextView(this).apply {
            text = if (savedKey.isNotBlank()) "✅ अपडेट सुरक्षित है (API Key सेव मिली!)" else "🔑 कृपया अपनी Gemini API Key जोड़ें"
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#F8FAFC"))
        }
        statusCard.addView(statusTitle)
        root.addView(statusCard)
        space(root, 18)

        val infoCard = card("#151C2C", "#38BDF8")
        infoCard.addView(TextView(this).apply {
            text = "🕒 इंस्टॉल और अपडेट जानकारी"
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#38BDF8"))
        })
        infoCard.addView(TextView(this).apply {
            text = "वर्शन: v$appVerName (Build #$appVerCode)\nपहली बार इंस्टॉल: $firstInstallStr\nआख़िरी अपडेट: $lastUpdateStr"
            textSize = 12f
            setTextColor(Color.parseColor("#E2E8F0"))
            setPadding(0, 10, 0, 0)
            setLineSpacing(6f, 1.0f)
        })
        root.addView(infoCard)
        space(root, 18)

        val apiCard = card("#151C2C", "#334155")
        val apiInput = EditText(this).apply {
            hint = "AIzaSy..."
            setHintTextColor(Color.parseColor("#64748B"))
            setTextColor(Color.parseColor("#F8FAFC"))
            setText(savedKey)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setBackgroundColor(Color.parseColor("#0B0F19"))
            setPadding(28, 24, 28, 24)
        }
        apiCard.addView(apiInput)
        space(apiCard, 16)
        apiCard.addView(btn("SAVE API KEY", "#0EA5E9") {
            val key = apiInput.text.toString().trim()
            if (key.isNotEmpty()) {
                prefs.edit().putString("gemini_api_key", key).apply()
                Toast.makeText(this, "✅ API Key सेव हो गई!", Toast.LENGTH_SHORT).show()
                statusTitle.text = "✅ अपडेट सुरक्षित है (API Key सेव मिली!)"
            }
        })
        root.addView(apiCard)
        space(root, 18)

        val ctrlCard = card("#151C2C", "#334155")
        ctrlCard.addView(btn("1. ENABLE ACCESSIBILITY SERVICE", "#334155") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) })
        space(ctrlCard, 12)
        ctrlCard.addView(btn("2. ALLOW OVERLAY PERMISSION", "#334155") { startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))) })
        space(ctrlCard, 12)
        ctrlCard.addView(btn("3. START VOICE10 OVERLAY", "#10B981") { startService(Intent(this, FloatingOverlayService::class.java)) })
        space(ctrlCard, 12)
        ctrlCard.addView(btn("STOP OVERLAY", "#EF4444") { stopService(Intent(this, FloatingOverlayService::class.java)) })
        space(ctrlCard, 12)
        ctrlCard.addView(btn("CLEAR AI TASK MEMORY", "#475569") { Voice10UltraSuite.MemoryManager.clearAll(this) })
        root.addView(ctrlCard)
        space(root, 18)

        // Google Voice Access Quick Guide + Expandable Full Guide
        val guideCard = card("#151C2C", "#A855F7")
        guideCard.addView(TextView(this).apply {
            text = "🎤 Google Voice Access कमांड्स (रेडी!)"
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#C084FC"))
        })
        guideCard.addView(TextView(this).apply {
            text = "• नंबर / ग्रिड: 'numbers', 'click 3', 'grid 5'\n" +
                   "• नेविगेशन: 'back', 'home', 'recents', 'notifications'\n" +
                   "• जेस्चर: 'scroll down/up', 'double click', 'long click'\n" +
                   "• सिस्टम: 'torch on/off', 'volume up/down', 'vibrate'\n" +
                   "• इमरजेंसी स्टॉप: 'रुक जाओ' या 'stop'"
            textSize = 12f
            setTextColor(Color.parseColor("#E2E8F0"))
            setPadding(0, 10, 0, 0)
            setLineSpacing(5f, 1.0f)
        })
        space(guideCard, 16)

        val fullGuidePanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(24, 24, 24, 24)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#0B0F19"))
                cornerRadius = 20f
                setStroke(2, Color.parseColor("#38BDF8"))
            }
        }
        fullGuidePanel.addView(TextView(this).apply {
            text = "🚀 इस्तेमाल कैसे करें (Step-by-Step):\n" +
                   "1. अपनी Gemini API Key डालें और SAVE दबाएँ।\n" +
                   "2. Accessibility Service और Overlay Permission चालू करें।\n" +
                   "3. 'START VOICE10 OVERLAY' दबाएँ — एक छोटा बार स्क्रीन पर दिखेगा।\n" +
                   "4. उस बार में लिखें या बोलें (जैसे: 'YouTube खोलो' या 'numbers')।\n" +
                   "5. काम करते समय वह बार अपने-आप छुप जाएगा और काम होने पर वापस आ जाएगा!\n\n" +
                   "⚡ Voice10 Ultra क्या-क्या कर सकता है:\n" +
                   "• स्क्रीन के बटन/आइकन टैप करना (ऑफ़लाइन नंबर/ग्रिड से भी)\n" +
                   "• YouTube पर वीडियो खोजना, WhatsApp/SMS भेजना, Call लगाना\n" +
                   "• Alarm, Timer, Calendar सेट करना, Maps व Google Search\n" +
                   "• Torch on/off, Volume up/down, Vibrate, Wi-Fi/Bluetooth सेटिंग्स\n" +
                   "• बिना इंटरनेट/API के तुरंत जवाब, गणित और समय-तारीख बताना\n" +
                   "• 'रुक जाओ' या 'stop' बोलकर तुरंत किसी भी काम को रोकना\n" +
                   "• नीचे Live Activity Log में हर स्टेप व एरर को लाइव देखना व कॉपी करना!"
            textSize = 12f
            setTextColor(Color.parseColor("#CBD5E1"))
            setLineSpacing(6f, 1.0f)
        })
        val guideToggleBtn = btn("📖 पूरी गाइड और फ़ीचर देखें (टैप करें)", "#7E22CE") {}
        guideToggleBtn.setOnClickListener {
            if (fullGuidePanel.visibility == View.GONE) {
                fullGuidePanel.visibility = View.VISIBLE
                guideToggleBtn.text = "🔼 गाइड बंद करें"
            } else {
                fullGuidePanel.visibility = View.GONE
                guideToggleBtn.text = "📖 पूरी गाइड और फ़ीचर देखें (टैप करें)"
            }
        }
        guideCard.addView(guideToggleBtn)
        space(guideCard, 12)
        guideCard.addView(fullGuidePanel)
        root.addView(guideCard)
        space(root, 18)

        val ntfyCard = card("#151C2C", "#10B981")
        ntfyCard.addView(TextView(this).apply { text = "📡 लाइव ऑनलाइन लॉग (ntfy.sh)"; textSize = 13f; setTypeface(null, Typeface.BOLD); setTextColor(Color.parseColor("#34D399")) })
        ntfyCard.addView(btn("📋 COPY NTFY LOG LINK", "#059669") {
            val cb = getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cb.setPrimaryClip(android.content.ClipData.newPlainText("Voice10 Log", RemoteLogger.TOPIC_URL))
            Toast.makeText(this, "✅ कॉपी हो गया!", Toast.LENGTH_SHORT).show()
            RemoteLogger.send("TEST", "Copy button clicked!")
        })
        root.addView(ntfyCard); space(root, 18)
        // Live Activity Log Card
        val logCard = card("#151C2C", "#10B981")
        logCard.addView(TextView(this).apply {
            text = "📡 लाइव एक्टिविटी लॉग (Real-Time)"
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#34D399"))
        })
        val logText = TextView(this).apply {
            text = "लॉग लोड हो रहा है..."
            textSize = 11f
            setTextColor(Color.parseColor("#CBD5E1"))
            setPadding(16, 16, 16, 16)
            setBackgroundColor(Color.parseColor("#0B0F19"))
            typeface = Typeface.MONOSPACE
        }
        space(logCard, 12)
        logCard.addView(logText)
        space(logCard, 12)
        val logBtnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        logBtnRow.addView(btn("COPY LOG", "#0284C7") {
            val cb = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cb.setPrimaryClip(ClipData.newPlainText("Voice10 Log", logText.text))
            Toast.makeText(this, "✅ लॉग कॉपी हो गया!", Toast.LENGTH_SHORT).show()
        }.apply { layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = 8 } })
        logBtnRow.addView(btn("CLEAR LOG", "#475569") {
            Voice10UltraSuite.Diagnostics.clear()
            logText.text = "कोई नई एक्टिविटी नहीं।"
        }.apply { layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = 8 } })
        logCard.addView(logBtnRow)
        root.addView(logCard)

        setContentView(scroll)

        logRunnable = object : Runnable {
            override fun run() {
                try {
                    val dump = Voice10UltraSuite.Diagnostics.dumpText()
                    logText.text = if (dump.isBlank()) "कोई नई एक्टिविटी नहीं।" else dump
                } catch (_: Exception) {}
                logHandler.postDelayed(this, 1000L)
            }
        }
        logHandler.post(logRunnable!!)
    }

    override fun onDestroy() {
        super.onDestroy()
        logRunnable?.let { logHandler.removeCallbacks(it) }
    }

    private fun card(bg: String, stroke: String) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(32, 32, 32, 32)
        background = GradientDrawable().apply { setColor(Color.parseColor(bg)); cornerRadius = 28f; setStroke(2, Color.parseColor(stroke)) }
    }

    private fun btn(label: String, bg: String, onClick: () -> Unit) = Button(this).apply {
        text = label; setTextColor(Color.WHITE); setTypeface(null, Typeface.BOLD); isAllCaps = false
        background = GradientDrawable().apply { setColor(Color.parseColor(bg)); cornerRadius = 20f }
        setOnClickListener { onClick() }
    }

    private fun space(p: LinearLayout, h: Int) {
        p.addView(Space(this).apply { layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, h) })
    }
}
