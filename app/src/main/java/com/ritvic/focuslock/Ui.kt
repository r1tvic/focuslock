package com.ritvic.focuslock

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Calendar
import java.util.Date

// ============================================================
//  Design system: warm beige paper, espresso-brown ink,
//  a book serif for headlines and a clean sans for everything else.
// ============================================================

object Palette {
    val BG = Color.parseColor("#F4EFE6")
    val SURFACE = Color.parseColor("#FBF8F3")
    val SURFACE2 = Color.parseColor("#ECE4D6")
    val BORDER = Color.parseColor("#E2D7C5")
    val TEXT = Color.parseColor("#3A2A1F")
    val BODY = Color.parseColor("#5E4838")
    val MUTED = Color.parseColor("#998471")
    val ACCENT = Color.parseColor("#B85C38")
    val ACCENT_SOFT = Color.parseColor("#F2DFD3")
    val ESPRESSO = Color.parseColor("#3A2A1F")
    val ON_DARK = Color.parseColor("#F7F1E8")
    val ON_DARK_MUTED = Color.parseColor("#C9B8A6")
    val GOOD = Color.parseColor("#5C7A4B")
    val GOOD_SOFT = Color.parseColor("#E2EAD6")
    val BAD = Color.parseColor("#B0462E")
    val BAD_SOFT = Color.parseColor("#F5DED5")
    val RIPPLE = Color.parseColor("#1F3A2A1F")
    val RIPPLE_ON_DARK = Color.parseColor("#33FFFFFF")
}

object Fonts {
    lateinit var sans: Typeface
    lateinit var sansMedium: Typeface
    lateinit var sansSemi: Typeface
    lateinit var sansBold: Typeface
    lateinit var serif: Typeface
    lateinit var serifMedium: Typeface
    lateinit var serifSemi: Typeface

    fun init(c: Context) {
        if (::sans.isInitialized) return
        val r = c.resources
        sans = r.getFont(R.font.sans_400)
        sansMedium = r.getFont(R.font.sans_500)
        sansSemi = r.getFont(R.font.sans_600)
        sansBold = r.getFont(R.font.sans_700)
        serif = r.getFont(R.font.serif_400)
        serifMedium = r.getFont(R.font.serif_500)
        serifSemi = r.getFont(R.font.serif_600)
    }
}

/** Every screen extends this: loads fonts and paints the system bars beige with dark icons. */
abstract class BaseActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Fonts.init(this)
        window.statusBarColor = Palette.BG
        window.navigationBarColor = Palette.BG
        var flags = window.decorView.systemUiVisibility or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        if (Build.VERSION.SDK_INT >= 27) flags = flags or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        window.decorView.systemUiVisibility = flags
    }
}

const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
fun Context.dpf(v: Float): Float = v * resources.displayMetrics.density

fun roundRect(color: Int, radius: Float, strokeColor: Int? = null, strokeWidth: Int = 0): GradientDrawable =
    GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius
        if (strokeColor != null && strokeWidth > 0) setStroke(strokeWidth, strokeColor)
    }

fun oval(color: Int, strokeColor: Int? = null, strokeWidth: Int = 0): GradientDrawable =
    GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(color)
        if (strokeColor != null && strokeWidth > 0) setStroke(strokeWidth, strokeColor)
    }

/** Gives a view a background plus a touch ripple. */
fun View.pressable(shape: Drawable, rippleColor: Int = Palette.RIPPLE) {
    background = RippleDrawable(ColorStateList.valueOf(rippleColor), shape, null)
    isClickable = true
    isFocusable = true
}

fun LinearLayout.LayoutParams.margins(top: Int = 0, bottom: Int = 0): LinearLayout.LayoutParams {
    topMargin = top
    bottomMargin = bottom
    return this
}

// ---------- Layout scaffolding ----------

/** A scrolling page; returns the column to add content to. */
fun Activity.screen(): LinearLayout {
    val scroll = ScrollView(this)
    scroll.setBackgroundColor(Palette.BG)
    scroll.fitsSystemWindows = true
    scroll.isVerticalScrollBarEnabled = false
    scroll.overScrollMode = View.OVER_SCROLL_NEVER
    val column = LinearLayout(this)
    column.orientation = LinearLayout.VERTICAL
    column.setPadding(dp(20), dp(8), dp(20), dp(40))
    scroll.addView(column, ViewGroup.LayoutParams(MATCH, WRAP))
    setContentView(scroll)
    return column
}

fun Context.row(gravity: Int = Gravity.CENTER_VERTICAL): LinearLayout {
    val r = LinearLayout(this)
    r.orientation = LinearLayout.HORIZONTAL
    r.gravity = gravity
    return r
}

fun Context.column(): LinearLayout {
    val c = LinearLayout(this)
    c.orientation = LinearLayout.VERTICAL
    return c
}

fun Context.space(heightDp: Int): View {
    val v = View(this)
    v.layoutParams = LinearLayout.LayoutParams(MATCH, dp(heightDp))
    return v
}

/** Back button + serif page title + optional subtitle. */
fun Activity.topBar(title: String, subtitle: String? = null): LinearLayout {
    val bar = column()
    bar.setPadding(0, dp(8), 0, dp(4))

    val back = ImageView(this)
    back.setImageResource(R.drawable.ic_back)
    back.scaleType = ImageView.ScaleType.CENTER
    back.contentDescription = "Back"
    back.pressable(oval(Palette.SURFACE, Palette.BORDER, dp(1)))
    back.setOnClickListener { finish() }
    bar.addView(back, LinearLayout.LayoutParams(dp(44), dp(44)))

    val t = text(title, 32f, Palette.TEXT, Fonts.serifMedium)
    t.setPadding(0, dp(18), 0, 0)
    bar.addView(t)
    if (subtitle != null) {
        val s = text(subtitle, 15f, Palette.BODY)
        s.setPadding(0, dp(6), 0, 0)
        bar.addView(s)
    }
    return bar
}

// ---------- Text ----------

fun Context.text(
    content: CharSequence,
    size: Float = 15f,
    color: Int = Palette.BODY,
    font: Typeface = Fonts.sans,
): TextView {
    val tv = TextView(this)
    tv.text = content
    tv.textSize = size
    tv.setTextColor(color)
    tv.typeface = font
    tv.setLineSpacing(0f, 1.12f)
    return tv
}

fun Context.overline(content: String, color: Int = Palette.MUTED): TextView {
    val tv = text(content.uppercase(), 11.5f, color, Fonts.sansSemi)
    tv.letterSpacing = 0.12f
    return tv
}

/** Section label with an optional action on the right ("+ New"). */
fun Context.sectionHeader(title: String, action: String? = null, onAction: (() -> Unit)? = null): LinearLayout {
    val r = row()
    r.setPadding(dp(2), dp(30), 0, dp(4))
    r.addView(overline(title), LinearLayout.LayoutParams(0, WRAP, 1f))
    if (action != null && onAction != null) {
        val a = text(action, 14f, Palette.ACCENT, Fonts.sansSemi)
        a.setPadding(dp(12), dp(6), dp(4), dp(6))
        a.pressable(roundRect(Color.TRANSPARENT, dpf(12f)))
        a.setOnClickListener { onAction() }
        r.addView(a)
    }
    return r
}

fun Context.pill(content: String, bg: Int, fg: Int): TextView {
    val p = text(content, 12f, fg, Fonts.sansSemi)
    p.setPadding(dp(11), dp(5), dp(11), dp(5))
    p.background = roundRect(bg, dpf(100f))
    return p
}

// ---------- Surfaces & buttons ----------

fun Context.surface(
    bg: Int = Palette.SURFACE,
    stroke: Int? = Palette.BORDER,
    radiusDp: Float = 22f,
    padDp: Int = 18,
): LinearLayout {
    val c = column()
    c.background = roundRect(bg, dpf(radiusDp), stroke, if (stroke != null) dp(1) else 0)
    c.setPadding(dp(padDp), dp(padDp), dp(padDp), dp(padDp))
    c.layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).margins(top = dp(10))
    return c
}

/** Makes a surface tappable while keeping its look. */
fun LinearLayout.tappable(bg: Int, stroke: Int?, radiusDp: Float, ripple: Int = Palette.RIPPLE, onClick: () -> Unit) {
    val ctx = context
    pressable(roundRect(bg, ctx.dpf(radiusDp), stroke, if (stroke != null) ctx.dp(1) else 0), ripple)
    setOnClickListener { onClick() }
}

private fun Context.baseButton(label: String, bg: Int, fg: Int, stroke: Int?, ripple: Int, onClick: () -> Unit): TextView {
    val b = text(label, 16f, fg, Fonts.sansSemi)
    b.gravity = Gravity.CENTER
    b.pressable(roundRect(bg, dpf(100f), stroke, if (stroke != null) dp(1) else 0), ripple)
    b.setOnClickListener { onClick() }
    b.layoutParams = LinearLayout.LayoutParams(MATCH, dp(56)).margins(top = dp(12))
    return b
}

fun Context.primaryButton(label: String, onClick: () -> Unit): TextView =
    baseButton(label, Palette.ESPRESSO, Palette.ON_DARK, null, Palette.RIPPLE_ON_DARK, onClick)

fun Context.secondaryButton(label: String, onClick: () -> Unit): TextView =
    baseButton(label, Palette.SURFACE2, Palette.TEXT, null, Palette.RIPPLE, onClick)

fun Context.outlineButton(label: String, onClick: () -> Unit): TextView =
    baseButton(label, Color.TRANSPARENT, Palette.TEXT, Palette.BORDER, Palette.RIPPLE, onClick)

fun Context.ghostButton(label: String, color: Int, onClick: () -> Unit): TextView {
    val b = baseButton(label, Color.TRANSPARENT, color, null, Palette.RIPPLE, onClick)
    b.textSize = 15f
    return b
}

/** A pill chip for quick choices; call setChipSelected to style it. */
fun Context.choiceChip(label: String, onClick: () -> Unit): TextView {
    val c = text(label, 14f, Palette.TEXT, Fonts.sansMedium)
    c.gravity = Gravity.CENTER
    c.setPadding(dp(4), dp(10), dp(4), dp(10))
    c.setOnClickListener { onClick() }
    val lp = LinearLayout.LayoutParams(0, WRAP, 1f)
    lp.setMargins(dp(3), 0, dp(3), 0)
    c.layoutParams = lp
    c.setChipSelected(false)
    return c
}

fun TextView.setChipSelected(on: Boolean) {
    val ctx = context
    pressable(
        roundRect(
            if (on) Palette.ESPRESSO else Palette.SURFACE, ctx.dpf(100f),
            if (on) null else Palette.BORDER, if (on) 0 else ctx.dp(1)
        ),
        if (on) Palette.RIPPLE_ON_DARK else Palette.RIPPLE
    )
    setTextColor(if (on) Palette.ON_DARK else Palette.TEXT)
}

/** A styled single-line text field. */
fun Context.inputField(hintText: String): android.widget.EditText {
    val e = android.widget.EditText(this)
    e.hint = hintText
    e.setTextColor(Palette.TEXT)
    e.setHintTextColor(Palette.MUTED)
    e.typeface = Fonts.sans
    e.textSize = 16f
    e.isSingleLine = true
    e.background = roundRect(Palette.SURFACE, dpf(16f), Palette.BORDER, dp(1))
    e.setPadding(dp(16), dp(14), dp(16), dp(14))
    e.layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).margins(top = dp(10))
    return e
}

// ---------- App icons ----------

fun Context.iconFor(pkg: String): Drawable =
    try {
        packageManager.getApplicationIcon(pkg)
    } catch (_: Exception) {
        getDrawable(R.mipmap.ic_launcher)!!
    }

fun Context.appIcon(pkg: String, sizeDp: Int): ImageView {
    val iv = ImageView(this)
    iv.setImageDrawable(iconFor(pkg))
    iv.layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
    return iv
}

/** Overlapping row of app icons, e.g. for a schedule card. */
fun Context.iconStack(pkgs: Collection<String>, sizeDp: Int = 30, max: Int = 5): LinearLayout {
    val r = row()
    val sorted = pkgs.sortedBy { appLabel(it).lowercase() }
    sorted.take(max).forEachIndexed { i, pkg ->
        val iv = ImageView(this)
        iv.setImageDrawable(iconFor(pkg))
        iv.background = oval(Palette.SURFACE)
        iv.setPadding(dp(2), dp(2), dp(2), dp(2))
        val lp = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
        if (i > 0) lp.leftMargin = -dp(9)
        r.addView(iv, lp)
    }
    if (sorted.size > max) {
        val more = text("+${sorted.size - max}", 11f, Palette.BODY, Fonts.sansSemi)
        more.gravity = Gravity.CENTER
        more.background = oval(Palette.SURFACE2, Palette.SURFACE, dp(2))
        val lp = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
        lp.leftMargin = -dp(9)
        r.addView(more, lp)
    }
    return r
}

// ---------- Custom drawn views ----------

/** Thin rounded progress bar. */
class ProgressLine(context: Context) : View(context) {
    var fraction: Float = 0f
        set(v) {
            field = v.coerceIn(0f, 1f)
            invalidate()
        }
    var trackColor = Palette.SURFACE2
    var fillColor = Palette.ACCENT
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val h = height.toFloat()
        val r = h / 2f
        paint.color = trackColor
        rect.set(0f, 0f, width.toFloat(), h)
        canvas.drawRoundRect(rect, r, r, paint)
        if (fraction > 0f) {
            paint.color = fillColor
            rect.set(0f, 0f, maxOf(h, width * fraction), h)
            canvas.drawRoundRect(rect, r, r, paint)
        }
    }
}

/** Circular countdown ring. fraction = share of time still remaining. */
class ProgressRing(context: Context) : View(context) {
    var fraction: Float = 1f
        set(v) {
            field = v.coerceIn(0f, 1f)
            invalidate()
        }
    private val strokePx = 9f * resources.displayMetrics.density
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = strokePx
        color = Palette.SURFACE2
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = strokePx
        strokeCap = Paint.Cap.ROUND
        color = Palette.ACCENT
    }
    private val rect = RectF()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val inset = strokePx / 2f + 1f
        val size = minOf(width, height).toFloat()
        val left = (width - size) / 2f
        val top = (height - size) / 2f
        rect.set(left + inset, top + inset, left + size - inset, top + size - inset)
        canvas.drawArc(rect, 0f, 360f, false, track)
        if (fraction > 0f) canvas.drawArc(rect, -90f, 360f * fraction, false, fill)
    }
}

// ---------- Misc ----------

fun Context.toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()

fun greeting(): String {
    val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when {
        h < 5 -> "Still up?"
        h < 12 -> "Good morning."
        h < 17 -> "Good afternoon."
        h < 21 -> "Good evening."
        else -> "Wind down."
    }
}

fun todayLine(): String {
    val cal = Calendar.getInstance()
    val day = arrayOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")[cal.get(Calendar.DAY_OF_WEEK) - 1]
    val month = arrayOf("January", "February", "March", "April", "May", "June", "July", "August",
        "September", "October", "November", "December")[cal.get(Calendar.MONTH)]
    return "$day, ${cal.get(Calendar.DAY_OF_MONTH)} $month"
}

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
    return if (h > 0) String.format("%d:%02d:%02d", h, m, sec) else String.format("%02d:%02d", m, sec)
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
    return if (names.size <= 3) names.joinToString(", ")
    else names.take(2).joinToString(", ") + " and ${names.size - 2} more"
}

fun isServiceEnabled(c: Context): Boolean {
    val expected = ComponentName(c, BlockerService::class.java)
    val enabled = Settings.Secure.getString(
        c.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ) ?: return false
    return enabled.split(':').any { ComponentName.unflattenFromString(it) == expected }
}
