package com.abyssalomega.bridge

import android.app.Activity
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
        val open = Button(this).apply {
            this.text = "OMEGA 웹 앱 열기"
            setOnClickListener { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://aaai-code539.github.io/abyssal-omega/"))) }
        }
        root.addView(open, match())
        setContentView(root)
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 3001)
        }
        refreshState()
    }

    private fun match() = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = 12 }
    private fun refreshState() {
        val enabled = prefs.getBoolean(OmegaNotificationListener.KEY_ENABLED, false)
        state.text = if (enabled) "자동 분석: 켜짐" else "자동 분석: 꺼짐"
    }
}
