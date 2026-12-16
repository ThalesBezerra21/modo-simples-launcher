package com.modosimples.launcher

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import com.modosimples.launcher.Ui.dp
import com.modosimples.launcher.Ui.padForSystemBars

/** Muda a ordem dos apps da tela simples com botões ▲ / ▼. */
class OrderActivity : Activity() {

    private lateinit var prefs: Prefs
    private lateinit var list: LinearLayout
    private var apps = mutableListOf<AppEntry>()
    private var lastMoved: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        if (!prefs.unlocked) { finish(); return }
        apps = Apps.allowed(this, prefs.allowedApps).toMutableList()

        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.padForSystemBars(dp(20), dp(20), dp(20), dp(32))
        content.addView(Ui.text(this, "Ordem dos apps", 30f, bold = true))
        content.addView(Ui.text(this,
            if (apps.isEmpty()) "Nenhum app selecionado ainda."
            else "Use ▲ e ▼ para mudar a posição. O primeiro aparece no alto da tela.",
            16f, Ui.MUTED).apply { setPadding(0, dp(6), 0, dp(12)) })
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(list)
        content.addView(Ui.button(this, "Pronto", Ui.ACCENT) { finish() }.apply { gravity = Gravity.CENTER })

        setContentView(ScrollView(this).apply {
            setBackgroundColor(Ui.BG)
            addView(content)
        })
        render()
    }

    private fun move(from: Int, to: Int) {
        if (to !in apps.indices) return
        val app = apps.removeAt(from)
        apps.add(to, app)
        lastMoved = app.pkg
        prefs.allowedApps = apps.map { it.pkg }
        render()
    }

    private fun render() {
        list.removeAllViews()
        apps.forEachIndexed { i, app ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(10), dp(10), dp(10))
                background = Ui.rounded(this@OrderActivity,
                    if (app.pkg == lastMoved) Color.rgb(30, 52, 92) else Ui.TILE, 18)
            }
            row.addView(Ui.text(this, "${i + 1}", 18f, Ui.MUTED, bold = true).apply {
                minWidth = dp(28)
            })
            row.addView(ImageView(this).apply { setImageDrawable(app.icon(packageManager)) },
                LinearLayout.LayoutParams(dp(44), dp(44)))
            row.addView(Ui.text(this, app.label, 19f).apply { setPadding(dp(14), 0, dp(8), 0) },
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(arrow("▲", "Mover ${app.label} para cima", i > 0) { move(i, i - 1) })
            row.addView(arrow("▼", "Mover ${app.label} para baixo", i < apps.lastIndex) { move(i, i + 1) })
            list.addView(row, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) })
        }
    }

    private fun arrow(symbol: String, desc: String, enabled: Boolean, onClick: () -> Unit) =
        Button(this).apply {
            text = symbol
            textSize = 18f
            setTextColor(Color.WHITE)
            contentDescription = desc
            isEnabled = enabled
            alpha = if (enabled) 1f else 0.25f
            background = Ui.rounded(this@OrderActivity, Color.rgb(58, 58, 62), 14)
            stateListAnimator = null
            setPadding(0, 0, 0, 0)
            setOnClickListener { onClick() }
            layoutParams = LinearLayout.LayoutParams(dp(52), dp(52)).apply { marginStart = dp(8) }
        }
}
