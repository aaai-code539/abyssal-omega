package com.abyssalomega.bridge

import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast

class CopyResultReceiver : BroadcastReceiver() {
    companion object { const val EXTRA_TEXT = "omega_result_text" }
    override fun onReceive(context: Context, intent: android.content.Intent) {
        val value = intent.getStringExtra(EXTRA_TEXT).orEmpty()
        if (value.isBlank()) return
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("OMEGA 답변", value))
        Toast.makeText(context, "OMEGA 답변을 복사했어. 카카오톡에 붙여넣어.", Toast.LENGTH_LONG).show()
    }
}
