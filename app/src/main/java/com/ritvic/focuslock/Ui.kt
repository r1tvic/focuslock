package com.ritvic.focuslock

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Calendar
import java.util.Date

// Small UI toolkit so every screen is built in code (no layout XML to keep in sync).

object Colors {
    val BG = Color.parseColor("#1F1E1D")
    val CARD = Color.parseColor("#2B2A27")
    val CARD2 = Color.parseColor("#3A3835")
    val TEXT = Color.parseColor("#F4F1EA")
    val MUTED = Color.parseColor("#A8A49B")
    val ACCENT = Color.parseColor("#D97757")
    val GOOD = Color.parseColor("#8CC084")
    val BAD = Color.parseColor("#E5675C")
}

const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

fun rounded(color: Int, radius: Float): GradientDrawable =
    GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius
    }

/** Sets up a scrolling dark screen and returns the column to add views to. */
fun Activity.screen(): LinearLayout {
    val scroll = ScrollView(this)
    scroll.setBackgroundColor(Colors.BG)
    scroll.fitsSystemWindows = true
    val column = LinearLayout(this)
    column.orientation = LinearLayout.VERTICAL
    column.setPadding(dp(16), dp(12), dp(16), dp(32))
    scroll.addView(column, ViewGroup.LayoutParams(MATCH, WRAP))
    setContentView(scroll)
    return column
}

fun Context.label(
    content: CharSequence,
    size: Float = 15f,
    color: Int = Colors.TEXT,
    bold: Boolean = false,
): TextView {
    val tv = TextView(this)
    tv.text = content
    tv.textSize = size
    tv.setTextColor(color)
    if (bold) tv.setTypeface(null, Typeface.BOLD)
    tv.setPadding(0, dp(3), 0, dp(3))
    return tv
}

fun Context.sectionTitle(content: String): TextView {
    val tv = label(content.uppercase(), 12f, Colors.MUTED, bold = true)
    tv.letterSpacing = 0.08f
    tv.setPadding(dp(4), dp(18), 0, dp(2))
    return tv
}

fun Context.actionButton(
    content: String,
    color: Int = Colors.ACCENT,
    onClick: () -> Unit,
): Button {
    val b = Button(this)
    b.text = content
    b.isAllCaps = false
    b.textSize = 15f
    b.setTextColor(if (color == Colors.ACCENT) Color.WHITE else Colors.TEXT)
    b.background = rounded(color, dp(12).toFloat())
    b.stateListAnimator = null
    b.setPadding(dp(16), dp(12), dp(16), dp(12))
    b.setOnClickListener { onClick() }
    val lp = LinearLayout.LayoutParams(MATCH, WRAP)
    lp.topMargin = dp(8)
    b.layoutParams = lp
    return b
}

fun Context.card(): LinearLayout {
    val c = LinearLayout(this)
    c.orientation = LinearLayout.VERTICAL
    c.background = rounded(Colors.CARD, dp(14).toFloat())
    c.setPadding(dp(14), dp(12), dp(14), dp(12))
    val lp = LinearLayout.LayoutParams(MATCH, WRAP)
    lp.topMargin = dp(8)
    c.layoutParams = lp
    return c
}

/** A small pill-shaped toggle/chip. */
fun Context.chip(content: String, onClick: () -> Unit): TextView {
    val tv = TextView(this)
    tv.text = content
    tv.textSize = 13f
    tv.gravity = Gravity.CENTER
    tv.setTextColor(Colors.TEXT)
    tv.background = rounded(Colors.CARD2, dp(18).toFloat())
    tv.setPadding(dp(4), dp(9), dp(4), dp(9))
    tv.setOnClickListener { onClick() }
    val lp = LinearLayout.LayoutParams(0, WRAP, 1f)
    lp.setMargins(dp(3), dp(4), dp(3), dp(4))
    tv.layoutParams = lp
    return tv
}

fun TextView.setChipOn(on: Boolean) {
    val r = (18 * resources.displayMetrics.density)
    background = rounded(if (on) Colors.ACCENT else Colors.CARD2, r)
    setTextColor(if (on) Color.WHITE else Colors.TEXT)
}

fun Context.toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()

// ---------- Formatting ----------

fun fmtDuration(ms: Long): String {
    val totalMin = (ms + 59_999) / 60_000
    val h = totalMin / 60
    val m = totalMin % 60
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        else -> "${m}m"
    }
}

fun fmtCountdown(ms: Long): String {
    val s = ms / 1000
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) String.format("%dh %02dm %02ds", h, m, sec) else String.format("%dm %02ds", m, sec)
}

fun Context.fmtClock(millis: Long): String {
    val time = android.text.format.DateFormat.getTimeFormat(this).format(Date(millis))
    val target = Calendar.getInstance().also { it.timeInMillis = millis }
    val today = Calendar.getInstance()
    val sameDay = target.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
        target.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR)
    return if (sameDay) time else "$time ${Schedule.DAY_NAMES[Schedule.dayIndex(target)]}"
}

fun Context.fmtMinOfDay(min: Int): String {
    val cal = Calendar.getInstance()
    cal.set(Calendar.HOUR_OF_DAY, min / 60)
    cal.set(Calendar.MINUTE, min % 60)
    return android.text.format.DateFormat.getTimeFormat(this).format(cal.time)
}

fun fmtDays(s: Schedule): String {
    if (s.days == 0b1111111) return "Every day"
    if (s.days == 0b0011111) return "Weekdays"
    if (s.days == 0b1100000) return "Weekends"
    return (0..6).filter { s.dayOn(it) }.joinToString(" ") { Schedule.DAY_NAMES[it] }
}

fun Context.appLabel(pkg: String): String =
    try {
        val pm = packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    } catch (_: Exception) {
        pkg
    }

fun Context.appsSummary(pkgs: Collection<String>): String {
    if (pkgs.isEmpty()) return "No apps chosen yet"
    val names = pkgs.map { appLabel(it) }.sortedBy { it.lowercase() }
    return if (names.size <= 4) names.joinToString(", ")
    else names.take(3).joinToString(", ") + " +${names.size - 3} more"
}

fun isServiceEnabled(c: Context): Boolean {
    val expected = ComponentName(c, BlockerService::class.java)
    val enabled = Settings.Secure.getString(
        c.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ) ?: return false
    return enabled.split(':').any { ComponentName.unflattenFromString(it) == expected }
}
