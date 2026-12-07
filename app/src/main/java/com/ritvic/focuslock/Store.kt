package com.ritvic.focuslock

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

/**
 * A repeating block window, e.g. "Night: 11:00 PM - 7:00 AM, every day".
 * Times are minutes since midnight. A window whose start is after its end crosses midnight.
 * days is a bitmask: bit 0 = Monday ... bit 6 = Sunday.
 */
data class Schedule(
    val id: Long,
    val name: String,
    val packages: Set<String>,
    val startMin: Int,
    val endMin: Int,
    val days: Int,
) {
    fun dayOn(index: Int): Boolean = ((days shr index) and 1) == 1

    fun isActive(cal: Calendar): Boolean {
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val today = dayIndex(cal)
        val yesterday = (today + 6) % 7
        return if (startMin < endMin) {
            dayOn(today) && nowMin >= startMin && nowMin < endMin
        } else {
            (dayOn(today) && nowMin >= startMin) || (dayOn(yesterday) && nowMin < endMin)
        }
    }

    /** When the currently running window started. Only meaningful while isActive() is true. */
    fun currentStart(cal: Calendar): Long {
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val start = cal.clone() as Calendar
        start.set(Calendar.HOUR_OF_DAY, startMin / 60)
        start.set(Calendar.MINUTE, startMin % 60)
        start.set(Calendar.SECOND, 0)
        start.set(Calendar.MILLISECOND, 0)
        if (startMin > endMin && nowMin < endMin) start.add(Calendar.DAY_OF_MONTH, -1)
        return start.timeInMillis
    }

    /** When the currently running window ends. Only meaningful while isActive() is true. */
    fun currentEnd(cal: Calendar): Long {
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val end = cal.clone() as Calendar
        end.set(Calendar.HOUR_OF_DAY, endMin / 60)
        end.set(Calendar.MINUTE, endMin % 60)
        end.set(Calendar.SECOND, 0)
        end.set(Calendar.MILLISECOND, 0)
        if (startMin > endMin && nowMin >= startMin) end.add(Calendar.DAY_OF_MONTH, 1)
        return end.timeInMillis
    }

    companion object {
        val DAY_NAMES = arrayOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

        /** Monday = 0 ... Sunday = 6 */
        fun dayIndex(cal: Calendar): Int = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7
    }
}

data class Block(val start: Long, val until: Long, val reason: String)

/** All app data lives in one SharedPreferences file, cached in memory for the blocking service. */
object Store {
    private const val PREFS = "focuslock"
    private const val KEY_TIMERS = "timers"
    private const val KEY_SCHEDULES = "schedules"
    private const val KEY_TIMER_STARTS = "timer_starts"

    @Volatile private var timersCache: Map<String, Long>? = null
    @Volatile private var startsCache: Map<String, Long>? = null
    @Volatile private var schedulesCache: List<Schedule>? = null

    private fun prefs(c: Context) =
        c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // ---------- Focus timers: package -> block end time (epoch millis) ----------

    fun timers(c: Context): Map<String, Long> {
        timersCache?.let { return it }
        val obj = JSONObject(prefs(c).getString(KEY_TIMERS, "{}") ?: "{}")
        val map = HashMap<String, Long>()
        for (key in obj.keys()) map[key] = obj.getLong(key)
        timersCache = map
        return map
    }

    /** package -> when its current timer block started (for progress display). */
    fun timerStarts(c: Context): Map<String, Long> {
        startsCache?.let { return it }
        val obj = JSONObject(prefs(c).getString(KEY_TIMER_STARTS, "{}") ?: "{}")
        val map = HashMap<String, Long>()
        for (key in obj.keys()) map[key] = obj.getLong(key)
        startsCache = map
        return map
    }

    private fun toJson(map: Map<String, Long>): String {
        val obj = JSONObject()
        for ((k, v) in map) obj.put(k, v)
        return obj.toString()
    }

    private fun writeTimers(c: Context, map: Map<String, Long>, starts: Map<String, Long>) {
        val keptStarts = starts.filterKeys { it in map }
        prefs(c).edit()
            .putString(KEY_TIMERS, toJson(map))
            .putString(KEY_TIMER_STARTS, toJson(keptStarts))
            .commit()
        timersCache = HashMap(map)
        startsCache = HashMap(keptStarts)
    }

    /** Adds a timer block. An existing block is only ever extended, never shortened. */
    @Synchronized
    fun addTimer(c: Context, pkgs: Collection<String>, until: Long) {
        val now = System.currentTimeMillis()
        val map = timers(c).filterValues { it > now }.toMutableMap()
        val starts = timerStarts(c).toMutableMap()
        for (p in pkgs) {
            if (map[p] == null) starts[p] = now
            map[p] = maxOf(map[p] ?: 0L, until)
        }
        writeTimers(c, map, starts)
    }

    /** Moves every timer by delta ms. Used when the phone clock is changed, so the remaining time stays the same. */
    @Synchronized
    fun shiftTimers(c: Context, delta: Long) {
        val map = timers(c).mapValues { it.value + delta }
        val starts = timerStarts(c).mapValues { it.value + delta }
        writeTimers(c, map, starts)
    }

    // ---------- Schedules ----------

    fun schedules(c: Context): List<Schedule> {
        schedulesCache?.let { return it }
        val arr = JSONArray(prefs(c).getString(KEY_SCHEDULES, "[]") ?: "[]")
        val list = ArrayList<Schedule>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val p = o.getJSONArray("pkgs")
            val pkgs = HashSet<String>()
            for (j in 0 until p.length()) pkgs.add(p.getString(j))
            list.add(
                Schedule(
                    id = o.getLong("id"),
                    name = o.optString("name", "Schedule"),
                    packages = pkgs,
                    startMin = o.getInt("start"),
                    endMin = o.getInt("end"),
                    days = o.getInt("days"),
                )
            )
        }
        schedulesCache = list
        return list
    }

    private fun writeSchedules(c: Context, list: List<Schedule>) {
        val arr = JSONArray()
        for (s in list) {
            val o = JSONObject()
            o.put("id", s.id)
            o.put("name", s.name)
            o.put("pkgs", JSONArray(s.packages.toList()))
            o.put("start", s.startMin)
            o.put("end", s.endMin)
            o.put("days", s.days)
            arr.put(o)
        }
        prefs(c).edit().putString(KEY_SCHEDULES, arr.toString()).commit()
        schedulesCache = ArrayList(list)
    }

    fun schedule(c: Context, id: Long): Schedule? = schedules(c).firstOrNull { it.id == id }

    @Synchronized
    fun saveSchedule(c: Context, s: Schedule) {
        writeSchedules(c, schedules(c).filter { it.id != s.id } + s)
    }

    @Synchronized
    fun deleteSchedule(c: Context, id: Long) {
        writeSchedules(c, schedules(c).filter { it.id != id })
    }

    // ---------- Queries used by the blocker ----------

    /** Returns the block for this app right now, or null if it may be opened. */
    fun blockFor(c: Context, pkg: String, now: Long = System.currentTimeMillis()): Block? {
        val t = timers(c)[pkg]
        var best: Block? = if (t != null && t > now) Block(timerStarts(c)[pkg] ?: now, t, "Focus session") else null
        var cal: Calendar? = null
        for (s in schedules(c)) {
            if (pkg !in s.packages) continue
            val calendar = cal ?: Calendar.getInstance().also { it.timeInMillis = now; cal = it }
            if (s.isActive(calendar)) {
                val end = s.currentEnd(calendar)
                val current = best
                if (current == null || end > current.until) best = Block(s.currentStart(calendar), end, "Schedule · ${s.name}")
            }
        }
        return best
    }

    /** Every app blocked right now, with its block. */
    fun activeBlocks(c: Context, now: Long = System.currentTimeMillis()): Map<String, Block> {
        val pkgs = HashSet<String>()
        for ((p, until) in timers(c)) if (until > now) pkgs.add(p)
        for (s in schedules(c)) pkgs.addAll(s.packages)
        val result = HashMap<String, Block>()
        for (p in pkgs) blockFor(c, p, now)?.let { result[p] = it }
        return result
    }

    fun anyActive(c: Context, now: Long = System.currentTimeMillis()): Boolean {
        if (timers(c).values.any { it > now }) return true
        val schedules = schedules(c)
        if (schedules.isEmpty()) return false
        val cal = Calendar.getInstance().also { it.timeInMillis = now }
        return schedules.any { it.packages.isNotEmpty() && it.isActive(cal) }
    }

    /** The running block that ends last (used for the "settings locked" screen). */
    fun latestBlock(c: Context, now: Long = System.currentTimeMillis()): Block =
        activeBlocks(c, now).values.maxByOrNull { it.until } ?: Block(now, now, "")
}
