package pl.foxsoftware.batterywatch.data

import pl.foxsoftware.batterywatch.domain.ChargeSample
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Exportación a CSV pensada para abrir en Excel en español: separador ";", decimales con coma,
 * BOM UTF-8 (para que Excel no rompa las tildes) y fin de línea CRLF. Sin nada de Android,
 * así que se puede probar en la JVM.
 */
object CsvExport {

    const val BOM = "\uFEFF"
    private const val SEP = ";"
    private const val EOL = "\r\n"
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

    /** Escapa una celda: comillas dobles si lleva separador, comillas o saltos de línea. */
    fun cell(v: String): String {
        val needs = v.contains(SEP) || v.contains('"') || v.contains('\n') || v.contains('\r')
        return if (needs) "\"" + v.replace("\"", "\"\"") + "\"" else v
    }

    fun row(vararg cells: String): String = cells.joinToString(SEP) { cell(it) }

    /** Número con coma decimal y sin separador de miles; null o sin datos deja la celda vacía. */
    fun num(v: Double?, decimals: Int = 1): String =
        if (v == null || v.isNaN()) "" else String.format(Locale.US, "%.${decimals}f", v).replace('.', ',')

    fun ts(ms: Long): String = synchronized(dateFormat) { dateFormat.format(Date(ms)) }

    private fun header(headers: List<String>): String = BOM + row(*headers.toTypedArray()) + EOL

    /** Muestras del historial: una fila por muestra de ~15 min. */
    fun samplesCsv(headers: List<String>, samples: List<Sample>): String = buildString {
        append(header(headers))
        for (s in samples) {
            append(
                row(
                    ts(s.timestamp),
                    s.levelPct.toString(),
                    s.dischargeMa.toString(),
                    num(s.temperatureC),
                    if (s.charging) "1" else "0",
                    // Vacío cuando la fracción es un respaldo: antes se escribía un 100 inventado.
                    if (s.screenKnown) num(s.screenOnFraction * 100, 0) else "",
                    s.locked?.let { if (it) "1" else "0" }.orEmpty(),
                    s.dozing?.let { if (it) "1" else "0" }.orEmpty(),
                ),
            ).append(EOL)
        }
    }

    /** Una fila por día del resumen diario. */
    data class DailyRow(
        val date: String,
        val screenOnHours: Double,
        val screenOffPctPerHour: Double?,
        val deepSleepPct: Double?,
        val topApps: String,
    )

    /** Resumen por día: horas de pantalla, ritmo con pantalla apagada, reposo profundo y apps que más gastan. */
    fun dailyCsv(headers: List<String>, rows: List<DailyRow>): String = buildString {
        append(header(headers))
        for (r in rows) {
            append(
                row(
                    r.date,
                    num(r.screenOnHours),
                    num(r.screenOffPctPerHour),
                    num(r.deepSleepPct, 0),
                    r.topApps,
                ),
            ).append(EOL)
        }
    }

    /** Resumen de las sesiones de carga; la duración en minutos queda vacía en la sesión en curso. */
    fun sessionsCsv(headers: List<String>, sessions: List<ChargeSession>): String = buildString {
        append(header(headers))
        for (s in sessions) {
            append(
                row(
                    s.id.toString(),
                    ts(s.startTs),
                    s.endTs?.let { ts(it) }.orEmpty(),
                    s.plug.orEmpty(),
                    num(s.maxChargerW),
                    s.startLevel?.toString().orEmpty(),
                    s.endLevel?.toString().orEmpty(),
                    num(s.maxTempC),
                    s.peakMa?.toString().orEmpty(),
                    s.endTs?.let { num((it - s.startTs) / 60_000.0) }.orEmpty(),
                    if (s.startEstimated) "1" else "0",
                ),
            ).append(EOL)
        }
    }

    /** Muestras de una sesión de carga (una cada 10 s mientras el monitor está activo). */
    fun sessionSamplesCsv(headers: List<String>, samples: List<ChargeSample>): String = buildString {
        append(header(headers))
        for (s in samples) {
            append(
                row(
                    ts(s.timestamp),
                    s.levelPct.toString(),
                    s.currentMa.toString(),
                    s.voltageMv.toString(),
                    num(s.temperatureC),
                    if (s.screenOn) "1" else "0",
                    s.chargeCounterUah?.toString().orEmpty(),
                    s.status.toString(),
                ),
            ).append(EOL)
        }
    }
}
