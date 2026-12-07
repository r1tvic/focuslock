package com.ritvic.focuslock

import android.app.Activity
import android.content.Intent
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView

/** Lets you tick the apps to block. Returns the chosen package names. */
class AppPickerActivity : Activity() {

    companion object {
        const val EXTRA_SELECTED = "selected"
    }

    private class AppItem(val pkg: String, val name: String, val icon: Drawable)

    private var all: List<AppItem> = emptyList()
    private var shown: List<AppItem> = emptyList()
    private val selected = LinkedHashSet<String>()
    private lateinit var adapter: BaseAdapter
    private lateinit var doneButton: Button
    private lateinit var search: EditText
    private lateinit var loading: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        intent.getStringArrayListExtra(EXTRA_SELECTED)?.let { selected.addAll(it) }

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(Colors.BG)
        root.fitsSystemWindows = true
        root.setPadding(dp(16), dp(10), dp(16), dp(12))

        search = EditText(this)
        search.hint = "Search apps"
        search.setTextColor(Colors.TEXT)
        search.setHintTextColor(Colors.MUTED)
        search.isSingleLine = true
        search.background = rounded(Colors.CARD, dp(12).toFloat())
        search.setPadding(dp(14), dp(12), dp(14), dp(12))
        root.addView(search, LinearLayout.LayoutParams(MATCH, WRAP))

        loading = label("Loading apps…", 14f, Colors.MUTED)
        loading.setPadding(dp(4), dp(12), 0, 0)
        root.addView(loading)

        val list = ListView(this)
        list.divider = null
        root.addView(list, LinearLayout.LayoutParams(MATCH, 0, 1f).also { it.topMargin = dp(6) })

        doneButton = actionButton("Done") { finishWithResult() }
        root.addView(doneButton)
        setContentView(root)

        adapter = object : BaseAdapter() {
            override fun getCount(): Int = shown.size
            override fun getItem(position: Int): Any = shown[position]
            override fun getItemId(position: Int): Long = position.toLong()
            override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
                val row = (convertView as? LinearLayout) ?: makeRow()
                val item = shown[position]
                (row.getChildAt(0) as ImageView).setImageDrawable(item.icon)
                (row.getChildAt(1) as TextView).text = item.name
                (row.getChildAt(2) as CheckBox).isChecked = item.pkg in selected
                return row
            }
        }
        list.adapter = adapter
        list.setOnItemClickListener { _, _, position, _ ->
            val pkg = shown[position].pkg
            if (!selected.remove(pkg)) selected.add(pkg)
            adapter.notifyDataSetChanged()
            updateDone()
        }

        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                applyFilter()
            }
        })

        updateDone()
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
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(dp(6), dp(8), dp(6), dp(8))

        val img = ImageView(this)
        row.addView(img, LinearLayout.LayoutParams(dp(40), dp(40)))

        val name = label("", 16f)
        name.setPadding(dp(14), 0, dp(8), 0)
        row.addView(name, LinearLayout.LayoutParams(0, WRAP, 1f))

        val box = CheckBox(this)
        box.isClickable = false
        box.isFocusable = false
        row.addView(box, LinearLayout.LayoutParams(WRAP, WRAP))
        return row
    }

    private fun updateDone() {
        doneButton.text = if (selected.isEmpty()) "Done" else "Done · ${selected.size} selected"
    }

    private fun finishWithResult() {
        setResult(RESULT_OK, Intent().putStringArrayListExtra(EXTRA_SELECTED, ArrayList(selected)))
        finish()
    }
}
