package com.modosimples.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper

/**
 * Atualizar o app apaga a escolha de launcher padrão. Como Device Owner, o app
 * se define de novo como tela inicial e volta para ela.
 */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val app = context.applicationContext
        val pending = goAsync()
        val handler = Handler(Looper.getMainLooper())

        // Logo após a atualização o Android pode ainda não ter registrado o administrador
        // de novo; tenta por alguns segundos.
        fun attempt(n: Int) {
            try {
                val owner = Kiosk.isOwner(app)
                android.util.Log.i("ModoSimples", "pacote atualizado; device owner=$owner (tentativa $n)")
                if (owner) {
                    Kiosk.pinAsHome(app)
                    // Abre como tela inicial (não como tarefa comum), igual ao botão Home.
                    app.startActivity(
                        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                            .setPackage(app.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
                pending.finish()
            } catch (e: SecurityException) {
                android.util.Log.w("ModoSimples", "admin ainda não disponível: ${e.message}")
                if (n < 8) handler.postDelayed({ attempt(n + 1) }, 1000) else pending.finish()
            } catch (e: Exception) {
                pending.finish()
            }
        }
        attempt(0)
    }
}
