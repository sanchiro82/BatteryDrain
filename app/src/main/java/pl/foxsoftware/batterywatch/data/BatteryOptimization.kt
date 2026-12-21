package pl.foxsoftware.batterywatch.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings

/**
 * Exención de optimización de batería. Es opcional: sin ella Android puede aplazar el muestreo cuando el
 * móvil está quieto y el historial se queda con huecos. Se pide con el diálogo del sistema, no por adb.
 */
object BatteryOptimization {

    fun isExempt(context: Context): Boolean = try {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        pm.isIgnoringBatteryOptimizations(context.packageName)
    } catch (_: Exception) {
        false
    }

    /** Abre el diálogo del sistema; si el fabricante no lo tiene, la lista de optimización. */
    fun request(context: Context) {
        try {
            context.startActivity(
                Intent(
                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:" + context.packageName),
                ),
            )
        } catch (_: Exception) {
            try {
                context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            } catch (_: Exception) {
                // El móvil no ofrece ninguno de los dos: no hay nada que pedir.
            }
        }
    }
}
