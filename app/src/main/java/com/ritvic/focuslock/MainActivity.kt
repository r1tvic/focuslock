package com.ritvic.focuslock

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.LinearLayout
import java.util.Calendar

class MainActivity : Activity() {

    private lateinit var column: LinearLayout
    private val handler = Handler(Looper.getMainLooper())
    private val refresher = object : Runnable {
        override fun run() {
            render()
            handler.postDelayed(this, 30_000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        actionBar?.hide()
        column = screen()
    }

    override fun onResume() {
        super.onResume()
        handler.post(refresher)
    }

    override fun onPause() {
        handler.removeCallbacks(refresher)
        super.onPause()
    }

    private fun render() {
        column.removeAllViews()
        val now = System.currentTimeMillis()

        column.addView(label("FocusLock", 30f, Colors.TEXT, bold = true).also { it.setPadding(dp(4), dp(12), 0, 0) })
        column.addView(label("Block distracting apps. There is no cancel button.", 14f, Colors.MUTED).also { it.setPadding(dp(4), 0, 0, dp(4)) })

        // --- Service status ---
        val status = card()
        if (isServiceEnabled(this)) {
            status.addView(label("●  Blocking is ON", 15f, Colors.GOOD, bold = true))
            status.addView(label("FocusLock is watching for blocked apps.", 13f, Colors.MUTED))
        } else {
            status.addView(label("●  Blocking is OFF", 15f, Colors.BAD, bold = true))
            status.addView(
                label(
                    "FocusLock needs Accessibility access to see which app is open. Nothing is blocked until you turn it on:\n\n" +
                        "1. Tap \"Open Accessibility settings\" → Downloaded / Installed apps → FocusLock → turn it on.\n\n" +
                        "2. If Android says \"Restricted setting\", tap \"Open App info\" below → ⋮ menu (top right) → " +
                        "\"Allow restricted settings\", then do step 1 again.",
                    13f, Colors.MUTED
                )
            )
            status.addView(actionButton("Open Accessibility settings") {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            })
            status.addView(actionButton("Open App info", Colors.CARD2) {
                startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                        .setData(Uri.parse("package:$packageName"))
                )
            })
        }
        column.addView(status)

        // --- Blocked right now ---
        column.addView(sectionTitle("Blocked right now"))
        val active = Store.activeBlocks(this, now)
        val activeCard = card()
        if (active.isEmpty()) {
            activeCard.addView(label("Nothing is blocked right now.", 14f, Colors.MUTED))
        } else {
            for ((pkg, block) in active.entries.sortedBy { it.value.until }) {
                activeCard.addView(label(appLabel(pkg), 15f, Colors.TEXT, bold = true))
                activeCard.addView(
                    label(
                        "${fmtDuration(block.until - now)} left · until ${fmtClock(block.until)} · ${block.reason}",
                        13f, Colors.MUTED
                    ).also { it.setPadding(0, 0, 0, dp(6)) }
                )
            }
        }
        column.addView(activeCard)
        column.addView(actionButton("Start a focus timer") {
            startActivity(Intent(this, TimerActivity::class.java))
        })

        // --- Schedules ---
        column.addView(sectionTitle("Schedules"))
        val schedules = Store.schedules(this).sortedBy { it.startMin }
        if (schedules.isEmpty()) {
            val empty = card()
            empty.addView(
                label(
                    "No schedules yet. Example: block Instagram and YouTube every night from 11 PM to 7 AM.",
                    14f, Colors.MUTED
                )
            )
            column.addView(empty)
        }
        val cal = Calendar.getInstance()
        for (s in schedules) {
            val running = s.isActive(cal)
            val c = card()
            c.addView(
                label(
                    if (running) "${s.name}   ·   RUNNING" else s.name,
                    16f, if (running) Colors.ACCENT else Colors.TEXT, bold = true
                )
            )
            c.addView(label("${fmtMinOfDay(s.startMin)} – ${fmtMinOfDay(s.endMin)} · ${fmtDays(s)}", 14f))
            c.addView(label(appsSummary(s.packages), 13f, Colors.MUTED))
            c.setOnClickListener {
                if (s.isActive(Calendar.getInstance())) {
                    toast("\"${s.name}\" is running. You can edit it after it ends at ${fmtClock(s.currentEnd(Calendar.getInstance()))}.")
                } else {
                    startActivity(
                        Intent(this, ScheduleActivity::class.java).putExtra(ScheduleActivity.EXTRA_ID, s.id)
                    )
                }
            }
            column.addView(c)
        }
        column.addView(actionButton("Add a schedule", Colors.CARD2) {
            startActivity(Intent(this, ScheduleActivity::class.java))
        })

        column.addView(
            label(
                "While any block is running, FocusLock's own App info, Accessibility switch, uninstall screen and the " +
                    "Date & time page are locked too, so you can't switch it off in a weak moment.",
                12f, Colors.MUTED
            ).also { it.setPadding(dp(4), dp(20), dp(4), 0) }
        )
    }
}
