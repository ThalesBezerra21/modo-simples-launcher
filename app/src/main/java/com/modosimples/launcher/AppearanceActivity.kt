package com.modosimples.launcher

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.modosimples.launcher.Ui.dp
import com.modosimples.launcher.Ui.padForSystemBars
import kotlin.concurrent.thread

/** Fundo, tamanho e estilo dos blocos, com prévia ao vivo da tela simples. */
class AppearanceActivity : Activity() {

    private lateinit var prefs: Prefs
    private lateinit var scroll: ScrollView
    private lateinit var content: LinearLayout
    private lateinit var preview: SimpleScreenView
    private var wallpaperRow: HorizontalScrollView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)

        content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.padForSystemBars(dp(20), dp(20), dp(20), dp(32))
        scroll = ScrollView(this).apply {
            setBackgroundColor(Ui.BG)
            addView(content)
        }
        setContentView(scroll)
    }

    override fun onResume() {
        super.onResume()
        Kiosk.clearExternal(this, prefs)
        build()
    }

    private fun build() {
        val y = scroll.scrollY
        val x = wallpaperRow?.scrollX ?: 0
        content.removeAllViews()

        content.addView(Ui.text(this, "Aparência", 30f, bold = true))
        content.addView(previewFrame())

        section("Fundo")
        content.addView(wallpaperPicker())

        section("Tamanho dos ícones")
        content.addView(segmented(
            listOf("Pequeno" to "3 por linha", "Médio" to "2 por linha", "Grande" to "Lista"),
            prefs.iconSize
        ) { prefs.iconSize = it; build() })

        section("Estilo dos blocos")
        content.addView(segmented(
            listOf("Cores" to "do app", "Vidro" to "claro", "Escuro" to "discreto", "Nenhum" to "só ícone"),
            prefs.tileStyle
        ) { prefs.tileStyle = it; build() })

        section("Nomes dos apps")
        content.addView(segmented(
            listOf("Mostrar" to "com nome", "Esconder" to "só ícone"),
            if (prefs.showLabels) 0 else 1
        ) { prefs.showLabels = it == 0; build() })

        section("Ordem")
        content.addView(Ui.button(this, "Organizar ordem dos apps") {
            startActivity(Intent(this, OrderActivity::class.java))
        })

        scroll.post { scroll.scrollTo(0, y); wallpaperRow?.scrollTo(x, 0) }
    }

    /** Miniatura da tela simples, do tamanho proporcional da tela do aparelho. */
    private fun previewFrame(): View {
        val dm = resources.displayMetrics
        val scale = 0.42f
        val frame = FrameLayout(this).apply {
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) =
                    outline.setRoundRect(0, 0, view.width, view.height, dp(22).toFloat())
            }
            clipToOutline = true
            foreground = GradientDrawable().apply {
                setStroke(dp(2), Color.argb(70, 255, 255, 255))
                cornerRadius = dp(22).toFloat()
            }
        }
        preview = SimpleScreenView(this, interactive = false).apply {
            pivotX = 0f; pivotY = 0f
            scaleX = scale; scaleY = scale
        }
        frame.addView(preview, FrameLayout.LayoutParams(dm.widthPixels, dm.heightPixels))

        preview.applyWallpaper(prefs)
        preview.actionButton.setImageResource(R.drawable.ic_lock)
        preview.actionButton.alpha = 0.75f
        val apps = Apps.allowed(this, prefs.allowedApps).ifEmpty { Apps.launchable(this).take(4) }
        preview.showApps(apps, prefs.iconSize, prefs.tileStyle, prefs.showLabels) {}

        val wrapper = LinearLayout(this).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, dp(20), 0, dp(4))
        }
        wrapper.addView(frame, LinearLayout.LayoutParams(
            (dm.widthPixels * scale).toInt(), (dm.heightPixels * scale).toInt()
        ))
        return wrapper
    }

    private fun wallpaperPicker(): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(8), 0, 0)
        }
        val current = prefs.wallpaper

        // Foto já escolhida (se houver)
        Look.wallpaperBitmap(this)?.let { bmp ->
            row.addView(swatch("Sua foto", current == "image", ImageView(this).apply {
                setImageBitmap(bmp); scaleType = ImageView.ScaleType.CENTER_CROP
            }) { prefs.wallpaper = "image"; build() })
        }
        // Escolher nova foto
        row.addView(swatch("Escolher foto", false, TextView(this).apply {
            text = "+"
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            textSize = 30f
            setBackgroundColor(Ui.TILE)
        }) { pickImage() })
        // Fundos prontos
        Look.PRESETS.forEachIndexed { i, p ->
            row.addView(swatch(p.name, current == "preset:$i", View(this).apply {
                background = Look.presetDrawable(i)
            }) { prefs.wallpaper = "preset:$i"; build() })
        }
        return HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(row)
            wallpaperRow = this
        }
    }

    private fun swatch(label: String, selected: Boolean, inner: View, onClick: () -> Unit): View {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(4), 0, dp(4), 0)
            contentDescription = label + if (selected) ", selecionado" else ""
            setOnClickListener { onClick() }
        }
        val ring = FrameLayout(this).apply {
            setPadding(dp(4), dp(4), dp(4), dp(4))
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setStroke(dp(3), if (selected) Ui.ACCENT else Color.TRANSPARENT)
            }
        }
        val clip = FrameLayout(this).apply {
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) =
                    outline.setRoundRect(0, 0, view.width, view.height, dp(14).toFloat())
            }
            clipToOutline = true
            foreground = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), Color.argb(60, 255, 255, 255))
            }
            addView(inner, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        }
        ring.addView(clip, FrameLayout.LayoutParams(dp(64), dp(104)))
        col.addView(ring)
        col.addView(Ui.text(this, label, 13f, if (selected) Ui.TEXT else Ui.MUTED).apply {
            setPadding(0, dp(6), 0, 0)
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }, LinearLayout.LayoutParams(dp(76), ViewGroup.LayoutParams.WRAP_CONTENT))
        return col
    }

    private fun segmented(options: List<Pair<String, String>>, selected: Int, onSelect: (Int) -> Unit): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(8), 0, 0)
        }
        options.forEachIndexed { i, (title, subtitle) ->
            val on = i == selected
            row.addView(LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = Ui.rounded(this@AppearanceActivity, if (on) Ui.ACCENT else Ui.TILE, 16)
                setPadding(dp(6), dp(14), dp(6), dp(14))
                contentDescription = "$title, $subtitle" + if (on) ", selecionado" else ""
                setOnClickListener { onSelect(i) }
                addView(oneLine(Ui.text(this@AppearanceActivity, title, 17f, bold = true), 17, 11),
                    LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
                addView(oneLine(Ui.text(this@AppearanceActivity, subtitle, 13f,
                    if (on) Color.argb(220, 255, 255, 255) else Ui.MUTED), 13, 9),
                    LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            // MATCH_PARENT na altura: todos os blocos da linha ficam com a altura do maior.
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                setMargins(dp(4), 0, dp(4), 0)
            })
        }
        return row
    }

    /** Texto numa linha só, que diminui para caber (com fonte grande ou nomes compridos). */
    private fun oneLine(t: TextView, maxSp: Int, minSp: Int): TextView = t.apply {
        gravity = Gravity.CENTER
        maxLines = 1
        setAutoSizeTextTypeUniformWithConfiguration(minSp, maxSp, 1, TypedValue.COMPLEX_UNIT_SP)
    }

    private fun section(title: String) {
        content.addView(Ui.text(this, title.uppercase(), 13f, Ui.MUTED, bold = true).apply {
            setPadding(dp(4), dp(26), 0, 0)
            typeface = Typeface.DEFAULT_BOLD
        })
    }

    private fun pickImage() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("image/*")
        // Com o bloqueio total, libera o seletor de imagens só enquanto ele estiver aberto.
        Kiosk.allowExternal(this, prefs, intent)
        try {
            @Suppress("DEPRECATION")
            startActivityForResult(intent, REQ_IMAGE)
        } catch (e: Exception) {
            Kiosk.clearExternal(this, prefs)
            Toast.makeText(this, "Não foi possível abrir a galeria", Toast.LENGTH_LONG).show()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data
        if (requestCode != REQ_IMAGE || resultCode != RESULT_OK || uri == null) return
        Toast.makeText(this, "Aplicando foto…", Toast.LENGTH_SHORT).show()
        thread {
            val ok = Look.saveWallpaper(this, uri)
            runOnUiThread {
                if (ok) prefs.wallpaper = "image"
                else Toast.makeText(this, "Não foi possível usar essa imagem", Toast.LENGTH_LONG).show()
                build()
            }
        }
    }

    companion object {
        private const val REQ_IMAGE = 1
    }
}
