package com.ritvic.focuslock

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView

/** Block chosen apps for a set amount of time, starting now. */
class TimerActivity : BaseActivity() {

    private val apps = ArrayList<String>()
    private var totalMin = 30
    private lateinit var appsBox: LinearLayout
    private lateinit var display: TextView
    private lateinit var endsAt: TextView
    private val presets = listOf("15m" to 15, "30m" to 30, "1h" to 60, "2h" to 120, "4h" to 240)
    private val presetChips = ArrayList<TextView>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        savedInstanceState?.getStringArrayList("apps")?.let { apps.addAll(it) }
        totalMin = savedInstanceState?.getInt("mins", 30) ?: 30

        val page = screen()
        page.addView(topBar("Focus session", "Once it starts, it can't be stopped or shortened — only extended."))

        // ---------- Apps ----------
        page.addView(sectionHeader("Apps to block"))
        val appsCard = surface()
        appsBox = column()
        appsCard.addView(appsBox)
        appsCard.addView(secondaryButton("Choose apps") {
            @Suppress("DEPRECATION")
            startActivityForResult(
                Intent(this, AppPickerActivity::class.java)
                    .putStringArrayListExtra(AppPickerActivity.EXTRA_SELECTED, ArrayList(apps)),
                1
            )
        })
        page.addView(appsCard)

        // ---------- Duration ----------
        page.addView(sectionHeader("Duration"))
        val durCard = surface(padDp = 20)

        val stepper = row()
        val minus = stepButton("−") { step(-1) }
        val plus = stepButton("+") { step(+1) }
        display = text("", 46f, Palette.TEXT, Fonts.serifMedium)
        display.gravity = Gravity.CENTER
        stepper.addView(minus)
        stepper.addView(display, LinearLayout.LayoutParams(0, WRAP, 1f))
        stepper.addView(plus)
        durCard.addView(stepper)

        endsAt = text("", 14f, Palette.MUTED, Fonts.sansMedium)
        endsAt.gravity = Gravity.CENTER
        endsAt.setPadding(0, dp(4), 0, dp(18))
        durCard.addView(endsAt)

        val chips = row()
        for ((label, mins) in presets) {
            val c = choiceChip(label) { setDuration(mins) }
            presetChips.add(c)
            chips.addView(c)
        }
        durCard.addView(chips)
        page.addView(durCard)

        page.addView(space(8))
        page.addView(primaryButton("Start focus session") { confirmStart() })

        setDuration(totalMin)
        refreshApps()
    }

    private fun stepButton(symbol: String, onClick: () -> Unit): TextView {
        val b = text(symbol, 24f, Palette.TEXT, Fonts.sansMedium)
        b.gravity = Gravity.CENTER
        b.pressable(oval(Palette.SURFACE2))
        b.setOnClickListener { onClick() }
        b.layoutParams = LinearLayout.LayoutParams(dp(52), dp(52))
        return b
    }

    /** Steps of 5 min under an hour, 15 min above. */
    private fun step(direction: Int) {
        val size = if (totalMin < 60 || (totalMin == 60 && direction < 0)) 5 else 15
        val next = (totalMin / size) * size + direction * size
        setDuration(next.coerceIn(5, 48 * 60))
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putStringArrayList("apps", ArrayList(apps))
        outState.putInt("mins", totalMin)
    }

    private fun setDuration(mins: Int) {
        totalMin = mins
        display.text = fmtDuration(mins * 60_000L)
        endsAt.text = "Ends at ${fmtClock(System.currentTimeMillis() + mins * 60_000L)}"
        presets.forEachIndexed { i, p -> presetChips[i].setChipSelected(p.second == mins) }
    }

    private fun refreshApps() {
        appsBox.removeAllViews()
        if (apps.isEmpty()) {
            appsBox.addView(text("No apps chosen yet. Pick the ones that eat your time.", 14f, Palette.MUTED))
        } else {
            val r = row()
            r.addView(iconStack(apps, 34, 6))
            appsBox.addView(r)
            appsBox.addView(
                text(appsSummary(apps), 15f, Palette.TEXT, Fonts.sansMedium).also { it.setPadding(0, dp(10), 0, 0) }
            )
        }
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
        if (apps.isEmpty()) {
            toast("Choose at least one app first.")
            return
        }
        val duration = totalMin * 60_000L
        AlertDialog.Builder(this)
            .setTitle("Start the session?")
            .setMessage(
                "${appsSummary(apps)} will be blocked for ${fmtDuration(duration)}, until " +
                    "${fmtClock(System.currentTimeMillis() + duration)}.\n\nYou won't be able to cancel this."
            )
            .setPositiveButton("Start") { _, _ ->
                Store.addTimer(this, apps, System.currentTimeMillis() + duration)
                if (!isServiceEnabled(this)) {
                    toast("Saved — but protection is off. Turn on FocusLock in Accessibility settings.")
                } else {
                    toast("Session started. Go do something better.")
                }
                finish()
            }
            .setNegativeButton("Not now", null)
            .show()
    }
}
