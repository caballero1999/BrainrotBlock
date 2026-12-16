package de.hendrik.brainrotblock

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView

/** Kleine Helfer, damit die Oberfläche ohne Zusatz-Bibliotheken auskommt. */
class Ui(private val c: Context) {
    companion object {
        val BG = Color.parseColor("#0E0F13")
        val CARD = Color.parseColor("#1A1C23")
        val ACCENT = Color.parseColor("#7CFF6B")
        val WARN = Color.parseColor("#FFB547")
        val TEXT = Color.WHITE
        val MUTED = Color.parseColor("#9AA0AE")
    }

    fun dp(v: Int) = (v * c.resources.displayMetrics.density).toInt()

    private fun lp(top: Int = 0) = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = dp(top) }

    fun card(border: Int? = null): LinearLayout = LinearLayout(c).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(18), dp(16), dp(18), dp(18))
        background = GradientDrawable().apply {
            setColor(CARD); cornerRadius = dp(18).toFloat()
            if (border != null) setStroke(dp(2), border)
        }
        layoutParams = lp(14)
    }

    fun title(t: String) = TextView(c).apply {
        text = t; textSize = 22f; setTextColor(TEXT); typeface = Typeface.DEFAULT_BOLD
        layoutParams = lp(8)
    }

    fun heading(t: String) = TextView(c).apply {
        text = t; textSize = 18f; setTextColor(TEXT); typeface = Typeface.DEFAULT_BOLD
    }

    fun body(t: String) = TextView(c).apply {
        text = t; textSize = 14f; setTextColor(MUTED); setLineSpacing(0f, 1.2f)
        layoutParams = lp(6)
    }

    fun accent(t: String, color: Int = ACCENT) = TextView(c).apply {
        text = t; textSize = 15f; setTextColor(color); typeface = Typeface.DEFAULT_BOLD
        layoutParams = lp(10)
    }

    fun button(t: String, primary: Boolean = true, onClick: () -> Unit) = Button(c).apply {
        text = t; isAllCaps = false; textSize = 15f
        setTextColor(if (primary) BG else TEXT)
        background = GradientDrawable().apply {
            setColor(if (primary) ACCENT else Color.parseColor("#2A2D37")); cornerRadius = dp(14).toFloat()
        }
        layoutParams = lp(12)
        setOnClickListener { onClick() }
    }

    fun toggle(label: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit): LinearLayout {
        val row = LinearLayout(c).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutParams = lp(12)
        }
        val texts = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        texts.addView(TextView(c).apply { text = label; textSize = 16f; setTextColor(TEXT) })
        if (sub.isNotEmpty()) texts.addView(TextView(c).apply { text = sub; textSize = 13f; setTextColor(MUTED) })
        val sw = Switch(c).apply { isChecked = checked; setOnCheckedChangeListener { _, v -> onChange(v) } }
        row.addView(texts); row.addView(sw)
        return row
    }
}
