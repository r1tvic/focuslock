package com.ritvic.focuslock

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/** The full-screen "this app is blocked" page. There is deliberately no way to unblock from here. */
class BlockedActivity : BaseActivity() {

    companion object {
        const val EXTRA_PKG = "pkg"
        const val EXTRA_START = "start"
        const val EXTRA_UNTIL = "until"
        const val EXTRA_REASON = "reason"

        private val LINES = listOf(
            "The feed will still be there later. This moment won't.",
            "Boredom is where the good ideas start.",
            "You set this up for a reason. Trust that version of you.",
            "Nothing you'll scroll past right now matters tomorrow.",
            "Put the phone face down and take one slow breath.",
            "Do the one thing you've been putting off.",
        )
    }

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var icon: ImageView
    private lateinit var titleView: TextView
    private lateinit var reasonView: TextView
    private lateinit var countdown: TextView
    private lateinit var untilView: TextView
    private lateinit var ring: ProgressRing
    private lateinit var lineView: TextView
    private var start = 0L
    private var until = 0L

    private val ticker = object : Runnable {
        override fun run() {
            updateCountdown()
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = column()
        root.gravity = Gravity.CENTER_HORIZONTAL
        root.setBackgroundColor(Palette.BG)
        root.fitsSystemWindows = true
        root.setPadding(dp(28), dp(40), dp(28), dp(28))

        root.addView(overline("FocusLock", Palette.ACCENT))

        icon = ImageView(this)
        icon.background = roundRect(Palette.SURFACE, dpf(22f), Palette.BORDER, dp(1))
        icon.setPadding(dp(10), dp(10), dp(10), dp(10))
        root.addView(icon, LinearLayout.LayoutParams(dp(76), dp(76)).margins(top = dp(28)))

        titleView = text("", 30f, Palette.TEXT, Fonts.serifMedium)
        titleView.gravity = Gravity.CENTER
        titleView.setPadding(0, dp(20), 0, 0)
        root.addView(titleView)

        reasonView = text("", 15f, Palette.MUTED)
        reasonView.gravity = Gravity.CENTER
        reasonView.setPadding(0, dp(6), 0, 0)
        root.addView(reasonView)

        // Countdown ring
        val ringBox = FrameLayout(this)
        ring = ProgressRing(this)
        ringBox.addView(ring, FrameLayout.LayoutParams(MATCH, MATCH))
        val center = column()
        center.gravity = Gravity.CENTER
        countdown = text("", 40f, Palette.TEXT, Fonts.serifMedium)
        countdown.gravity = Gravity.CENTER
        center.addView(countdown)
        untilView = text("", 13.5f, Palette.MUTED, Fonts.sansMedium)
        untilView.gravity = Gravity.CENTER
        center.addView(untilView)
        ringBox.addView(center, FrameLayout.LayoutParams(MATCH, MATCH))
        root.addView(ringBox, LinearLayout.LayoutParams(dp(232), dp(232)).margins(top = dp(30)))

        lineView = text(LINES.random(), 18f, Palette.BODY, Fonts.serif)
        lineView.gravity = Gravity.CENTER
        lineView.setPadding(dp(8), dp(30), dp(8), 0)
        root.addView(lineView)

        root.addView(View(this), LinearLayout.LayoutParams(MATCH, 0, 1f))
        root.addView(primaryButton("Back to home screen") { goHome() })

        setContentView(root)
        bind(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        bind(intent)
    }

    private fun bind(i: Intent?) {
        val pkg = i?.getStringExtra(EXTRA_PKG) ?: ""
        start = i?.getLongExtra(EXTRA_START, 0L) ?: 0L
        until = i?.getLongExtra(EXTRA_UNTIL, 0L) ?: 0L
        val why = i?.getStringExtra(EXTRA_REASON) ?: ""

        val isGuard = why.contains(getString(R.string.app_name))
        if (isGuard) {
            icon.setImageResource(R.mipmap.ic_launcher)
            titleView.text = "Locked for now"
        } else {
            icon.setImageDrawable(iconFor(pkg))
            titleView.text = "${appLabel(pkg)} is resting"
        }
        reasonView.text = why
        lineView.text = LINES.random()
        updateCountdown()
    }

    private fun updateCountdown() {
        val now = System.currentTimeMillis()
        val left = until - now
        if (left > 0) {
            countdown.text = fmtCountdown(left)
            untilView.text = "until ${fmtClock(until)}"
            val total = (until - start).coerceAtLeast(1L)
            ring.fraction = if (start > 0 && start < until) left.toFloat() / total else 1f
        } else {
            countdown.text = "Done"
            untilView.text = "block is over"
            ring.fraction = 0f
        }
    }

    override fun onResume() {
        super.onResume()
        handler.post(ticker)
    }

    override fun onPause() {
        handler.removeCallbacks(ticker)
        super.onPause()
    }

    @Deprecated("Back always goes home from the block screen")
    override fun onBackPressed() {
        goHome()
    }

    private fun goHome() {
        try {
            startActivity(
                Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_HOME)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
        }
        finish()
    }
}
