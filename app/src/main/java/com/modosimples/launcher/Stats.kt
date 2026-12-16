package com.modosimples.launcher

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Estatísticas por dia: tempo em cada modo e quantas vezes o modo simples foi desativado.
 * O tempo é contado pelo relógio (inclui tela desligada), dividido na meia-noite.
 */
object Stats {

    data class Day(val simpleMs: Long, val normalMs: Long, val exits: Int)

    private const val KEEP_DAYS = 30

    private fun sp(ctx: Context) = ctx.applicationContext.getSharedPreferences("stats", Context.MODE_PRIVATE)

    private fun dayKey(t: Long): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(t))

    private fun startOfDay(t: Long): Long = Calendar.getInstance().apply {
        timeInMillis = t
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun nextMidnight(t: Long): Long = Calendar.getInstance().apply {
        timeInMillis = startOfDay(t)
        add(Calendar.DAY_OF_YEAR, 1)
    }.timeInMillis

    private fun modeKey(day: String, normal: Boolean) = "$day:" + if (normal) "normal" else "simple"

    /** Soma o intervalo [from, to) ao modo indicado, separando por dia. */
    fun addTime(ctx: Context, normal: Boolean, from: Long, to: Long) {
        if (to <= from) return
        val sp = sp(ctx)
        val edit = sp.edit()
        var start = from
        while (start < to) {
            val end = minOf(to, nextMidnight(start))
            val key = modeKey(dayKey(start), normal)
            edit.putLong(key, sp.getLong(key, 0) + (end - start))
            start = end
        }
        prune(sp, edit)
        edit.apply()
    }

    /** Uma saída do modo simples (PIN digitado com sucesso). */
    fun countExit(ctx: Context) {
        val sp = sp(ctx)
        val key = dayKey(System.currentTimeMillis()) + ":exits"
        sp.edit().putInt(key, sp.getInt(key, 0) + 1).apply()
    }

    /** Números de hoje, incluindo o tempo decorrido no modo atual. */
    fun today(ctx: Context, prefs: Prefs): Day {
        val now = System.currentTimeMillis()
        val day = dayKey(now)
        val sp = sp(ctx)
        var simple = sp.getLong(modeKey(day, false), 0)
        var normal = sp.getLong(modeKey(day, true), 0)
        val live = now - maxOf(prefs.modeSince, startOfDay(now))
        if (live > 0) if (prefs.unlocked) normal += live else simple += live
        return Day(simple, normal, sp.getInt("$day:exits", 0))
    }

    private fun prune(sp: android.content.SharedPreferences, edit: android.content.SharedPreferences.Editor) {
        val limit = dayKey(System.currentTimeMillis() - KEEP_DAYS * 24L * 3600_000L)
        for (k in sp.all.keys) if (k.substringBefore(':') < limit) edit.remove(k)
    }

    fun formatDuration(ms: Long): String {
        val min = ms / 60_000
        return when {
            min < 60 -> "$min min"
            else -> "${min / 60} h ${"%02d".format(min % 60)} min"
        }
    }
}
