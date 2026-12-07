package com.wrt.ctrl

import android.content.Context
import androidx.preference.PreferenceManager

/** 应用配置 */
object Prefs {
    private const val KEY_HOST = "wrt_host"
    private const val KEY_PORT = "wrt_port"

    fun getHost(ctx: Context): String =
        PreferenceManager.getDefaultSharedPreferences(ctx)
            .getString(KEY_HOST, "192.168.10.100") ?: "192.168.10.100"

    fun getPort(ctx: Context): String =
        PreferenceManager.getDefaultSharedPreferences(ctx)
            .getString(KEY_PORT, "80") ?: "80"

    fun setHost(ctx: Context, h: String) {
        PreferenceManager.getDefaultSharedPreferences(ctx)
            .edit().putString(KEY_HOST, h.trim()).apply()
    }

    fun setPort(ctx: Context, p: String) {
        PreferenceManager.getDefaultSharedPreferences(ctx)
            .edit().putString(KEY_PORT, p.trim()).apply()
    }

    /** 给界面显示用的 "host:port" */
    fun displayHost(ctx: Context): String {
        val h = getHost(ctx)
        val p = getPort(ctx)
        return if (p == "80") h else "$h:$p"
    }

    fun baseUrl(ctx: Context): String {
        val h = getHost(ctx)
        val p = getPort(ctx)
        val scheme = if (p == "443") "https" else "http"
        return "$scheme://$h:$p/cgi-bin/proxy-api"
    }
}
