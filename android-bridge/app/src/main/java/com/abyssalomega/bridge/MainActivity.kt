package com.abyssalomega.bridge

import android.app.Activity
import android.app.AlertDialog
import org.json.JSONObject
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.Manifest
import android.content.pm.PackageManager
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import android.widget.ScrollView
import android.widget.Toast
import android.widget.Spinner
import android.widget.ArrayAdapter
import android.widget.AdapterView
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.content.Context

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences(OmegaNotificationListener.PREFS, Context.MODE_PRIVATE) }
    private lateinit var state: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 36, 28, 28)
            setBackgroundColor(Color.rgb(9, 14, 32))
        }
        fun text(value: String, size: Float, color: Int, bold: Boolean = false) =
            TextView(this).apply {
                this.text = value
                textSize = size
                setTextColor(color)
                if (bold) setTypeface(typeface, Typeface.BOLD)
                setPadding(0, 8, 0, 8)
            }
        root.addView(text("ABYSSAL OMEGA", 25f, Color.WHITE, true))
        root.addView(text("KAKAO NOTIFICATION BRIDGE", 11f, Color.rgb(117,217,245), true))
        root.addView(text("루팅 없이 카카오톡 알림을 받아 OMEGA 서버로 전달하는 보조 앱이야.", 15f, Color.LTGRAY))
        state = text("", 14f, Color.rgb(117,217,245))
        root.addView(state)
        val permission = Button(this).apply {
            this.text = "알림 접근 권한 설정"
            setOnClickListener { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        }
        root.addView(permission, match())
        val enabled = Switch(this).apply {
            text = "카카오톡 알림 자동 분석"
            setTextColor(Color.WHITE)
            isChecked = prefs.getBoolean(OmegaNotificationListener.KEY_ENABLED, false)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean(OmegaNotificationListener.KEY_ENABLED, checked).apply()
                Toast.makeText(this@MainActivity, if (checked) "자동 분석을 켰어." else "자동 분석을 껐어.", Toast.LENGTH_SHORT).show()
                refreshState()
            }
        }
        root.addView(enabled)
        root.addView(text("답변 말투", 14f, Color.WHITE, true))
        val speech = Spinner(this)
        val styles = listOf("반말", "존댓말")
        speech.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, styles)
        speech.setSelection(if (prefs.getString("speech_level", "반말") == "존댓말") 1 else 0)
        speech.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                prefs.edit().putString("speech_level", styles[position]).apply()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
        root.addView(speech, match())
        root.addView(text("분석할 때 알림에 표시된 메시지 내용과 최근 알림 맥락이 인터넷을 통해 OMEGA 서버 및 Groq로 전송돼. 민감한 대화에서는 자동 분석을 꺼 둬. 알림에 표시되지 않은 과거 대화는 읽지 않아.", 13f, Color.LTGRAY))
        root.addView(text("이 버전은 답변을 자동 전송하지 않아. 분석 결과를 별도 알림으로 보여주고 복사해서 직접 전송하도록 설계돼.", 13f, Color.LTGRAY))
        root.addView(text("장기 논쟁 기억", 16f, Color.WHITE, true))
        root.addView(text("핵심 주장·정의·근거·인정 사항·미해결 쟁점을 구조화해 휴대폰 내부에 저장해. 현재는 알림으로 들어온 여러 대화가 하나의 기억 묶음에 누적될 수 있어. 대화방별 분리는 아직 구현되지 않았어.", 13f, Color.LTGRAY))
        val viewMemory = Button(this).apply {
            this.text = "저장된 논쟁 기억 보기"
            setOnClickListener { showMemory() }
        }
        root.addView(viewMemory, match())
        val clearMemory = Button(this).apply {
            this.text = "논쟁 기억 초기화"
            setOnClickListener {
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("논쟁 기억 초기화")
                    .setMessage("휴대폰에 저장된 구조화 기억을 모두 삭제할까?")
                    .setNegativeButton("취소", null)
                    .setPositiveButton("삭제") { _, _ ->
                        prefs.edit().remove("debate_memory_json").apply()
                        Toast.makeText(this@MainActivity, "논쟁 기억을 초기화했어.", Toast.LENGTH_SHORT).show()
                    }
                    .show()
            }
        }
        root.addView(clearMemory, match())
        val open = Button(this).apply {
            this.text = "OMEGA 웹 앱 열기"
            setOnClickListener { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://aaai-code539.github.io/abyssal-omega/"))) }
        }
        root.addView(open, match())
        val scroll = ScrollView(this).apply { addView(root) }
        setContentView(scroll)
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 3001)
        }
        refreshState()
    }


    private fun showMemory() {
        val raw = prefs.getString("debate_memory_json", "").orEmpty()
        if (raw.isBlank()) {
            AlertDialog.Builder(this).setTitle("저장된 논쟁 기억").setMessage("아직 저장된 기억이 없어. 카카오톡 알림 자동 분석을 켜면 새 알림부터 기록돼.").setPositiveButton("확인", null).show()
            return
        }
        try {
            val memory = JSONObject(raw)
            val fields = listOf(
                "claims" to "핵심 주장",
                "definitions" to "개념 정의",
                "evidence" to "근거",
                "concessions" to "인정·철회",
                "unresolved" to "미해결 쟁점",
                "participants" to "발화자"
            )
            val report = fields.joinToString("\n\n") { (key, label) ->
                val array = memory.optJSONArray(key)
                val values = if (array == null || array.length() == 0) "기록 없음" else (0 until array.length()).joinToString("\n") { "• " + array.optString(it) }
                label + " (" + (array?.length() ?: 0) + ")\n" + values
            }
            AlertDialog.Builder(this).setTitle("저장된 논쟁 기억").setMessage(report).setPositiveButton("닫기", null).show()
        } catch (_: Exception) {
            AlertDialog.Builder(this).setTitle("저장된 논쟁 기억").setMessage("기억 데이터 형식을 읽을 수 없어. 초기화 후 다시 시작해줘.").setPositiveButton("확인", null).show()
        }
    }

    private fun match() = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = 12 }
    private fun refreshState() {
        val enabled = prefs.getBoolean(OmegaNotificationListener.KEY_ENABLED, false)
        state.text = if (enabled) "자동 분석: 켜짐" else "자동 분석: 꺼짐"
    }
}
