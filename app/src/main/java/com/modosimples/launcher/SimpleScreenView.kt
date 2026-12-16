package com.modosimples.launcher

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Space
import android.widget.TextClock
import android.widget.TextView
import com.modosimples.launcher.Ui.dp
import com.modosimples.launcher.Ui.padForSystemBars
import java.util.Locale

/**
 * A tela simples: fundo, relógio, botão de cadeado/configurações e a grade de apps.
 * Usada pela tela inicial e, em miniatura, pela prévia da tela de Aparência.
 */
class SimpleScreenView(ctx: Context, private val interactive: Boolean = true) : FrameLayout(ctx) {

    private fun dp(v: Int) = context.dp(v)

    private val wallpaper = ImageView(ctx).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
    private val scrim = View(ctx)
    private val grid = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    private val icons = HashMap<String, Drawable>()
    val actionButton = ImageView(ctx)
    val settingsButton = ImageView(ctx)
    val emptyText = TextView(ctx)

    init {
        setBackgroundColor(Color.BLACK)
        addView(wallpaper, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(scrim, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        val content = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        if (interactive) content.padForSystemBars(dp(20), dp(20), dp(20), dp(8))
        else content.setPadding(dp(20), dp(56), dp(20), dp(8))

        // Cabeçalho
        val header = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.TOP
        }
        val clockCol = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        clockCol.addView(TextClock(ctx).apply {
            format24Hour = "HH:mm"; format12Hour = "h:mm"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 68f)
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            includeFontPadding = false
            setShadowLayer(dp(8).toFloat(), 0f, dp(2).toFloat(), Color.argb(90, 0, 0, 0))
        })
        clockCol.addView(TextClock(ctx).apply {
            val pattern = android.text.format.DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEEdMMMM")
            format24Hour = pattern; format12Hour = pattern
            setTextColor(Color.argb(220, 255, 255, 255))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setPadding(dp(2), dp(4), 0, 0)
            setShadowLayer(dp(6).toFloat(), 0f, dp(1).toFloat(), Color.argb(90, 0, 0, 0))
        })
        header.addView(clockCol, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        for (b in listOf(settingsButton, actionButton)) {
            b.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(55, 255, 255, 255))
            }
            b.setPadding(dp(13), dp(13), dp(13), dp(13))
            b.isClickable = true
        }
        settingsButton.setImageResource(R.drawable.ic_settings)
        settingsButton.contentDescription = "Configurações"
        settingsButton.alpha = 0.75f
        header.addView(settingsButton, LinearLayout.LayoutParams(dp(50), dp(50)).apply {
            topMargin = dp(10); marginEnd = dp(12)
        })
        header.addView(actionButton, LinearLayout.LayoutParams(dp(50), dp(50)).apply { topMargin = dp(10) })
        content.addView(header)

        emptyText.apply {
            setTextColor(Color.argb(220, 255, 255, 255))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(64), dp(16), dp(16))
            visibility = View.GONE
        }
        content.addView(emptyText)

        val scroll = ScrollView(ctx).apply {
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            clipToPadding = false
            addView(grid)
        }
        grid.setPadding(0, dp(28), 0, dp(24))
        content.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        addView(content, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    /** Na prévia, nada é clicável. */
    override fun onInterceptTouchEvent(ev: MotionEvent) = !interactive || super.onInterceptTouchEvent(ev)

    fun applyWallpaper(prefs: Prefs) = Look.applyWallpaper(context, prefs, wallpaper, scrim)

    fun showApps(apps: List<AppEntry>, size: Int, style: Int, onClick: (AppEntry) -> Unit) {
        grid.removeAllViews()
        val cols = Look.columns(size)
        val gap = if (size == Look.SIZE_MINI) 0 else context.dp(if (size == Look.SIZE_SMALL) 6 else 8)
        for (rowApps in apps.chunked(cols)) {
            val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
            for (app in rowApps) {
                val icon = icons.getOrPut(app.pkg) { app.icon(context.packageManager) }
                val tile = Look.tile(context, app, icon, size, style)
                tile.setOnClickListener { onClick(app) }
                row.addView(tile, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                    setMargins(gap, gap, gap, gap)
                })
            }
            // Completa a última linha para os blocos manterem a largura. O espaço precisa ser
            // MATCH_PARENT também: se algum filho tiver altura fixa, o LinearLayout ignora a
            // altura dos filhos MATCH_PARENT e os blocos ficam com altura zero.
            repeat(cols - rowApps.size) {
                row.addView(Space(context), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                    setMargins(gap, gap, gap, gap)
                })
            }
            grid.addView(row)
        }
    }
}
