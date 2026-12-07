package com.ritvic.focuslock

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.widget.LinearLayout
import java.util.Calendar

class MainActivity : BaseActivity() {

    private lateinit var page: LinearLayout
    private val handler = Handler(Looper.getMainLooper())
    private val refresher = object : Runnable {
        override fun run() {
            render()
            handler.postDelayed(this, 30_000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        page = screen()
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
        page.removeAllViews()
        val now = System.currentTimeMillis()
        val active = Store.activeBlocks(this, now)
        val serviceOn = isServiceEnabled(this)

        // ---------- Header ----------
        val top = row()
        top.setPadding(dp(2), dp(16), 0, 0)
        top.addView(overline(todayLine()), LinearLayout.LayoutParams(0, WRAP, 1f))
        top.addView(
            if (serviceOn) pill("●  Protection on", Palette.GOOD_SOFT, Palette.GOOD)
            else pill("●  Protection off", Palette.BAD_SOFT, Palette.BAD)
        )
        page.addView(top)

        val headline = text(greeting(), 38f, Palette.TEXT, Fonts.serifMedium)
        headline.setPadding(0, dp(18), 0, 0)
        page.addView(headline)

        val sub = text(
            when (active.size) {
                0 -> "Nothing is blocked right now. Stay intentional."
                1 -> "1 app is resting right now."
                else -> "${active.size} apps are resting right now."
            },
            16f, Palette.BODY
        )
        sub.setPadding(0, dp(6), 0, dp(8))
        page.addView(sub)

        // ---------- Setup card (only when the blocker is off) ----------
        if (!serviceOn) {
            val setup = surface(bg = Palette.BAD_SOFT, stroke = null)
            setup.addView(text("Turn on protection", 21f, Palette.TEXT, Fonts.serifMedium))
            setup.addView(
                text(
                    "FocusLock needs Accessibility access to notice when a blocked app opens. " +
                        "Nothing is blocked until it's on.\n\n" +
                        "1.  Open Accessibility settings → Downloaded apps → FocusLock → turn it on.\n" +
                        "2.  If you see \"Restricted setting\": Open App info → ⋮ → Allow restricted settings, then repeat step 1.",
                    14f, Palette.BODY
                ).also { it.setPadding(0, dp(8), 0, dp(4)) }
            )
            setup.addView(primaryButton("Open Accessibility settings") {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            })
            setup.addView(outlineButton("Open App info") {
                startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(Uri.parse("package:$packageName"))
                )
            })
            page.addView(setup)
        }

        // ---------- Focus session hero ----------
        val hero = surface(bg = Palette.ESPRESSO, stroke = null, radiusDp = 26f, padDp = 22)
        hero.tappable(Palette.ESPRESSO, null, 26f, Palette.RIPPLE_ON_DARK) {
            startActivity(Intent(this, TimerActivity::class.java))
        }
        hero.addView(overline("Focus session", Palette.ON_DARK_MUTED))
        hero.addView(
            text("Block apps for a while", 26f, Palette.ON_DARK, Fonts.serifMedium)
                .also { it.setPadding(0, dp(8), 0, 0) }
        )
        hero.addView(
            text("Pick the apps and a duration. There's no way out until the timer ends.", 14f, Palette.ON_DARK_MUTED)
                .also { it.setPadding(0, dp(6), 0, dp(16)) }
        )
        val start = pill("Start a session  →", Palette.ACCENT, Palette.ON_DARK)
        start.textSize = 14f
        start.setPadding(dp(16), dp(10), dp(16), dp(10))
        hero.addView(start, LinearLayout.LayoutParams(WRAP, WRAP))
        hero.layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).margins(top = dp(16))
        page.addView(hero)

        // ---------- Blocked right now ----------
        page.addView(sectionHeader("Blocked right now"))
        val activeCard = surface()
        if (active.isEmpty()) {
            activeCard.addView(text("You're free to use every app. Start a session or add a schedule to block some.", 14f, Palette.MUTED))
        } else {
            val entries = active.entries.sortedBy { it.value.until }
            entries.forEachIndexed { i, (pkg, block) ->
                val r = row()
                r.addView(appIcon(pkg, 42))
                val info = column()
                info.setPadding(dp(14), 0, dp(8), 0)
                info.addView(text(appLabel(pkg), 16f, Palette.TEXT, Fonts.sansSemi))
                info.addView(text("${block.reason} · until ${fmtClock(block.until)}", 13f, Palette.MUTED))
                r.addView(info, LinearLayout.LayoutParams(0, WRAP, 1f))
                r.addView(text(fmtDuration(block.until - now), 18f, Palette.TEXT, Fonts.serifMedium))
                activeCard.addView(r)

                val bar = ProgressLine(this)
                val total = (block.until - block.start).coerceAtLeast(1L)
                bar.fraction = (now - block.start).toFloat() / total
                activeCard.addView(bar, LinearLayout.LayoutParams(MATCH, dp(5)).margins(top = dp(12)))
                if (i < entries.size - 1) activeCard.addView(space(18))
            }
        }
        page.addView(activeCard)

        // ---------- Schedules ----------
        page.addView(sectionHeader("Schedules", "+ New") {
            startActivity(Intent(this, ScheduleActivity::class.java))
        })
        val schedules = Store.schedules(this).sortedBy { it.startMin }
        if (schedules.isEmpty()) {
            val empty = surface(bg = Palette.BG, stroke = Palette.BORDER)
            empty.tappable(Palette.BG, Palette.BORDER, 22f) {
                startActivity(Intent(this, ScheduleActivity::class.java))
            }
            empty.addView(text("No schedules yet", 18f, Palette.TEXT, Fonts.serifMedium))
            empty.addView(
                text("For example: Instagram and YouTube, every night from 11 PM to 7 AM. Tap to create one.", 14f, Palette.MUTED)
                    .also { it.setPadding(0, dp(4), 0, 0) }
            )
            page.addView(empty)
        }
        val cal = Calendar.getInstance()
        for (s in schedules) page.addView(scheduleCard(s, cal))

        val foot = text(
            "While a block is running, FocusLock's App info, its Accessibility switch, its uninstall screen and the " +
                "Date & time page are locked too.",
            12.5f, Palette.MUTED
        )
        foot.gravity = Gravity.CENTER
        foot.setPadding(dp(12), dp(32), dp(12), 0)
        page.addView(foot)
    }

    private fun scheduleCard(s: Schedule, cal: Calendar): LinearLayout {
        val running = s.isActive(cal)
        val card = surface()
        card.tappable(Palette.SURFACE, Palette.BORDER, 22f) {
            if (s.isActive(Calendar.getInstance())) {
                toast("\"${s.name}\" is running. You can edit it after it ends at ${fmtClock(s.currentEnd(Calendar.getInstance()))}.")
            } else {
                startActivity(Intent(this, ScheduleActivity::class.java).putExtra(ScheduleActivity.EXTRA_ID, s.id))
            }
        }

        val head = row()
        head.addView(text(s.name, 21f, Palette.TEXT, Fonts.serifMedium), LinearLayout.LayoutParams(0, WRAP, 1f))
        if (running) head.addView(pill("Running", Palette.ACCENT_SOFT, Palette.ACCENT))
        card.addView(head)

        card.addView(
            text("${fmtMinOfDay(s.startMin)} – ${fmtMinOfDay(s.endMin)}", 15f, Palette.BODY, Fonts.sansSemi)
                .also { it.setPadding(0, dp(4), 0, 0) }
        )

        // Day dots: M T W T F S S
        val days = row()
        days.setPadding(0, dp(12), 0, dp(12))
        val letters = arrayOf("M", "T", "W", "T", "F", "S", "S")
        for (i in 0..6) {
            val on = s.dayOn(i)
            val d = text(letters[i], 11.5f, if (on) Palette.ON_DARK else Palette.MUTED, Fonts.sansSemi)
            d.gravity = Gravity.CENTER
            d.background = if (on) oval(Palette.ESPRESSO) else oval(Palette.SURFACE, Palette.BORDER, dp(1))
            val lp = LinearLayout.LayoutParams(dp(26), dp(26))
            lp.rightMargin = dp(5)
            days.addView(d, lp)
        }
        card.addView(days)

        val apps = row()
        apps.addView(iconStack(s.packages, 30))
        apps.addView(
            text(appsSummary(s.packages), 13f, Palette.MUTED).also { it.setPadding(dp(10), 0, 0, 0) },
            LinearLayout.LayoutParams(0, WRAP, 1f)
        )
        card.addView(apps)

        if (running) {
            card.addView(
                text("Locked until ${fmtClock(s.currentEnd(cal))}", 13f, Palette.ACCENT, Fonts.sansMedium)
                    .also { it.setPadding(0, dp(12), 0, 0) }
            )
        }
        return card
    }
}
