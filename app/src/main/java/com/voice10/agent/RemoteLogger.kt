package com.voice10.agent
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

object RemoteLogger {
    const val TOPIC_URL = "https://ntfy.sh/voice10_live_log_2026"
    fun send(tag: String, message: String) {
        thread(isDaemon = true) {
            try {
                val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
                val body = "[$time] [$tag] $message"
                val conn = URL(TOPIC_URL).openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.connectTimeout = 5000
                conn.readTimeout = 5000
                conn.doOutput = true
                conn.setRequestProperty("Title", "Voice10: $tag")
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                conn.responseCode
                conn.disconnect()
            } catch (_: Exception) {}
        }
    }
}
