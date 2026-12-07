package com.ritvic.focuslock

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/** The full-screen "this app is blocked" page. There is deliberately no way to unblock from here. */
class BlockedActivity : Activity() {

    companion object {
        const val EXTRA_PKG = "pkg"
        const val EXTRA_UNTIL = "until"
        const val EXTRA_REASON = "reason"
    }

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var icon: ImageView
    private lateinit var titleView: TextView
    private lateinit var reason: TextView
    private lateinit var countdown: TextView
    private var until = 0L

    private val ticker = object : Runnable {
        override fun run() {
            updateCountdown()
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.gravity = Gravity.CENTER
        root.setBackgroundColor(Colors.BG)
        root.setPadding(dp(28), dp(28), dp(28), dp(28))

        icon = ImageView(this)
        root.addView(icon, LinearLayout.LayoutParams(dp(72), dp(72)).also { it.bottomMargin = dp(16) })

        titleView = label("", 24f, Colors.TEXT, bold = true)
        titleView.gravity = Gravity.CENTER
        root.addView(titleView)

        reason = label("", 14f, Colors.MUTED)
        reason.gravity = Gravity.CENTER
        root.addView(reason)

        countdown = label("", 34f, Colors.ACCENT, bold = true)
        countdown.gravity = Gravity.CENTER
        countdown.setPadding(0, dp(24), 0, dp(4))
        root.addView(countdown)

        val nudge = label("Put the phone down for a bit. You set this up for a reason.", 15f, Colors.MUTED)
        nudge.gravity = Gravity.CENTER
        nudge.setPadding(0, dp(16), 0, dp(24))
        root.addView(nudge)

        root.addView(actionButton("Go to home screen") { goHome() })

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
        until = i?.getLongExtra(EXTRA_UNTIL, 0L) ?: 0L
        val why = i?.getStringExtra(EXTRA_REASON) ?: ""

        val isGuard = why.contains(getString(R.string.app_name))
        if (isGuard) {
            icon.setImageResource(R.mipmap.ic_launcher)
            titleView.text = "Locked during your block"
        } else {
            try {
                icon.setImageDrawable(packageManager.getApplicationIcon(pkg))
            } catch (_: Exception) {
                icon.setImageResource(R.mipmap.ic_launcher)
            }
            titleView.text = "${appLabel(pkg)} is blocked"
        }
        reason.text = why
        updateCountdown()
    }

    private fun updateCountdown() {
        val left = until - System.currentTimeMillis()
        countdown.text = if (left > 0) fmtCountdown(left) else "Block over"
        countdown.contentDescription = if (left > 0) "Unlocks at ${fmtClock(until)}" else "Block over"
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
