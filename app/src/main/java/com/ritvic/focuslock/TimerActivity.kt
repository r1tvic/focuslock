package com.ritvic.focuslock

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.TextView

/** Block chosen apps for a set amount of time, starting now. */
class TimerActivity : Activity() {

    private val apps = ArrayList<String>()
    private lateinit var appsText: TextView
    private lateinit var hours: NumberPicker
    private lateinit var minutes: NumberPicker
    private lateinit var summary: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = "Focus timer"
        savedInstanceState?.getStringArrayList("apps")?.let { apps.addAll(it) }
        val col = screen()

        col.addView(
            label(
                "Pick apps and how long to block them. Once started it can't be stopped or shortened — only extended.",
                14f, Colors.MUTED
            )
        )

        // Apps
        col.addView(sectionTitle("Apps to block"))
        val appsCard = card()
        appsText = label("", 15f)
        appsCard.addView(appsText)
        appsCard.addView(actionButton("Choose apps", Colors.CARD2) {
            @Suppress("DEPRECATION")
            startActivityForResult(
                Intent(this, AppPickerActivity::class.java)
                    .putStringArrayListExtra(AppPickerActivity.EXTRA_SELECTED, ArrayList(apps)),
                1
            )
        })
        col.addView(appsCard)

        // Duration
        col.addView(sectionTitle("For how long"))
        val durCard = card()
        val quick = LinearLayout(this)
        quick.orientation = LinearLayout.HORIZONTAL
        for ((text, mins) in listOf("15m" to 15, "30m" to 30, "1h" to 60, "2h" to 120, "4h" to 240)) {
            quick.addView(chip(text) { setDuration(mins) })
        }
        durCard.addView(quick)

        val pickers = LinearLayout(this)
        pickers.orientation = LinearLayout.HORIZONTAL
        pickers.gravity = Gravity.CENTER
        hours = NumberPicker(this)
        hours.minValue = 0
        hours.maxValue = 48
        minutes = NumberPicker(this)
        minutes.minValue = 0
        minutes.maxValue = 59
        hours.setOnValueChangedListener { _, _, _ -> updateSummary() }
        minutes.setOnValueChangedListener { _, _, _ -> updateSummary() }
        pickers.addView(hours)
        pickers.addView(label("  hours     ", 15f, Colors.MUTED))
        pickers.addView(minutes)
        pickers.addView(label("  min", 15f, Colors.MUTED))
        durCard.addView(pickers, LinearLayout.LayoutParams(MATCH, WRAP).also { it.topMargin = dp(8) })
        col.addView(durCard)

        summary = label("", 14f, Colors.MUTED)
        summary.setPadding(dp(4), dp(12), dp(4), 0)
        col.addView(summary)

        col.addView(actionButton("Start blocking") { confirmStart() })

        setDuration(savedInstanceState?.getInt("mins", 30) ?: 30)
        refreshApps()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putStringArrayList("apps", ArrayList(apps))
        outState.putInt("mins", totalMinutes())
    }

    private fun totalMinutes(): Int = hours.value * 60 + minutes.value

    private fun setDuration(mins: Int) {
        hours.value = mins / 60
        minutes.value = mins % 60
        updateSummary()
    }

    private fun updateSummary() {
        val mins = totalMinutes()
        summary.text = if (mins == 0) "Choose a duration."
        else "Blocks until ${fmtClock(System.currentTimeMillis() + mins * 60_000L)} (${fmtDuration(mins * 60_000L)})."
    }

    private fun refreshApps() {
        appsText.text = appsSummary(apps)
    }

    @Deprecated("Uses the classic activity result API to avoid extra libraries")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 1 && resultCode == RESULT_OK && data != null) {
            apps.clear()
            data.getStringArrayListExtra(AppPickerActivity.EXTRA_SELECTED)?.let { apps.addAll(it) }
            refreshApps()
        }
    }

    private fun confirmStart() {
        val mins = totalMinutes()
        if (apps.isEmpty()) {
            toast("Choose at least one app first.")
            return
        }
        if (mins == 0) {
            toast("Choose how long to block for.")
            return
        }
        val duration = mins * 60_000L
        AlertDialog.Builder(this)
            .setTitle("Start the block?")
            .setMessage(
                "${appsSummary(apps)}\n\nBlocked for ${fmtDuration(duration)}, until " +
                    "${fmtClock(System.currentTimeMillis() + duration)}.\n\nYou won't be able to cancel this."
            )
            .setPositiveButton("Start") { _, _ ->
                Store.addTimer(this, apps, System.currentTimeMillis() + duration)
                if (!isServiceEnabled(this)) {
                    toast("Saved — but blocking is OFF. Turn on FocusLock in Accessibility settings.")
                } else {
                    toast("Blocked. Go do something better!")
                }
                finish()
            }
            .setNegativeButton("Not now", null)
            .show()
    }
}
