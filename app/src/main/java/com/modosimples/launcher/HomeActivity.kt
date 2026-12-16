package com.modosimples.launcher

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast

/**
 * Tela inicial. No modo simples mostra só os apps escolhidos, em blocos grandes.
 * Para sair: tocar e segurar o cadeado e digitar o PIN.
 * No modo normal, encaminha para o launcher escolhido (ou mostra todos os apps).
 */
class HomeActivity : Activity() {

    private lateinit var prefs: Prefs
    private lateinit var screen: SimpleScreenView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        screen = SimpleScreenView(this)
        setContentView(screen)
        handleLockExtra(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleLockExtra(intent)
    }

    /** Toque na notificação "Voltar ao modo simples". */
    private fun handleLockExtra(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_LOCK, false) == true) {
            prefs.unlocked = false
            intent.removeExtra(EXTRA_LOCK)
        }
    }

    override fun onResume() {
        super.onResume()

        // Primeira execução: criar PIN.
        if (!prefs.hasPin()) {
            @Suppress("DEPRECATION")
            startActivityForResult(PinActivity.create(this), REQ_SETUP)
            return
        }

        screen.applyWallpaper(prefs)
        if (prefs.unlocked) showNormalMode() else showSimpleMode()
    }

    private fun showSimpleMode() {
        NormalModeService.stop(this)
        Kiosk.enter(this, prefs)
        val apps = Apps.allowed(this, prefs.allowedApps)

        screen.actionButton.apply {
            setImageResource(R.drawable.ic_lock)
            alpha = 0.75f
            contentDescription = "Sair do modo simples. Toque e segure."
            setOnClickListener {
                Toast.makeText(this@HomeActivity, "Toque e segure para sair do modo simples", Toast.LENGTH_SHORT).show()
            }
            setOnLongClickListener {
                @Suppress("DEPRECATION")
                startActivityForResult(PinActivity.verify(this@HomeActivity), REQ_UNLOCK)
                true
            }
        }

        screen.settingsButton.visibility = View.VISIBLE
        screen.settingsButton.setOnClickListener { startActivity(Intent(this, AdminActivity::class.java)) }

        screen.emptyText.visibility = if (apps.isEmpty()) View.VISIBLE else View.GONE
        screen.emptyText.text = "Nenhum app selecionado.\nToque na engrenagem para configurar."
        screen.showApps(apps, prefs.iconSize, prefs.tileStyle) { Apps.launch(this, it.pkg) }
    }

    private fun showNormalMode() {
        Kiosk.exit(this)
        NormalModeService.start(this)

        val launcher = Apps.normalLauncherIntent(this, prefs.normalLauncher)
        if (launcher != null) {
            startActivity(launcher)
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
            return
        }

        // Sem launcher alternativo: lista de todos os apps.
        screen.settingsButton.visibility = View.GONE
        screen.actionButton.apply {
            setImageResource(R.drawable.ic_settings)
            alpha = 1f
            contentDescription = "Configurações do modo simples"
            setOnLongClickListener(null)
            setOnClickListener { startActivity(Intent(this@HomeActivity, AdminActivity::class.java)) }
        }
        screen.emptyText.visibility = View.GONE
        screen.showApps(Apps.launchable(this), Look.SIZE_MINI, prefs.tileStyle) { Apps.launch(this, it.pkg) }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        when (requestCode) {
            REQ_SETUP -> {
                prefs.unlocked = true
                startActivity(Intent(this, AdminActivity::class.java))
            }
            REQ_UNLOCK -> {
                Stats.countExit(this)
                prefs.unlocked = true // onResume cuida do resto
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        // Launcher: o botão voltar não faz nada.
    }

    companion object {
        const val EXTRA_LOCK = "lock"
        private const val REQ_SETUP = 1
        private const val REQ_UNLOCK = 2
    }
}
