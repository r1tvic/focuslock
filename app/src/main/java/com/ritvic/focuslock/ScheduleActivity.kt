package com.ritvic.focuslock

import android.app.AlertDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.os.Bundle
import android.text.format.DateFormat
import android.view.Gravity
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Calendar

/** Create or edit a repeating block window. A schedule can't be edited or deleted while it's running. */
class ScheduleActivity : BaseActivity() {

    companion object {
        const val EXTRA_ID = "id"
        private val FULL_DAYS = arrayOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
    }

    private var scheduleId = -1L
    private val apps = ArrayList<String>()
    private var startMin = 23 * 60
    private var endMin = 7 * 60
    private val dayOn = BooleanArray(7) { true }
    private val dayViews = ArrayList<TextView>()

    private lateinit var nameEdit: EditText
    private lateinit var appsBox: LinearLayout
    private lateinit var startTime: TextView
    private lateinit var endTime: TextView
    private lateinit var endNote: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        scheduleId = intent.getLongExtra(EXTRA_ID, -1L)
        val existing = if (scheduleId >= 0) Store.schedule(this, scheduleId) else null

        if (existing != null) {
            if (existing.isActive(Calendar.getInstance())) {
                toast("This schedule is running. You can edit it after it ends.")
                finish()
                return
            }
            apps.addAll(existing.packages)
            startMin = existing.startMin
            endMin = existing.endMin
            for (i in 0..6) dayOn[i] = existing.dayOn(i)
        }
        if (savedInstanceState != null) {
            apps.clear()
            savedInstanceState.getStringArrayList("apps")?.let { apps.addAll(it) }
            startMin = savedInstanceState.getInt("start", startMin)
            endMin = savedInstanceState.getInt("end", endMin)
            savedInstanceState.getBooleanArray("days")?.copyInto(dayOn)
        }

        val page = screen()
        page.addView(
            topBar(
                if (existing == null) "New schedule" else "Edit schedule",
                "Blocks your chosen apps at the same time on the days you pick."
            )
        )

        // ---------- Name ----------
        page.addView(sectionHeader("Name"))
        nameEdit = inputField("e.g. Night, Study hours")
        nameEdit.setText(existing?.name ?: "Night")
        page.addView(nameEdit)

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

        // ---------- Time ----------
        page.addView(sectionHeader("Time"))
        val times = row(Gravity.TOP)
        val fromTile = timeTile("From") { pickTime(true) }
        startTime = fromTile.getChildAt(1) as TextView
        val toTile = timeTile("Until") { pickTime(false) }
        endTime = toTile.getChildAt(1) as TextView
        endNote = text("", 12.5f, Palette.ACCENT, Fonts.sansMedium)
        toTile.addView(endNote)
        times.addView(fromTile, LinearLayout.LayoutParams(0, WRAP, 1f).also { it.rightMargin = dp(6) })
        times.addView(toTile, LinearLayout.LayoutParams(0, WRAP, 1f).also { it.leftMargin = dp(6) })
        page.addView(times)

        // ---------- Days ----------
        page.addView(sectionHeader("Repeat on"))
        val daysCard = surface(padDp = 16)
        val dayRow = row()
        dayRow.gravity = Gravity.CENTER
        val letters = arrayOf("M", "T", "W", "T", "F", "S", "S")
        for (i in 0..6) {
            val d = text(letters[i], 14f, Palette.TEXT, Fonts.sansSemi)
            d.gravity = Gravity.CENTER
            d.contentDescription = FULL_DAYS[i]
            d.setOnClickListener {
                dayOn[i] = !dayOn[i]
                refreshDays()
            }
            val lp = LinearLayout.LayoutParams(0, dp(40), 1f)
            lp.setMargins(dp(3), 0, dp(3), 0)
            dayRow.addView(d, lp)
            dayViews.add(d)
        }
        daysCard.addView(dayRow)

        val quick = row()
        quick.setPadding(0, dp(14), 0, 0)
        quick.addView(choiceChip("Every day") { setDays(0b1111111) })
        quick.addView(choiceChip("Weekdays") { setDays(0b0011111) })
        quick.addView(choiceChip("Weekends") { setDays(0b1100000) })
        daysCard.addView(quick)
        page.addView(daysCard)

        // ---------- Actions ----------
        page.addView(space(10))
        page.addView(primaryButton(if (existing == null) "Create schedule" else "Save changes") { save() })
        if (existing != null) {
            page.addView(ghostButton("Delete schedule", Palette.BAD) { confirmDelete() })
        }

        refreshApps()
        refreshTimes()
        refreshDays()
    }

    private fun timeTile(label: String, onClick: () -> Unit): LinearLayout {
        val tile = surface(padDp = 16)
        tile.tappable(Palette.SURFACE, Palette.BORDER, 22f) { onClick() }
        tile.addView(overline(label))
        val t = text("", 26f, Palette.TEXT, Fonts.serifMedium)
        t.setPadding(0, dp(6), 0, dp(2))
        tile.addView(t)
        return tile
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putStringArrayList("apps", ArrayList(apps))
        outState.putInt("start", startMin)
        outState.putInt("end", endMin)
        outState.putBooleanArray("days", dayOn)
    }

    private fun pickTime(isStart: Boolean) {
        val current = if (isStart) startMin else endMin
        TimePickerDialog(
            this,
            { _, h, m ->
                if (isStart) startMin = h * 60 + m else endMin = h * 60 + m
                refreshTimes()
            },
            current / 60, current % 60, DateFormat.is24HourFormat(this)
        ).show()
    }

    private fun setDays(mask: Int) {
        for (i in 0..6) dayOn[i] = ((mask shr i) and 1) == 1
        refreshDays()
    }

    private fun refreshApps() {
        appsBox.removeAllViews()
        if (apps.isEmpty()) {
            appsBox.addView(text("No apps chosen yet.", 14f, Palette.MUTED))
        } else {
            appsBox.addView(iconStack(apps, 34, 6))
            appsBox.addView(
                text(appsSummary(apps), 15f, Palette.TEXT, Fonts.sansMedium).also { it.setPadding(0, dp(10), 0, 0) }
            )
        }
    }

    private fun refreshTimes() {
        startTime.text = fmtMinOfDay(startMin)
        endTime.text = fmtMinOfDay(endMin)
        endNote.text = if (endMin <= startMin) "next day" else ""
    }

    private fun refreshDays() {
        for (i in 0..6) {
            val v = dayViews[i]
            val on = dayOn[i]
            v.pressable(
                if (on) oval(Palette.ESPRESSO) else oval(Palette.SURFACE, Palette.BORDER, dp(1)),
                if (on) Palette.RIPPLE_ON_DARK else Palette.RIPPLE
            )
            v.setTextColor(if (on) Palette.ON_DARK else Palette.MUTED)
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

    private fun stillLocked(): Boolean {
        val old = if (scheduleId >= 0) Store.schedule(this, scheduleId) else null
        if (old != null && old.isActive(Calendar.getInstance())) {
            toast("This schedule started running, so it can't be changed until it ends.")
            finish()
            return true
        }
        return false
    }

    private fun save() {
        if (stillLocked()) return
        var mask = 0
        for (i in 0..6) if (dayOn[i]) mask = mask or (1 shl i)
        when {
            apps.isEmpty() -> { toast("Choose at least one app."); return }
            mask == 0 -> { toast("Choose at least one day."); return }
            startMin == endMin -> { toast("Start and end can't be the same time."); return }
        }
        val name = nameEdit.text.toString().trim().ifEmpty { "Schedule" }
        val s = Schedule(
            id = if (scheduleId >= 0) scheduleId else System.currentTimeMillis(),
            name = name,
            packages = apps.toSet(),
            startMin = startMin,
            endMin = endMin,
            days = mask,
        )
        val doSave = {
            Store.saveSchedule(this, s)
            toast(if (s.isActive(Calendar.getInstance())) "Saved — it's running right now." else "Schedule saved.")
            finish()
        }
        if (s.isActive(Calendar.getInstance())) {
            AlertDialog.Builder(this)
                .setTitle("This starts right now")
                .setMessage(
                    "\"$name\" will block ${appsSummary(apps)} immediately, until " +
                        "${fmtClock(s.currentEnd(Calendar.getInstance()))}. It can't be cancelled once saved."
                )
                .setPositiveButton("Save and start") { _, _ -> doSave() }
                .setNegativeButton("Cancel", null)
                .show()
        } else {
            doSave()
        }
    }

    private fun confirmDelete() {
        if (stillLocked()) return
        AlertDialog.Builder(this)
            .setTitle("Delete this schedule?")
            .setMessage("It will stop blocking apps.")
            .setPositiveButton("Delete") { _, _ ->
                if (!stillLocked()) {
                    Store.deleteSchedule(this, scheduleId)
                    finish()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}
