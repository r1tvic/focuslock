package com.ritvic.focuslock

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlin.math.abs

/**
 * The part that actually blocks. Android tells this service whenever the app on screen changes.
 * If that app is blocked, the service sends you to the home screen and shows the "blocked" screen.
 *
 * While any block is running it also guards against the usual escape routes:
 *  - Settings / App info / Accessibility screens that show FocusLock (to stop disabling or force-stopping it)
 *  - Uninstall dialogs for FocusLock
 *  - The Date & time settings page (to stop skipping time by changing the clock)
 */
class BlockerService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var lastKickAt = 0L
    private var lastGuardCheck = 0L
    private var homePackage: String? = null
    private var clockOffset = 0L
    private var receiverRegistered = false

    private val appName: String by lazy { getString(R.string.app_name) }

    // Texts that only appear on the Date & time settings page (Pixel, Samsung, Xiaomi, OnePlus wording).
    private val dateTimePageTexts = listOf(
        "Set time automatically",
        "Automatic date and time",
        "Use network-provided time",
        "Set date and time automatically",
    )

    /** Re-checks the screen every 1.5 s, so a block that starts while you're inside an app still kicks in. */
    private val tick = object : Runnable {
        override fun run() {
            try {
                if (Store.anyActive(this@BlockerService)) {
                    val pkg = rootInActiveWindow?.packageName?.toString()
                    if (pkg != null) inspect(pkg, fullCheck = true)
                }
            } catch (_: Exception) {
            }
            handler.postDelayed(this, 1500)
        }
    }

    /** If the phone clock is changed, move the timers by the same amount so the remaining time doesn't change. */
    private val timeChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val newOffset = System.currentTimeMillis() - SystemClock.elapsedRealtime()
            val delta = newOffset - clockOffset
            clockOffset = newOffset
            if (abs(delta) > 60_000L) Store.shiftTimers(this@BlockerService, delta)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        clockOffset = System.currentTimeMillis() - SystemClock.elapsedRealtime()
        homePackage = packageManager.resolveActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
            PackageManager.MATCH_DEFAULT_ONLY
        )?.activityInfo?.packageName

        if (!receiverRegistered) {
            val filter = IntentFilter(Intent.ACTION_TIME_CHANGED)
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(timeChangeReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(timeChangeReceiver, filter)
            }
            receiverRegistered = true
        }

        handler.removeCallbacks(tick)
        handler.post(tick)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString() ?: return
        try {
            when (event.eventType) {
                AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> inspect(pkg, fullCheck = true)
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> inspect(pkg, fullCheck = false)
            }
        } catch (_: Exception) {
        }
    }

    private fun inspect(pkg: String, fullCheck: Boolean) {
        if (pkg == packageName) return
        val now = System.currentTimeMillis()

        // 1. Is this app blocked?
        val block = Store.blockFor(this, pkg, now)
        if (block != null) {
            kick(pkg, block.start, block.until, block.reason, pressBack = false)
            return
        }

        // 2. Anti-bypass guards, only while something is blocked.
        val settingsLike = isSettingsLike(pkg)
        val launcher = pkg == homePackage
        if (!settingsLike && !launcher) return
        if (!fullCheck && now - lastGuardCheck < 400) return
        if (!Store.anyActive(this, now)) return
        lastGuardCheck = now

        val root = rootInActiveWindow ?: return
        if (root.packageName?.toString() != pkg) return

        if (settingsLike) {
            if (hasText(root, appName) || dateTimePageTexts.any { hasText(root, it) }) {
                val b = Store.latestBlock(this, now)
                kick(
                    pkg, b.start, b.until,
                    "Settings that could switch off $appName are locked while a block is running.",
                    pressBack = false
                )
            }
        } else if (hasText(root, appName) && hasText(root, "Uninstall")) {
            // Launcher's own "Uninstall FocusLock?" pop-up (e.g. Samsung One UI): close it.
            val b = Store.latestBlock(this, now)
            kick(
                pkg, b.start, b.until,
                "$appName can't be uninstalled while a block is running.",
                pressBack = true
            )
        }
    }

    private fun isSettingsLike(pkg: String): Boolean =
        pkg == "com.android.settings" ||
            pkg.endsWith(".settings") ||
            pkg.contains("packageinstaller") ||
            pkg.contains("permissioncontroller") ||
            pkg.contains("securitycenter") ||
            pkg.contains("safecenter") ||
            pkg.contains("accessibility")

    private fun hasText(root: AccessibilityNodeInfo, text: String): Boolean =
        try {
            root.findAccessibilityNodeInfosByText(text).isNotEmpty()
        } catch (_: Exception) {
            false
        }

    private fun kick(pkg: String, start: Long, until: Long, reason: String, pressBack: Boolean) {
        val nowMs = SystemClock.elapsedRealtime()
        if (nowMs - lastKickAt < 700) return
        lastKickAt = nowMs

        performGlobalAction(if (pressBack) GLOBAL_ACTION_BACK else GLOBAL_ACTION_HOME)
        handler.postDelayed({
            try {
                startActivity(
                    Intent(this, BlockedActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                        .putExtra(BlockedActivity.EXTRA_PKG, pkg)
                        .putExtra(BlockedActivity.EXTRA_START, start)
                        .putExtra(BlockedActivity.EXTRA_UNTIL, until)
                        .putExtra(BlockedActivity.EXTRA_REASON, reason)
                )
            } catch (_: Exception) {
            }
        }, 250)
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        if (receiverRegistered) {
            try {
                unregisterReceiver(timeChangeReceiver)
            } catch (_: Exception) {
            }
            receiverRegistered = false
        }
        super.onDestroy()
    }
}
