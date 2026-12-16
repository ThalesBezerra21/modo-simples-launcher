package com.modosimples.launcher

import android.app.Activity
import android.app.ActivityManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.telecom.TelecomManager

/**
 * "Bloqueio total": quando o app é Device Owner, o modo simples usa o Lock Task Mode
 * do Android. Assim a barra de notificações, a tela de recentes e a troca de launcher
 * ficam bloqueadas, e só os apps permitidos podem ser abertos.
 *
 * Sem Device Owner o launcher funciona normalmente, mas um usuário insistente ainda
 * consegue sair pela barra de notificações / recentes.
 */
object Kiosk {

    private fun dpm(ctx: Context) = ctx.getSystemService(DevicePolicyManager::class.java)

    fun isOwner(ctx: Context) = dpm(ctx).isDeviceOwnerApp(ctx.packageName)

    /** Garante que este app continue sendo o launcher padrão (só como Device Owner). */
    fun pinAsHome(ctx: Context) {
        if (!isOwner(ctx)) return
        val home = IntentFilter(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            addCategory(Intent.CATEGORY_DEFAULT)
        }
        val admin = AdminReceiver.component(ctx)
        // Limpa antes: se a mesma regra já estiver registrada, o Android a ignora,
        // mesmo quando uma atualização do app apagou a escolha de launcher.
        dpm(ctx).clearPackagePersistentPreferredActivities(admin, ctx.packageName)
        dpm(ctx).addPersistentPreferredActivity(admin, home, ComponentName(ctx, HomeActivity::class.java))
    }

    fun enter(a: Activity, prefs: Prefs) {
        if (!isOwner(a)) return
        val dpm = dpm(a)
        val admin = AdminReceiver.component(a)

        val packages = linkedSetOf(a.packageName)
        packages += prefs.allowedApps
        // Discador padrão: necessário para que chamadas recebidas apareçam.
        a.getSystemService(TelecomManager::class.java)?.defaultDialerPackage?.let { packages += it }
        dpm.setLockTaskPackages(admin, packages.toTypedArray())

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            dpm.setLockTaskFeatures(
                admin,
                DevicePolicyManager.LOCK_TASK_FEATURE_HOME or
                    DevicePolicyManager.LOCK_TASK_FEATURE_GLOBAL_ACTIONS or // menu de desligar
                    DevicePolicyManager.LOCK_TASK_FEATURE_SYSTEM_INFO or    // hora/bateria na barra
                    DevicePolicyManager.LOCK_TASK_FEATURE_KEYGUARD          // tela de bloqueio normal
            )
        }

        pinAsHome(a)

        val am = a.getSystemService(ActivityManager::class.java)
        if (am.lockTaskModeState == ActivityManager.LOCK_TASK_MODE_NONE) {
            try { a.startLockTask() } catch (_: Exception) { }
        }
    }

    /** true quando o bloqueio total está segurando a tela (só apps permitidos abrem). */
    fun isActive(ctx: Context) =
        ctx.getSystemService(ActivityManager::class.java).lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE

    fun exit(a: Activity) {
        val am = a.getSystemService(ActivityManager::class.java)
        if (am.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE) {
            try { a.stopLockTask() } catch (_: Exception) { }
        }
    }

    /** Remove o Device Owner para permitir desinstalar o app. */
    fun removeOwner(ctx: Context) {
        if (!isOwner(ctx)) return
        val dpm = dpm(ctx)
        val admin = AdminReceiver.component(ctx)
        dpm.clearPackagePersistentPreferredActivities(admin, ctx.packageName)
        dpm.setLockTaskPackages(admin, emptyArray())
        @Suppress("DEPRECATION")
        dpm.clearDeviceOwnerApp(ctx.packageName)
    }
}
