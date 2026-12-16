package com.modosimples.launcher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.drawable.Drawable
import android.widget.Toast

data class AppEntry(val pkg: String, val label: String, val info: ResolveInfo) {
    fun icon(pm: PackageManager): Drawable = info.loadIcon(pm)
}

object Apps {

    /** Ordem alfabética do idioma do aparelho, ignorando acentos e maiúsculas ("Câmera" junto do "C"). */
    private fun labelCollator() = java.text.Collator.getInstance(java.util.Locale.getDefault()).apply {
        strength = java.text.Collator.PRIMARY
    }

    /** Texto sem acentos e em minúsculas, para a busca ("camera" encontra "Câmera"). */
    fun normalize(s: String): String =
        java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .lowercase(java.util.Locale.getDefault())

    /** Todos os apps com ícone na gaveta, exceto este. */
    fun launchable(ctx: Context): List<AppEntry> {
        val pm = ctx.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, 0)
            .filter { it.activityInfo.packageName != ctx.packageName }
            .distinctBy { it.activityInfo.packageName }
            .map { AppEntry(it.activityInfo.packageName, it.loadLabel(pm).toString(), it) }
            .sortedWith(compareBy(labelCollator()) { it.label })
    }

    /** Apps permitidos, na ordem escolhida, ignorando os que foram desinstalados. */
    fun allowed(ctx: Context, packages: List<String>): List<AppEntry> {
        val byPkg = launchable(ctx).associateBy { it.pkg }
        return packages.mapNotNull { byPkg[it] }
    }

    fun launch(ctx: Context, pkg: String) {
        val intent = ctx.packageManager.getLaunchIntentForPackage(pkg)
        if (intent == null) {
            Toast.makeText(ctx, "App não encontrado", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            Toast.makeText(ctx, "Não foi possível abrir o app", Toast.LENGTH_SHORT).show()
        }
    }

    /** Outros launchers instalados (candidatos a "modo normal"). */
    fun otherLaunchers(ctx: Context): List<ResolveInfo> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return ctx.packageManager.queryIntentActivities(intent, 0)
            .filter { it.activityInfo.packageName != ctx.packageName }
            // "Settings FallbackHome" não é um launcher de verdade
            .filter { it.activityInfo.packageName != "com.android.settings" }
    }

    /** Intent para abrir o launcher do modo normal, ou null se não existir mais. */
    fun normalLauncherIntent(ctx: Context, flattened: String?): Intent? {
        val cn = flattened?.let { ComponentName.unflattenFromString(it) } ?: return null
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setComponent(cn)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return if (ctx.packageManager.resolveActivity(intent, 0) != null) intent else null
    }

    fun isDefaultHome(ctx: Context): Boolean {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val ri = ctx.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        return ri?.activityInfo?.packageName == ctx.packageName
    }
}
