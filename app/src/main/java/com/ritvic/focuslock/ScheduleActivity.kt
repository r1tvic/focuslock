package com.ritvic.focuslock

import android.app.Activity
import android.app.AlertDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.os.Bundle
import android.text.format.DateFormat
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Calendar

/** Create or edit a repeating block window. A schedule can't be edited or deleted while it's running. */
class ScheduleActivity : Activity() {

    companion object {
        const val EXTRA_ID = "id"
    }

    private var scheduleId = -1L
    private val apps = ArrayList<String>()
    private var startMin = 23 * 60
    private var endMin = 7 * 60
    private val dayOn = BooleanArray(7) { true }
    private val dayChips = ArrayList<TextView>()

    private lateinit var nameEdit: EditText
    private lateinit var appsText: TextView
    private lateinit var startButton: Button
    private lateinit var endButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        scheduleId = intent.getLongExtra(EXTRA_ID, -1L)
        val existing = if (scheduleId >= 0) Store.schedule(this, scheduleId) else null
        title = if (existing == null) "New schedule" else "Edit schedule"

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

        val col = screen()

        // Name
        col.addView(sectionTitle("Name"))
        nameEdit = EditText(this)
        nameEdit.setText(existing?.name ?: "Night")
        nameEdit.setTextColor(Colors.TEXT)
        nameEdit.isSingleLine = true
        nameEdit.background = rounded(Colors.CARD, dp(12).toFloat())
        nameEdit.setPadding(dp(14), dp(12), dp(14), dp(12))
        col.addView(nameEdit, LinearLayout.LayoutParams(MATCH, WRAP).also { it.topMargin = dp(6) })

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

        // Times
        col.addView(sectionTitle("When"))
        val timeCard = card()
        timeCard.addView(label("From", 13f, Colors.MUTED))
        startButton = actionButton("", Colors.CARD2) { pickTime(true) }
        timeCard.addView(startButton)
        timeCard.addView(label("Until", 13f, Colors.MUTED).also { it.setPadding(0, dp(10), 0, 0) })
        endButton = actionButton("", Colors.CARD2) { pickTime(false) }
        timeCard.addView(endButton)
        timeCard.addView(
            label("If the end is earlier than the start, the block runs overnight (e.g. 11 PM – 7 AM).", 12f, Colors.MUTED)
                .also { it.setPadding(0, dp(8), 0, 0) }
        )
        col.addView(timeCard)

        // Days
        col.addView(sectionTitle("On these days"))
        val daysCard = card()
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        for (i in 0..6) {
            val c = chip(Schedule.DAY_NAMES[i]) {
                dayOn[i] = !dayOn[i]
                refreshDays()
            }
            dayChips.add(c)
            row.addView(c)
        }
        daysCard.addView(row)
        col.addView(daysCard)

        col.addView(actionButton("Save schedule") { save() }.also {
            (it.layoutParams as LinearLayout.LayoutParams).topMargin = dp(20)
        })
        if (existing != null) {
            col.addView(actionButton("Delete schedule", Colors.CARD2) { confirmDelete() })
        }

        refreshApps()
        refreshTimes()
        refreshDays()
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

    private fun refreshApps() {
        appsText.text = appsSummary(apps)
    }

    private fun refreshTimes() {
        startButton.text = fmtMinOfDay(startMin)
        endButton.text = if (endMin <= startMin) "${fmtMinOfDay(endMin)} (next day)" else fmtMinOfDay(endMin)
    }

    private fun refreshDays() {
        for (i in 0..6) dayChips[i].setChipOn(dayOn[i])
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
