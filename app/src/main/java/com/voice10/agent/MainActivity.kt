package com.voice10.agent

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.ViewGroup
import android.widget.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private val prefsName = "voice10_prefs"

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
        setContentView(scroll)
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
