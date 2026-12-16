package de.hendrik.brainrotblock

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView

class BlockedActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        render()
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        render()
    }

    private fun render() {
        val ui = Ui(this)
        val title = intent.getStringExtra("title") ?: "Geblockt"
        val msg = intent.getStringExtra("msg") ?: ""
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Ui.BG)
            setPadding(ui.dp(32), ui.dp(32), ui.dp(32), ui.dp(32))
        }
        col.addView(TextView(this).apply { text = "🧠✋"; textSize = 64f; gravity = Gravity.CENTER })
        col.addView(ui.title(title).apply { gravity = Gravity.CENTER })
        col.addView(ui.body(msg).apply { gravity = Gravity.CENTER })
        val n = Prefs.count(this, Prefs.COUNT_REELS)
        col.addView(ui.accent("Heute schon $n× widerstanden 💪").apply { gravity = Gravity.CENTER })
        col.addView(ui.button("Okay, weiter im echten Leben") { finish() })
        setContentView(col)
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({ if (!isFinishing) finish() }, 5000)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
