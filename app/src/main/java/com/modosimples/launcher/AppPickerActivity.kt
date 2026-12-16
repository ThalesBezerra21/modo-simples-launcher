package com.modosimples.launcher

import android.app.Activity
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import com.modosimples.launcher.Ui.dp
import com.modosimples.launcher.Ui.padForSystemBars

/** Lista de todos os apps com caixas de seleção. A ordem de seleção define a ordem na tela. */
class AppPickerActivity : Activity() {

    private lateinit var prefs: Prefs
    private lateinit var selected: LinkedHashSet<String>
    private lateinit var counter: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        selected = LinkedHashSet(prefs.allowedApps)
        val apps = Apps.launchable(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Ui.BG)
        }
        root.padForSystemBars(dp(16), dp(16), dp(16), dp(16))
        root.addView(Ui.text(this, "Apps do modo simples", 26f, bold = true))
        counter = Ui.text(this, "", 15f, Ui.MUTED).apply { setPadding(0, dp(4), 0, dp(8)) }
        root.addView(counter)
        updateCounter()

        val list = ListView(this).apply {
            divider = null
            adapter = Adapter(apps)
            setOnItemClickListener { _, view, pos, _ ->
                val pkg = apps[pos].pkg
                if (!selected.remove(pkg)) selected.add(pkg)
                (view as LinearLayout).findViewWithTag<CheckBox>("check").isChecked = pkg in selected
                updateCounter()
            }
        }
        root.addView(list, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        root.addView(Ui.button(this, "Salvar", Ui.ACCENT) { save() }.apply { gravity = Gravity.CENTER })
        setContentView(root)
    }

    private fun updateCounter() {
        counter.text = "${selected.size} selecionado(s) · recomendado até 6 para ficar bem legível"
    }

    private fun save() {
        prefs.allowedApps = selected.toList()
        finish()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() = save()

    private inner class Adapter(val apps: List<AppEntry>) : BaseAdapter() {
        private val icons = HashMap<String, Drawable>()
        override fun getCount() = apps.size
        override fun getItem(position: Int) = apps[position]
        override fun getItemId(position: Int) = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val ctx = this@AppPickerActivity
            val row = (convertView as? LinearLayout) ?: LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(4), dp(10), dp(4), dp(10))
                addView(ImageView(ctx), LinearLayout.LayoutParams(dp(44), dp(44)))
                addView(Ui.text(ctx, "", 18f).apply { setPadding(dp(16), 0, dp(8), 0) },
                    LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                addView(CheckBox(ctx).apply {
                    tag = "check"; isClickable = false; isFocusable = false
                })
            }
            val app = apps[position]
            (row.getChildAt(0) as ImageView).setImageDrawable(icons.getOrPut(app.pkg) { app.icon(packageManager) })
            (row.getChildAt(1) as TextView).text = app.label
            (row.getChildAt(2) as CheckBox).isChecked = app.pkg in selected
            return row
        }
    }
}
