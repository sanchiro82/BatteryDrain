package pl.foxsoftware.batterywatch.data

import android.content.Context

/** Paletas propias; DYNAMIC usa los colores del sistema (Material You). */
enum class AppTheme(val id: String) {
    DYNAMIC("dynamic"),
    GREEN("green"),
    AMBER("amber"),
    VIOLET("violet"),
    ;

    companion object {
        fun of(id: String?): AppTheme = entries.firstOrNull { it.id == id } ?: DYNAMIC
    }
}

/** Claro, oscuro o lo que diga el sistema. */
enum class ThemeMode(val id: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark"),
    ;

    companion object {
        fun of(id: String?): ThemeMode = entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

class ThemePrefs(context: Context) {
    private val sp = context.getSharedPreferences("theme", Context.MODE_PRIVATE)

    var theme: AppTheme
        get() = AppTheme.of(sp.getString("theme", null))
        set(v) = sp.edit().putString("theme", v.id).apply()

    var mode: ThemeMode
        get() = ThemeMode.of(sp.getString("mode", null))
        set(v) = sp.edit().putString("mode", v.id).apply()
}
