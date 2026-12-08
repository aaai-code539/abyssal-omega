package com.abyssalomega.bridge

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.os.Build
import android.os.Bundle
import androidx.core.app.NotificationCompat
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.concurrent.Executors

class OmegaNotificationListener : NotificationListenerService() {
    companion object {
        const val PREFS = "omega_bridge"
        const val KEY_ENABLED = "auto_analyze"
        private const val KEY_RECENT = "recent_messages"
        private const val CHANNEL = "omega_analysis"
        private const val API = "https://abyssal-omega-api.onrender.com/api/analyze"
        private val executor = Executors.newSingleThreadExecutor()
    }

    override fun onCreate() {
        super.onCreate()
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "OMEGA 분석 결과", NotificationManager.IMPORTANCE_DEFAULT))
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName != "com.kakao.talk") return
        val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_ENABLED, false)) return

        val extras: Bundle = sbn.notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        if (text.isBlank() || text == "새로운 메시지가 도착했습니다.") return

        val message = if (title.isBlank()) text else "$title: $text"
        val fingerprint = message.hashCode().toString()
        if (prefs.getString("last_fingerprint", "") == fingerprint) return
        prefs.edit().putString("last_fingerprint", fingerprint).apply()

        val history = prefs.getString(KEY_RECENT, "").orEmpty()
        val updated = (history.lines().filter { it.isNotBlank() } + message).takeLast(10).joinToString("\n")
        prefs.edit().putString(KEY_RECENT, updated).apply()

        executor.execute { analyzeAndNotify(message, updated, title) }
    }

    private fun analyzeAndNotify(message: String, context: String, source: String) {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(API).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20000
                readTimeout = 90000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            val savedMemory = getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("debate_memory_json", "").orEmpty()
            val enrichedContext = buildString {
                if (savedMemory.isNotBlank()) append("구조화된 장기 논쟁 기억(JSON):\n").append(savedMemory.take(7000)).append("\n\n")
                append("최근 카카오톡 알림 기록:").append("\n").append(context)
            }.take(11500)
            val body = JSONObject()
                .put("statement", message)
                .put("context", enrichedContext)
                .put("intensity", "날카롭고 압축적으로")
                .put("length", "상세하게")
                .put("speechLevel", getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("speech_level", "반말"))
                .toString()
            connection.outputStream.use { it.write(body.toByteArray(StandardCharsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val response = stream.bufferedReader().use { it.readText() }
            val json = JSONObject(response)
            val result = if (code in 200..299) json.optString("result", "OMEGA 응답이 비어 있어.") else json.optString("error", "분석 요청 실패 ($code)")
            showResult(result)
            updateStructuredMemory(message, source)
        } catch (e: Exception) {
            showResult("OMEGA 연결 실패: ${e.message ?: "네트워크 오류"}")
        } finally {
            connection?.disconnect()
        }
    }


    private fun updateStructuredMemory(message: String, source: String) {
        var connection: HttpURLConnection? = null
        try {
            val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val existing = prefs.getString("debate_memory_json", "").orEmpty()
            connection = (URL("https://abyssal-omega-api.onrender.com/api/memory/update").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15000
                readTimeout = 60000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            val payload = JSONObject()
                .put("memory", existing.take(17000))
                .put("message", message.take(4000))
                .put("source", source.take(160))
                .toString()
            connection.outputStream.use { it.write(payload.toByteArray(StandardCharsets.UTF_8)) }
            if (connection.responseCode in 200..299) {
                val response = connection.inputStream.bufferedReader().use { it.readText() }
                val memory = JSONObject(response).optJSONObject("memory") ?: return
                prefs.edit().putString("debate_memory_json", memory.toString()).apply()
            }
        } catch (_: Exception) {
            // Keep the last successfully saved local memory if an update fails.
        } finally {
            connection?.disconnect()
        }
    }

    private fun showResult(result: String) {
        val copyIntent = Intent(this, CopyResultReceiver::class.java).putExtra(CopyResultReceiver.EXTRA_TEXT, result)
        val pending = PendingIntent.getBroadcast(this, result.hashCode(), copyIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("ABYSSAL OMEGA 분석 완료")
            .setContentText(result.replace('\n', ' ').take(110))
            .setStyle(NotificationCompat.BigTextStyle().bigText(result.take(3500)))
            .addAction(android.R.drawable.ic_menu_copy, "답변 복사", pending)
            .setAutoCancel(true)
            .build()
        getSystemService(NotificationManager::class.java).notify(result.hashCode(), notification)
    }
}
