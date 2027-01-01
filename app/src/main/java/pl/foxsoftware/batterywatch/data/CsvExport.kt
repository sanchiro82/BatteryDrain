package pl.foxsoftware.batterywatch.data

import pl.foxsoftware.batterywatch.domain.ChargeSample
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale

/**
 * Exportación a CSV pensada para abrir en Excel: BOM UTF-8 (para que Excel no rompa las tildes) y
 * fin de línea CRLF. El separador de campos y el decimal siguen el idioma de la interfaz: en español
 * «;» y coma decimal, en inglés «,» y punto. Sin nada de Android, así que se puede probar en la JVM.
 */
object CsvExport {

    const val BOM = "\uFEFF"
    private const val EOL = "\r\n"
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

    /**
     * Formato de los números y del separador de campos. Van juntos: si el decimal es coma, el
     * separador tiene que ser «;» o el fichero no se puede leer.
     */
    data class Style(val sep: Char, val decimalComma: Boolean) {
        companion object {
            val Spanish = Style(';', true)
            val English = Style(',', false)

            /** Elige el formato por el idioma con el que la app está pintando los textos. */
            fun forLocale(locale: Locale): Style =
                if (DecimalFormatSymbols.getInstance(locale).decimalSeparator == ',') Spanish else English
        }
    }

    /** Escapa una celda: comillas dobles si lleva separador, comillas o saltos de línea. */
    fun cell(v: String, style: Style): String {
        val needs = v.contains(style.sep) || v.contains('"') || v.contains('\n') || v.contains('\r')
        return if (needs) "\"" + v.replace("\"", "\"\"") + "\"" else v
    }

    fun row(style: Style, vararg cells: String): String =
        cells.joinToString(style.sep.toString()) { cell(it, style) }

    /** Número con el decimal del idioma y sin separador de miles; null o sin datos deja la celda vacía. */
    fun num(v: Double?, style: Style, decimals: Int = 1): String {
        if (v == null || v.isNaN()) return ""
        val s = String.format(Locale.US, "%.${decimals}f", v)
        return if (style.decimalComma) s.replace('.', ',') else s
    }

    fun ts(ms: Long): String = synchronized(dateFormat) { dateFormat.format(Date(ms)) }

    private fun header(headers: List<String>, style: Style): String = BOM + row(style, *headers.toTypedArray()) + EOL

    /**
     * Etiqueta del rango elegido en Historial, para el nombre del fichero: 24h, 3d, 7d, 30d, 90d, 1y
     * o all. Cualquier otro número de horas se escribe tal cual.
     */
    fun rangeTag(hours: Int?): String = when (hours) {
        null -> "all"
        24 -> "24h"
        72 -> "3d"
        168 -> "7d"
        720 -> "30d"
        2160 -> "90d"
        8760 -> "1y"
        else -> "${hours}h"
    }

    /**
     * Nombre del fichero: en inglés y en ASCII siempre, porque el fichero sale del móvil y acaba en
     * otros programas. [kind] es "history" o "days" y lleva el rango elegido.
     */
    fun rangedFileName(kind: String, hours: Int?, date: LocalDate): String =
        "batterydrain-$kind-${rangeTag(hours)}-$date.csv"

    /** Nombre del fichero de la tabla de apps de Diagnóstico. */
    fun appsFileName(date: LocalDate): String = "batterydrain-apps-$date.csv"

    /** Nombre del volcado del registro de batería del sistema. */
    fun systemLogFileName(date: LocalDate): String = "batterydrain-batterystats-$date.txt"

    /** Una fila por app de la tabla de Diagnóstico. Tiempos en ms y bytes en bruto; el CSV los pasa a minutos y MB. */
    data class AppRow(
        val name: String,
        val uid: Int,
        val totalMah: Double,
        val screenOffMah: Double,
        val screenOnMah: Double,
        val chargingMah: Double,
        /** false en Android 14 y anteriores: el sistema no separa pantalla encendida y apagada. */
        val splitByScreen: Boolean = true,
        /** Porcentaje sobre el total en batería de todas las apps; null si no hay total. */
        val sharePct: Double?,
        val foregroundMs: Long,
        val backgroundMs: Long,
        val cachedMs: Long,
        val wakeups: Int,
        val cpuMs: Long,
        val wifiBytes: Long,
        val mobileBytes: Long,
    )

    /** Tabla de apps de Diagnóstico: una fila por app, con el consumo y los tiempos que enseña la pantalla. */
    fun appsCsv(headers: List<String>, rows: List<AppRow>, style: Style): String = buildString {
        append(header(headers, style))
        for (a in rows) {
            append(
                row(
                    style,
                    a.name,
                    a.uid.toString(),
                    num(a.totalMah, style),
                    // Vacío cuando el sistema no separa: un 0 diría «no gastó nada».
                    if (a.splitByScreen) num(a.screenOffMah, style) else "",
                    if (a.splitByScreen) num(a.screenOnMah, style) else "",
                    if (a.splitByScreen) num(a.chargingMah, style) else "",
                    num(a.sharePct, style),
                    num(a.foregroundMs / 60_000.0, style, 0),
                    num(a.backgroundMs / 60_000.0, style, 0),
                    num(a.cachedMs / 60_000.0, style, 0),
                    a.wakeups.toString(),
                    num(a.cpuMs / 60_000.0, style, 0),
                    num(a.wifiBytes / 1_048_576.0, style),
                    num(a.mobileBytes / 1_048_576.0, style),
                ),
            ).append(EOL)
        }
    }

    /** Muestras del historial: una fila por muestra de ~15 min. */
    fun samplesCsv(headers: List<String>, samples: List<Sample>, style: Style): String = buildString {
        append(header(headers, style))
        for (s in samples) {
            append(
                row(
                    style,
                    ts(s.timestamp),
                    s.timestamp.toString(),
                    s.levelPct.toString(),
                    s.dischargeMa?.toString().orEmpty(),
                    num(s.temperatureC, style),
                    if (s.charging) "1" else "0",
                    // Vacío cuando la fracción es un respaldo: antes se escribía un 100 inventado.
                    if (s.screenKnown) num(s.screenOnFraction * 100, style, 0) else "",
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
        val dropPct: Int,
        val charges: Int,
        val maxTempC: Double?,
        val deepSleepPct: Double?,
        val coverageHours: Double,
        val topApps: String,
    )

    /**
     * Resumen por día: horas de pantalla, ritmo con pantalla apagada, puntos de batería bajados,
     * cargas, temperatura máxima, reposo profundo, horas con datos y apps que más gastan.
     */
    fun dailyCsv(headers: List<String>, rows: List<DailyRow>, style: Style): String = buildString {
        append(header(headers, style))
        for (r in rows) {
            append(
                row(
                    style,
                    r.date,
                    num(r.screenOnHours, style),
                    num(r.screenOffPctPerHour, style),
                    r.dropPct.toString(),
                    r.charges.toString(),
                    num(r.maxTempC, style),
                    num(r.deepSleepPct, style, 0),
                    num(r.coverageHours, style),
                    r.topApps,
                ),
            ).append(EOL)
        }
    }

    /** Resumen de las sesiones de carga; la duración en minutos queda vacía en la sesión en curso. */
    fun sessionsCsv(headers: List<String>, sessions: List<ChargeSession>, style: Style): String = buildString {
        append(header(headers, style))
        for (s in sessions) {
            append(
                row(
                    style,
                    s.id.toString(),
                    ts(s.startTs),
                    s.endTs?.let { ts(it) }.orEmpty(),
                    s.plug.orEmpty(),
                    num(s.maxChargerW, style),
                    s.startLevel?.toString().orEmpty(),
                    s.endLevel?.toString().orEmpty(),
                    num(s.maxTempC, style),
                    s.peakMa?.toString().orEmpty(),
                    s.endTs?.let { num((it - s.startTs) / 60_000.0, style) }.orEmpty(),
                    if (s.startEstimated) "1" else "0",
                ),
            ).append(EOL)
        }
    }

    /** Muestras de una sesión de carga (una cada 10 s mientras el monitor está activo). */
    fun sessionSamplesCsv(headers: List<String>, samples: List<ChargeSample>, style: Style): String = buildString {
        append(header(headers, style))
        for (s in samples) {
            append(
                row(
                    style,
                    ts(s.timestamp),
                    s.timestamp.toString(),
                    s.levelPct.toString(),
                    s.currentMa.toString(),
                    s.voltageMv.toString(),
                    num(s.temperatureC, style),
                    if (s.screenOn) "1" else "0",
                    s.chargeCounterUah?.toString().orEmpty(),
                    s.status.toString(),
                ),
            ).append(EOL)
        }
    }
}
