package com.abyssalomega.bridge
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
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
        const val KEY_ROOM_MEMORIES = "debate_memory_rooms_json"
        const val KEY_ROOM_HISTORY = "recent_room_messages_json"
        private const val KEY_LAST_NOTIFICATION = "last_notification_by_room_json"
        private const val CHANNEL = "omega_analysis"
        private const val API = "https://abyssal-omega-api.onrender.com/api/analyze"
        private const val MEMORY_API = "https://abyssal-omega-api.onrender.com/api/memory/update"
        private val executor = Executors.newSingleThreadExecutor()
    }
    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "OMEGA 분석 결과", NotificationManager.IMPORTANCE_DEFAULT))
    }
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName != "com.kakao.talk") return
        val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_ENABLED, false)) return
        val extras: Bundle = sbn.notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val conversationTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()?.takeIf { it.isNotBlank() }
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        if (text.isBlank() || text == "새로운 메시지가 도착했습니다.") return
        val roomName = conversationTitle.ifBlank { title }.ifBlank { "식별 불가 대화방" }
        val keySource = if (roomName == "식별 불가 대화방") (sbn.groupKey ?: sbn.tag ?: sbn.key) else roomName
        val roomId = "room_" + Integer.toHexString(keySource.lowercase().hashCode())
        val lastByRoom = readJson(prefs.getString(KEY_LAST_NOTIFICATION, null))
        val identity = sbn.key + ":" + sbn.postTime
        if (lastByRoom.optString(roomId) == identity) return
        lastByRoom.put(roomId, identity)
        val message = if (title.isBlank() || title == roomName) text else "$title: $text"
        val histories = readJson(prefs.getString(KEY_ROOM_HISTORY, null))
        val previous = safeArray(histories, roomId)
        val lines = mutableListOf<String>()
        if (previous != null) for (i in 0 until previous.length()) lines.add(previous.optString(i))
        lines.add(message)
        val next = org.json.JSONArray()
        lines.takeLast(10).forEach { next.put(it) }
        histories.put(roomId, next)
        prefs.edit().putString(KEY_LAST_NOTIFICATION, lastByRoom.toString())
            .putString(KEY_ROOM_HISTORY, histories.toString()).apply()
        executor.execute { analyzeAndNotify(message, lines.takeLast(10).joinToString("\n"), roomId, roomName) }
    }
    private fun analyzeAndNotify(message: String, context: String, roomId: String, roomName: String) {
        var connection: HttpURLConnection? = null
        try {
            val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val rooms = readJson(prefs.getString(KEY_ROOM_MEMORIES, null))
            val savedMemory = rooms.optJSONObject(roomId)?.optJSONObject("memory")?.toString().orEmpty()
            val enriched = buildString {
                append("현재 대화방: ").append(roomName).append("\n")
                if (savedMemory.isNotBlank()) append("이 대화방의 구조화 장기 기억(JSON):\n").append(savedMemory.take(6500)).append("\n\n")
                append("이 대화방의 최근 카카오톡 알림 기록:\n").append(context)
            }.take(3500)
            connection = (URL(API).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"; connectTimeout = 20000; readTimeout = 90000; doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            val body = JSONObject().put("statement", message).put("context", enriched)
                .put("intensity", "날카롭고 압축적으로").put("length", "상세하게")
                .put("speechLevel", prefs.getString("speech_level", "반말")).toString()
            connection.outputStream.use { it.write(body.toByteArray(StandardCharsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val json = JSONObject(stream.bufferedReader().use { it.readText() })
            val result = if (code in 200..299) json.optString("result", "OMEGA 응답이 비어 있어.") else json.optString("error", "분석 요청 실패 ($code)")
            showResult(result, roomName)
            if (code in 200..299) updateStructuredMemory(message, roomId, roomName)
        } catch (e: Exception) {
            showResult("OMEGA 연결 실패: ${e.message ?: "네트워크 오류"}", roomName)
        } finally { connection?.disconnect() }
    }
    private fun updateStructuredMemory(message: String, roomId: String, roomName: String) {
        var connection: HttpURLConnection? = null
        try {
            val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val rooms = readJson(prefs.getString(KEY_ROOM_MEMORIES, null))
            val existing = safeObject(safeObject(rooms, roomId), "memory")?.toString().orEmpty()
            connection = (URL(MEMORY_API).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"; connectTimeout = 15000; readTimeout = 60000; doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            val payload = JSONObject().put("memory", existing.take(6000))
                .put("message", message.take(2500)).put("source", roomName.take(160)).toString()
            connection.outputStream.use { it.write(payload.toByteArray(StandardCharsets.UTF_8)) }
            if (connection.responseCode in 200..299) {
                val response = connection.inputStream.bufferedReader().use { it.readText() }
                val memory = safeObject(JSONObject(response), "memory") ?: return
                rooms.put(roomId, JSONObject().put("name", roomName).put("memory", memory))
                prefs.edit().putString(KEY_ROOM_MEMORIES, rooms.toString()).apply()
            }
        } catch (_: Exception) {
            // Preserve last successfully saved room memories.
        } finally { connection?.disconnect() }
    }
    private fun showResult(result: String, roomName: String) {
        val intent = Intent(this, CopyResultReceiver::class.java).putExtra(CopyResultReceiver.EXTRA_TEXT, result)
        val pending = PendingIntent.getBroadcast(this, result.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("OMEGA 분석 · $roomName")
            .setContentText(result.replace('\n', ' ').take(110))
            .setStyle(NotificationCompat.BigTextStyle().bigText(result.take(3500)))
            .addAction(android.R.drawable.ic_menu_edit, "답변 복사", pending).setAutoCancel(true).build()
        getSystemService(NotificationManager::class.java).notify((roomName + result).hashCode(), notification)
    }
    private fun safeObject(parent: JSONObject?, key: String): JSONObject? = try { parent?.opt(key) as? JSONObject } catch (_: Exception) { null }
    private fun safeArray(parent: JSONObject?, key: String): org.json.JSONArray? = try { parent?.opt(key) as? org.json.JSONArray } catch (_: Exception) { null }
    private fun readJson(raw: String?): JSONObject =
        try { if (raw.isNullOrBlank()) JSONObject() else JSONObject(raw) } catch (_: Exception) { JSONObject() }
}