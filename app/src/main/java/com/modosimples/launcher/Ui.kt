package com.modosimples.launcher

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.util.TypedValue
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/** Cores e componentes de alto contraste, inspirados no Acesso Assistido. */
object Ui {
    val BG = Color.BLACK
    val TILE = Color.rgb(28, 28, 30)
    val TEXT = Color.WHITE
    val MUTED = Color.rgb(160, 160, 166)
    val ACCENT = Color.rgb(76, 141, 255)
    val DANGER = Color.rgb(255, 90, 80)

    /** Aplica padding base + barras do sistema (o Android 15+ desenha atrás delas). */
    fun android.view.View.padForSystemBars(l: Int, t: Int, r: Int, b: Int, ime: Boolean = false) {
        setOnApplyWindowInsetsListener { v, insets ->
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                val bars = insets.getInsets(
                    android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.displayCutout() or
                        // teclado aberto: o conteúdo fica acima dele (tela com adjustNothing)
                        (if (ime) android.view.WindowInsets.Type.ime() else 0)
                )
                v.setPadding(l + bars.left, t + bars.top, r + bars.right, b + bars.bottom)
            } else {
                @Suppress("DEPRECATION")
                v.setPadding(
                    l + insets.systemWindowInsetLeft, t + insets.systemWindowInsetTop,
                    r + insets.systemWindowInsetRight, b + insets.systemWindowInsetBottom
                )
            }
            insets
        }
    }

    fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    fun rounded(ctx: Context, color: Int, radiusDp: Int = 22): RippleDrawable {
        val shape = GradientDrawable().apply {
            setColor(color)
            cornerRadius = with(ctx) { dp(radiusDp).toFloat() }
        }
        return RippleDrawable(ColorStateList.valueOf(Color.argb(60, 255, 255, 255)), shape, null)
    }

    fun text(ctx: Context, s: CharSequence, sp: Float = 18f, color: Int = TEXT, bold: Boolean = false) =
        TextView(ctx).apply {
            text = s
            setTextColor(color)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }

    fun button(ctx: Context, s: CharSequence, color: Int = TILE, onClick: () -> Unit) =
        Button(ctx).apply {
            text = s
            isAllCaps = false
            setTextColor(TEXT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            background = rounded(ctx, color, 16)
            stateListAnimator = null
            with(ctx) { setPadding(dp(20), dp(16), dp(20), dp(16)) }
            setOnClickListener { onClick() }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { with(ctx) { topMargin = dp(10) } }
        }

    /** Ícone do cadeado pequeno, na cor discreta. */
    fun lockIcon(ctx: Context, sizeDp: Int = 14): android.graphics.drawable.Drawable =
        ctx.getDrawable(R.drawable.ic_lock_small)!!.mutate().apply {
            setTint(Color.argb(150, 255, 255, 255)) // discreto em fundo escuro ou colorido
            val px = with(ctx) { dp(sizeDp) }
            setBounds(0, 0, px, px)
        }

    /** Marca um texto/botão com o cadeado pequeno no fim: a ação pede o PIN. */
    fun markLocked(view: TextView) {
        view.setCompoundDrawablesRelative(null, null, lockIcon(view.context), null)
        view.compoundDrawablePadding = with(view.context) { dp(10) }
    }

    /** Cadeado pequeno dentro de um texto (no lugar de [placeholder]). */
    fun withInlineLock(ctx: Context, text: String, placeholder: String = "🔒"): CharSequence {
        val i = text.indexOf(placeholder)
        if (i < 0) return text
        return android.text.SpannableString(text).apply {
            setSpan(android.text.style.ImageSpan(lockIcon(ctx, 13), android.text.style.DynamicDrawableSpan.ALIGN_CENTER),
                i, i + placeholder.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }
}
