package app.syncroapp.umbral

import android.content.Context
import android.content.res.Configuration
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.WindowCompat
import com.google.android.material.color.DynamicColors

/**
 * Tema elegido por el usuario. Va en un archivo propio: desvincular el PC no lo borra.
 * Por defecto, oscuro y con los colores de SyncroUmbral, como hasta ahora.
 */
class Appearance(context: Context) {
    private val prefs = context.getSharedPreferences("umbral_ui", Context.MODE_PRIVATE)

    var mode: Int
        get() = prefs.getInt("mode", DARK).coerceIn(SYSTEM, DARK)
        set(v) = prefs.edit().putInt("mode", v).apply()

    /** Colores sacados del fondo de pantalla (Material You), Android 12 o superior. */
    var wallpaperColors: Boolean
        get() = prefs.getBoolean("wallpaper", false)
        set(v) = prefs.edit().putBoolean("wallpaper", v).apply()

    val nightMode: Int
        get() = when (mode) {
            SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
            else -> AppCompatDelegate.MODE_NIGHT_YES
        }

    companion object {
        const val SYSTEM = 0
        const val LIGHT = 1
        const val DARK = 2

        /** Antes de `super.onCreate`. */
        fun beforeCreate(activity: AppCompatActivity) {
            val a = Appearance(activity)
            AppCompatDelegate.setDefaultNightMode(a.nightMode)
            if (a.wallpaperColors) DynamicColors.applyToActivityIfAvailable(activity)
        }

        /** Iconos de las barras del sistema legibles sobre el fondo del tema. */
        fun systemBars(activity: AppCompatActivity) {
            val night = activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
            WindowCompat.getInsetsController(activity.window, activity.window.decorView).apply {
                isAppearanceLightStatusBars = !night
                isAppearanceLightNavigationBars = !night
            }
        }
    }
}
