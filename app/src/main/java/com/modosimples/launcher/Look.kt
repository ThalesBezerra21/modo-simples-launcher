package com.modosimples.launcher

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.net.Uri
import android.os.Build
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.modosimples.launcher.Ui.dp
import java.io.File
import kotlin.math.max

/** Fundos, estilos dos blocos e tamanhos da tela simples. */
object Look {

    // ---------- Fundos ----------

    data class Preset(val name: String, val colors: IntArray)

    val PRESETS = listOf(
        Preset("Preto", intArrayOf(0xFF000000.toInt(), 0xFF000000.toInt())),
        Preset("Meia-noite", intArrayOf(0xFF0F2027.toInt(), 0xFF203A43.toInt(), 0xFF2C5364.toInt())),
        Preset("Oceano", intArrayOf(0xFF1A2980.toInt(), 0xFF26D0CE.toInt())),
        Preset("Ametista", intArrayOf(0xFF41295A.toInt(), 0xFF2F0743.toInt())),
        Preset("Pôr do sol", intArrayOf(0xFFFF7E5F.toInt(), 0xFF6A3093.toInt())),
        Preset("Floresta", intArrayOf(0xFF134E5E.toInt(), 0xFF71B280.toInt())),
        Preset("Grafite", intArrayOf(0xFF232526.toInt(), 0xFF414345.toInt())),
    )

    fun presetDrawable(index: Int): GradientDrawable =
        GradientDrawable(GradientDrawable.Orientation.TL_BR, PRESETS[index.coerceIn(PRESETS.indices)].colors)

    private fun wallpaperFile(ctx: Context) = File(ctx.filesDir, "wallpaper.jpg")

    private var cachedBitmap: Bitmap? = null
    private var cachedStamp = 0L

    /** Foto escolhida pelo usuário (redimensionada), ou null. */
    fun wallpaperBitmap(ctx: Context): Bitmap? {
        val f = wallpaperFile(ctx)
        if (!f.exists()) return null
        if (cachedBitmap == null || cachedStamp != f.lastModified()) {
            cachedBitmap = BitmapFactory.decodeFile(f.path)
            cachedStamp = f.lastModified()
        }
        return cachedBitmap
    }

    /** Copia a foto escolhida para o armazenamento do app, reduzida ao tamanho da tela. */
    fun saveWallpaper(ctx: Context, uri: Uri): Boolean = try {
        val dm = ctx.resources.displayMetrics
        val target = max(dm.widthPixels, dm.heightPixels)
        val bmp: Bitmap = if (Build.VERSION.SDK_INT >= 28) {
            val src = android.graphics.ImageDecoder.createSource(ctx.contentResolver, uri)
            android.graphics.ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                val longest = max(info.size.width, info.size.height)
                if (longest > target) {
                    val s = target.toFloat() / longest
                    decoder.setTargetSize((info.size.width * s).toInt(), (info.size.height * s).toInt())
                }
                decoder.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= target) sample *= 2
            ctx.contentResolver.openInputStream(uri)!!.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            }!!
        }
        wallpaperFile(ctx).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        true
    } catch (e: Exception) {
        false
    }

    /** Aplica o fundo escolhido a um ImageView e ajusta a película escura por cima. */
    fun applyWallpaper(ctx: Context, prefs: Prefs, image: ImageView, scrim: View) {
        val bmp = if (prefs.wallpaper == "image") wallpaperBitmap(ctx) else null
        if (bmp != null) {
            image.setImageBitmap(bmp)
            // Escurece mais em cima (relógio) e embaixo, para o texto ficar legível.
            scrim.background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.argb(150, 0, 0, 0), Color.argb(60, 0, 0, 0), Color.argb(110, 0, 0, 0))
            )
        } else {
            val idx = prefs.wallpaper.removePrefix("preset:").toIntOrNull() ?: 1
            image.setImageDrawable(presetDrawable(idx))
            scrim.background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.argb(70, 0, 0, 0), Color.TRANSPARENT, Color.argb(40, 0, 0, 0))
            )
        }
    }

    // ---------- Cores dos apps ----------

    private val colorCache = HashMap<String, Int>()

    /** Cor predominante do ícone, ajustada para ficar bonita como fundo do bloco. */
    fun appColor(pkg: String, icon: Drawable): Int = colorCache.getOrPut(pkg) {
        val size = 32
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        icon.setBounds(0, 0, size, size)
        icon.draw(Canvas(bmp))
        val px = IntArray(size * size).also { bmp.getPixels(it, 0, size, 0, 0, size, size) }

        // Agrupa os pixels por matiz (12 faixas) e escolhe a faixa mais "colorida".
        val weight = FloatArray(12)
        val sums = Array(12) { FloatArray(3) }
        val hsv = FloatArray(3)
        for (c in px) {
            if (Color.alpha(c) < 200) continue
            Color.colorToHSV(c, hsv)
            if (hsv[1] < 0.2f || hsv[2] < 0.2f) continue
            val b = ((hsv[0] / 30f).toInt()).coerceIn(0, 11)
            val w = hsv[1] * hsv[2]
            weight[b] += w
            sums[b][0] += Color.red(c) * w; sums[b][1] += Color.green(c) * w; sums[b][2] += Color.blue(c) * w
        }
        val best = weight.indices.maxByOrNull { weight[it] }!!
        if (weight[best] < 3f) return@getOrPut Color.rgb(70, 74, 86) // ícone sem cor: cinza azulado
        val w = weight[best]
        val avg = Color.rgb((sums[best][0] / w).toInt(), (sums[best][1] / w).toInt(), (sums[best][2] / w).toInt())
        Color.colorToHSV(avg, hsv)
        hsv[1] = hsv[1].coerceIn(0.45f, 0.75f)
        hsv[2] = 0.62f
        Color.HSVToColor(hsv)
    }

    private fun shade(color: Int, factor: Float): Int {
        val hsv = FloatArray(3).also { Color.colorToHSV(color, it) }
        hsv[2] = (hsv[2] * factor).coerceIn(0f, 1f)
        return Color.HSVToColor(hsv)
    }

    // ---------- Blocos ----------

    const val SIZE_SMALL = 0
    const val SIZE_MEDIUM = 1
    const val SIZE_LARGE = 2
    const val SIZE_MINI = 3 // lista de todos os apps no modo normal

    const val STYLE_COLOR = 0
    const val STYLE_GLASS = 1
    const val STYLE_DARK = 2
    const val STYLE_NONE = 3 // sem quadrado: só o ícone

    fun columns(size: Int) = when (size) {
        SIZE_SMALL -> 3
        SIZE_LARGE -> 1
        SIZE_MINI -> 4
        else -> 2
    }

    private fun tileBackground(ctx: Context, style: Int, color: Int): Drawable {
        val radius = ctx.dp(28).toFloat()
        val shape = when (style) {
            STYLE_GLASS -> GradientDrawable().apply {
                setColor(Color.argb(60, 255, 255, 255))
                setStroke(ctx.dp(1), Color.argb(50, 255, 255, 255))
            }
            STYLE_DARK -> GradientDrawable().apply { setColor(Color.argb(235, 28, 28, 30)) }
            else -> GradientDrawable(
                GradientDrawable.Orientation.TL_BR, intArrayOf(shade(color, 1.25f), shade(color, 0.8f))
            )
        }
        shape.cornerRadius = radius
        return RippleDrawable(ColorStateList.valueOf(Color.argb(70, 255, 255, 255)), shape, null)
    }

    /** Cria o bloco de um app no tamanho e estilo escolhidos. */
    fun tile(ctx: Context, app: AppEntry, icon: Drawable, size: Int, style: Int, showLabel: Boolean = true): View {
        val horizontal = size == SIZE_LARGE && showLabel
        val layout = LinearLayout(ctx).apply {
            orientation = if (horizontal) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
            gravity = if (horizontal) Gravity.CENTER_VERTICAL else Gravity.CENTER
            contentDescription = app.label
            isClickable = true
        }
        val iconPx = ctx.dp(when (size) { SIZE_SMALL -> 60; SIZE_MEDIUM -> 84; SIZE_LARGE -> 76; else -> 54 })
        val textSp = when (size) { SIZE_SMALL -> 16f; SIZE_MEDIUM -> 21f; SIZE_LARGE -> 28f; else -> 13f }

        if (size != SIZE_MINI && style == STYLE_NONE) {
            // Sem quadrado: só um brilho leve ao tocar, do tamanho do bloco.
            layout.background = RippleDrawable(
                ColorStateList.valueOf(Color.argb(50, 255, 255, 255)),
                null, GradientDrawable().apply { setColor(Color.WHITE); cornerRadius = ctx.dp(28).toFloat() }
            )
            layout.setPadding(ctx.dp(4), ctx.dp(12), ctx.dp(4), ctx.dp(10))
        } else if (size != SIZE_MINI) {
            layout.background = tileBackground(ctx, style, appColor(app.key, icon))
            layout.elevation = ctx.dp(3).toFloat()
            when (size) {
                SIZE_SMALL -> layout.setPadding(ctx.dp(8), ctx.dp(18), ctx.dp(8), ctx.dp(14))
                SIZE_MEDIUM -> layout.setPadding(ctx.dp(12), ctx.dp(24), ctx.dp(12), ctx.dp(20))
                else -> layout.setPadding(ctx.dp(20), ctx.dp(18), ctx.dp(20), ctx.dp(18))
            }
        } else {
            layout.setPadding(ctx.dp(4), ctx.dp(10), ctx.dp(4), ctx.dp(10))
        }

        layout.addView(ImageView(ctx).apply {
            setImageDrawable(icon)
            elevation = ctx.dp(2).toFloat()
        }, LinearLayout.LayoutParams(iconPx, iconPx))

        if (!showLabel) return layout.also { addPressEffect(it) }

        layout.addView(TextView(ctx).apply {
            text = app.label
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, textSp)
            typeface = if (size == SIZE_MINI) Typeface.DEFAULT else Typeface.create("sans-serif-medium", Typeface.BOLD)
            maxLines = 2
            ellipsize = android.text.TextUtils.TruncateAt.END
            setShadowLayer(ctx.dp(3).toFloat(), 0f, ctx.dp(1).toFloat(), Color.argb(120, 0, 0, 0))
            if (horizontal) {
                setPadding(ctx.dp(20), 0, 0, 0)
            } else {
                gravity = Gravity.CENTER
                setPadding(0, ctx.dp(if (size == SIZE_MINI) 6 else 12), 0, 0)
            }
        }, if (horizontal) LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        else LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        addPressEffect(layout)
        return layout
    }

    /** Leve "afundar" ao tocar. */
    private fun addPressEffect(layout: View) {
        layout.setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> v.animate().scaleX(0.95f).scaleY(0.95f).setDuration(90).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    v.animate().scaleX(1f).scaleY(1f).setDuration(140).start()
            }
            false
        }
    }
}
