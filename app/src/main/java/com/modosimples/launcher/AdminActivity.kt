package com.modosimples.launcher

import android.Manifest
import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.pm.PackageManager
import android.os.Build
import android.app.AlertDialog
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import com.modosimples.launcher.Ui.dp
import com.modosimples.launcher.Ui.padForSystemBars

/** Configurações (só acessível no modo normal, ou após digitar o PIN). */
class AdminActivity : Activity() {

    private lateinit var prefs: Prefs
    private lateinit var content: LinearLayout
    private var authorized = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        content.padForSystemBars(dp(20), dp(20), dp(20), dp(32))
        setContentView(ScrollView(this).apply {
            setBackgroundColor(Ui.BG)
            addView(content)
        })

        when {
            !prefs.hasPin() -> {
                // Ainda não configurado: a HomeActivity cuida da criação do PIN.
                startActivity(Intent(this, HomeActivity::class.java)); finish()
            }
            prefs.unlocked -> authorized = true.also { askNotificationPermission() }
            else -> @Suppress("DEPRECATION") startActivityForResult(PinActivity.verify(this), REQ_PIN)
        }
    }

    override fun onResume() {
        super.onResume()
        if (authorized) build()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        when (requestCode) {
            REQ_PIN -> if (resultCode == RESULT_OK) {
                authorized = true
                prefs.unlocked = true
                askNotificationPermission()
            } else finish()
            REQ_NEW_PIN -> if (resultCode == RESULT_OK)
                Toast.makeText(this, "PIN alterado", Toast.LENGTH_SHORT).show()
        }
    }

    private fun build() {
        content.removeAllViews()
        content.addView(Ui.text(this, "Modo Simples", 30f, bold = true))
        content.addView(Ui.text(this,
            "Escolha os apps que aparecem no modo simples. Para sair dele, toque e segure o cadeado e digite o PIN.",
            16f, Ui.MUTED).apply { setPadding(0, dp(6), 0, dp(12)) })

        content.addView(Ui.button(this, "▶  Ativar modo simples agora", Ui.ACCENT) { activateSimpleMode() })

        section("Configuração")
        val n = prefs.allowedApps.size
        content.addView(Ui.button(this, "Apps do modo simples  ·  $n selecionado${if (n == 1) "" else "s"}") {
            startActivity(Intent(this, AppPickerActivity::class.java))
        })
        content.addView(Ui.button(this, "Aparência: fundo, tamanho e ordem dos ícones") {
            startActivity(Intent(this, AppearanceActivity::class.java))
        })
        content.addView(Ui.button(this, "Launcher do modo normal  ·  ${normalLauncherLabel()}") {
            chooseNormalLauncher()
        })
        content.addView(CheckBox(this).apply {
            text = "Voltar ao modo simples quando a tela desligar"
            setTextColor(Ui.TEXT)
            textSize = 17f
            isChecked = prefs.autoLockOnScreenOff
            setPadding(dp(8), dp(16), 0, dp(16))
            setOnCheckedChangeListener { _, checked -> prefs.autoLockOnScreenOff = checked }
        })
        content.addView(Ui.button(this, "Alterar PIN") {
            @Suppress("DEPRECATION")
            startActivityForResult(PinActivity.create(this), REQ_NEW_PIN)
        })

        section("Launcher padrão")
        if (Apps.isDefaultHome(this)) {
            content.addView(Ui.text(this, "✓ Este app é o launcher padrão.", 16f, Ui.MUTED))
        } else {
            content.addView(Ui.text(this,
                "⚠ Este app ainda não é o launcher padrão. Sem isso o botão Home não leva ao modo simples.",
                16f, Ui.DANGER))
            content.addView(Ui.button(this, "Definir como launcher padrão") {
                startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
            })
        }

        section("Bloqueio total")
        if (Kiosk.isOwner(this)) {
            content.addView(Ui.text(this,
                "✓ Ativo. No modo simples, a barra de notificações, a tela de apps recentes e " +
                    "a troca de launcher ficam bloqueadas; só os apps escolhidos (e o telefone) podem ser abertos.",
                16f, Ui.MUTED))
            content.addView(Ui.button(this, "Desativar bloqueio total", Ui.TILE) { confirmRemoveOwner() })
        } else {
            content.addView(Ui.text(this,
                "Inativo. Sem ele, alguém pode sair do modo simples pela barra de notificações " +
                    "ou pelos apps recentes.\n\nPara ativar, conecte o celular ao computador e rode " +
                    "(é preciso remover as contas do aparelho antes e adicioná-las depois):",
                16f, Ui.MUTED))
            content.addView(Ui.text(this,
                "adb shell dpm set-device-owner $packageName/.AdminReceiver",
                15f, Ui.TEXT).apply {
                    typeface = android.graphics.Typeface.MONOSPACE
                    setTextIsSelectable(true)
                    background = Ui.rounded(this@AdminActivity, Ui.TILE, 10)
                    setPadding(dp(14), dp(12), dp(14), dp(12))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(10) }
                })
        }
    }

    /** A notificação "Voltar ao modo simples" precisa dessa permissão no Android 13+. */
    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val perm = Manifest.permission.POST_NOTIFICATIONS
        if (checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED) return
        if (Kiosk.isOwner(this)) {
            getSystemService(DevicePolicyManager::class.java).setPermissionGrantState(
                AdminReceiver.component(this), packageName, perm,
                DevicePolicyManager.PERMISSION_GRANT_STATE_GRANTED
            )
        } else {
            requestPermissions(arrayOf(perm), 0)
        }
    }

    private fun section(title: String) {
        content.addView(Ui.text(this, title.uppercase(), 13f, Ui.MUTED, bold = true).apply {
            setPadding(dp(4), dp(28), 0, 0)
        })
    }

    private fun activateSimpleMode() {
        if (prefs.allowedApps.isEmpty()) {
            Toast.makeText(this, "Escolha pelo menos um app primeiro", Toast.LENGTH_LONG).show()
            startActivity(Intent(this, AppPickerActivity::class.java))
            return
        }
        prefs.unlocked = false
        startActivity(Intent(this, HomeActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }

    private fun normalLauncherLabel(): String {
        val cn = prefs.normalLauncher?.let { ComponentName.unflattenFromString(it) }
            ?: return "lista deste app"
        return Apps.otherLaunchers(this).firstOrNull { it.activityInfo.packageName == cn.packageName }
            ?.loadLabel(packageManager)?.toString() ?: "lista deste app"
    }

    private fun chooseNormalLauncher() {
        val launchers = Apps.otherLaunchers(this)
        val names = listOf("Lista de apps deste launcher") + launchers.map { it.loadLabel(packageManager).toString() }
        AlertDialog.Builder(this)
            .setTitle("Ao sair do modo simples, abrir:")
            .setItems(names.toTypedArray()) { _, which ->
                prefs.normalLauncher = if (which == 0) null else launchers[which - 1].activityInfo.let {
                    ComponentName(it.packageName, it.name).flattenToString()
                }
                build()
            }
            .show()
    }

    private fun confirmRemoveOwner() {
        AlertDialog.Builder(this)
            .setTitle("Desativar bloqueio total?")
            .setMessage("O modo simples continuará funcionando, mas será possível sair dele pela barra de " +
                "notificações. Para reativar será preciso usar o adb de novo. Necessário para desinstalar o app.")
            .setPositiveButton("Desativar") { _, _ -> Kiosk.removeOwner(this); build() }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    companion object {
        private const val REQ_PIN = 1
        private const val REQ_NEW_PIN = 2
    }
}
