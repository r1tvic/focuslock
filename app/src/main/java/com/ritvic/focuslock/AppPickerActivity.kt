package com.ritvic.focuslock

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView

/** Lets you tick the apps to block. Returns the chosen package names. */
class AppPickerActivity : BaseActivity() {

    companion object {
        const val EXTRA_SELECTED = "selected"
    }

    private class AppItem(val pkg: String, val name: String, val icon: Drawable)

    private var all: List<AppItem> = emptyList()
    private var shown: List<AppItem> = emptyList()
    private val selected = LinkedHashSet<String>()
    private lateinit var adapter: BaseAdapter
    private lateinit var doneButton: TextView
    private lateinit var countView: TextView
    private lateinit var search: EditText
    private lateinit var loading: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        intent.getStringArrayListExtra(EXTRA_SELECTED)?.let { selected.addAll(it) }

        val root = column()
        root.setBackgroundColor(Palette.BG)
        root.fitsSystemWindows = true
        root.setPadding(dp(20), dp(8), dp(20), dp(16))

        root.addView(topBar("Choose apps"))
        countView = text("", 15f, Palette.BODY)
        countView.setPadding(0, dp(6), 0, dp(4))
        root.addView(countView)

        search = inputField("Search apps")
        root.addView(search)

        loading = text("Loading your apps…", 14f, Palette.MUTED)
        loading.setPadding(dp(4), dp(16), 0, 0)
        root.addView(loading)

        val list = ListView(this)
        list.divider = null
        list.dividerHeight = 0
        list.selector = ColorDrawable(Color.TRANSPARENT)
        list.isVerticalScrollBarEnabled = false
        list.clipToPadding = false
        list.setPadding(0, dp(8), 0, dp(8))
        root.addView(list, LinearLayout.LayoutParams(MATCH, 0, 1f).margins(top = dp(6)))

        doneButton = primaryButton("Done") { finishWithResult() }
        root.addView(doneButton)
        setContentView(root)

        adapter = object : BaseAdapter() {
            override fun getCount(): Int = shown.size
            override fun getItem(position: Int): Any = shown[position]
            override fun getItemId(position: Int): Long = position.toLong()
            override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
                val row = (convertView as? LinearLayout) ?: makeRow()
                bindRow(row, shown[position])
                return row
            }
        }
        list.adapter = adapter
        list.setOnItemClickListener { _, _, position, _ ->
            val pkg = shown[position].pkg
            if (!selected.remove(pkg)) selected.add(pkg)
            adapter.notifyDataSetChanged()
            updateCount()
        }

        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                applyFilter()
            }
        })

        updateCount()
        Thread {
            val apps = loadApps()
            runOnUiThread {
                all = apps
                loading.visibility = View.GONE
                applyFilter()
            }
        }.start()
    }

    private fun loadApps(): List<AppItem> {
        val pm = packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val seen = HashSet<String>()
        val items = ArrayList<AppItem>()
        @Suppress("DEPRECATION")
        val activities = pm.queryIntentActivities(launcherIntent, 0)
        for (ri in activities) {
            val pkg = ri.activityInfo.packageName
            if (pkg == packageName || !seen.add(pkg)) continue
            items.add(AppItem(pkg, ri.loadLabel(pm).toString(), ri.loadIcon(pm)))
        }
        // Already-chosen apps first, then alphabetical.
        return items.sortedWith(compareBy<AppItem>({ it.pkg !in selected }, { it.name.lowercase() }))
    }

    private fun applyFilter() {
        val q = search.text.toString().trim().lowercase()
        shown = if (q.isEmpty()) all else all.filter { it.name.lowercase().contains(q) }
        adapter.notifyDataSetChanged()
    }

    private fun makeRow(): LinearLayout {
        val r = row()
        r.setPadding(dp(12), dp(10), dp(12), dp(10))
        r.layoutParams = android.widget.AbsListView.LayoutParams(MATCH, WRAP)

        val img = ImageView(this)
        r.addView(img, LinearLayout.LayoutParams(dp(42), dp(42)))

        val name = text("", 16f, Palette.TEXT, Fonts.sansMedium)
        name.setPadding(dp(14), 0, dp(8), 0)
        r.addView(name, LinearLayout.LayoutParams(0, WRAP, 1f))

        val check = text("", 14f, Palette.ON_DARK, Fonts.sansBold)
        check.gravity = Gravity.CENTER
        r.addView(check, LinearLayout.LayoutParams(dp(26), dp(26)))
        return r
    }

    private fun bindRow(row: LinearLayout, item: AppItem) {
        val on = item.pkg in selected
        row.background = roundRect(if (on) Palette.ACCENT_SOFT else Color.TRANSPARENT, dpf(16f))
        (row.getChildAt(0) as ImageView).setImageDrawable(item.icon)
        (row.getChildAt(1) as TextView).text = item.name
        val check = row.getChildAt(2) as TextView
        check.text = if (on) "✓" else ""
        check.background = if (on) oval(Palette.ACCENT) else oval(Color.TRANSPARENT, Palette.BORDER, dp(2))
    }

    private fun updateCount() {
        countView.text = when (selected.size) {
            0 -> "Tap the apps you want to block."
            1 -> "1 app selected"
            else -> "${selected.size} apps selected"
        }
        doneButton.text = if (selected.isEmpty()) "Done" else "Done · ${selected.size}"
    }

    private fun finishWithResult() {
        setResult(RESULT_OK, Intent().putStringArrayListExtra(EXTRA_SELECTED, ArrayList(selected)))
        finish()
    }
}
