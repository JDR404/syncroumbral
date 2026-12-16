package app.syncroapp.umbral

import android.content.Context
import app.syncroapp.umbral.NotifPolicy.Level

/**
 * Preferencias de privacidad de las notificaciones. Van en un archivo propio que NO se borra al desvincular: volver a vincular
 * un PC no puede volver a compartir lo que el usuario había excluido.
 */
class NotifPrefs(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("umbral_notif", Context.MODE_PRIVATE)

    fun rules(): NotifPolicy.Rules = NotifPolicy.Rules(
        enabled = prefs.getBoolean("enabled", true),
        protectSensitive = prefs.getBoolean("protect", true),
        defaultLevel = level(prefs.getString("default", null)) ?: Level.FULL,
        apps = prefs.all.entries.mapNotNull { (k, v) ->
            if (!k.startsWith(APP)) null else level(v as? String)?.let { k.removePrefix(APP) to it }
        }.toMap(),
    )

    // Un valor que no se reconozca se trata como «no compartir»: ante la duda, no se envía.
    private fun level(v: String?): Level? =
        if (v == null) null else Level.values().firstOrNull { it.name == v } ?: Level.NONE

    fun setEnabled(v: Boolean) = prefs.edit().putBoolean("enabled", v).apply()
    fun setProtect(v: Boolean) = prefs.edit().putBoolean("protect", v).apply()
    fun setDefault(v: Level) = prefs.edit().putString("default", v.name).apply()

    /** null = usar el valor de las apps nuevas. */
    fun setApp(pkg: String, v: Level?) =
        prefs.edit().apply { if (v == null) remove(APP + pkg) else putString(APP + pkg, v.name) }.apply()

    /** Apps que alguna vez han publicado una notificación (solo el nombre del paquete): para poder elegirlas en la lista. */
    fun seen(): Set<String> = prefs.getStringSet("seen", emptySet()).orEmpty()

    fun addSeen(pkg: String) {
        val s = seen()
        if (pkg !in s && s.size < 500) prefs.edit().putStringSet("seen", s + pkg).apply()
    }

    private companion object {
        const val APP = "app:"
    }
}
