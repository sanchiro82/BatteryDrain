package pl.foxsoftware.batterywatch.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Consumo de la última noche y cómo se compara con la media de las noches anteriores. */
data class NightReport(
    val nightStart: Long,
    val nightEnd: Long,
    val pctPerHour: Double,
    val dropPct: Int,
    val hours: Double,
    /** Media de %/h de las noches anteriores; null si aún no hay suficientes. */
    val averagePctPerHour: Double?,
    val nightsCompared: Int,
)

/**
 * Informe de la noche: %/h con la pantalla apagada entre las 00:00 y las 07:00, comparado con
 * la media de las últimas 30 noches. Cálculo puro, sin Android, para poder probarlo en la JVM.
 */
object MorningReport {

    const val NIGHT_END_HOUR = 7
    const val AVERAGE_NIGHTS = 30

    /** Menos de estas horas de datos y el resultado no significa nada. */
    const val MIN_HOURS = 2.0

    /** Noches anteriores mínimas para enseñar una media. */
    const val MIN_NIGHTS_FOR_AVERAGE = 5

    /** Noche que se mide: la última que ya ha terminado a las 07:00. */
    fun nightOf(now: Long, zone: ZoneId = ZoneId.systemDefault()): Pair<Long, Long> {
        val zoned = Instant.ofEpochMilli(now).atZone(zone)
        var day: LocalDate = zoned.toLocalDate()
        if (zoned.hour < NIGHT_END_HOUR) day = day.minusDays(1)
        return window(day, zone)
    }

    private fun window(day: LocalDate, zone: ZoneId): Pair<Long, Long> = Pair(
        day.atStartOfDay(zone).toInstant().toEpochMilli(),
        day.atTime(NIGHT_END_HOUR, 0).atZone(zone).toInstant().toEpochMilli(),
    )

    /** %/h y horas contadas en una ventana; solo tramos sin cargar y sin huecos grandes. */
    fun rate(samples: List<Sample>, from: Long, to: Long): Pair<Double, Double>? {
        var drop = 0
        var hours = 0.0
        for ((a, b) in samples.zipWithNext()) {
            if (b.timestamp <= from || a.timestamp >= to) continue
            if (a.charging || b.charging) continue
            val h = (b.timestamp - a.timestamp) / 3_600_000.0
            if (h <= 0 || h > 3) continue
            val d = a.levelPct - b.levelPct
            if (d < 0) continue
            drop += d
            hours += h
        }
        if (hours < MIN_HOURS) return null
        return Pair(drop / hours, hours)
    }

    /** Media de %/h de las [days] noches anteriores a [now]. */
    fun average(samples: List<Sample>, now: Long, zone: ZoneId = ZoneId.systemDefault(), days: Int = AVERAGE_NIGHTS): Pair<Double?, Int> {
        val lastNight = Instant.ofEpochMilli(nightOf(now, zone).first).atZone(zone).toLocalDate()
        val rates = (1..days).mapNotNull { i ->
            val (from, to) = window(lastNight.minusDays(i.toLong()), zone)
            rate(samples, from, to)?.first
        }
        return if (rates.size >= MIN_NIGHTS_FOR_AVERAGE) Pair(rates.average(), rates.size) else Pair(null, rates.size)
    }

    /** null cuando la noche pasada no tiene datos suficientes. */
    fun report(samples: List<Sample>, now: Long, zone: ZoneId = ZoneId.systemDefault()): NightReport? {
        val (from, to) = nightOf(now, zone)
        val measured = rate(samples, from, to) ?: return null
        val (avg, nights) = average(samples, now, zone)
        var drop = 0
        for ((a, b) in samples.zipWithNext()) {
            if (b.timestamp <= from || a.timestamp >= to) continue
            if (a.charging || b.charging) continue
            if (b.timestamp - a.timestamp > 3 * 3_600_000L) continue
            if (a.levelPct > b.levelPct) drop += a.levelPct - b.levelPct
        }
        return NightReport(
            nightStart = from,
            nightEnd = to,
            pctPerHour = measured.first,
            dropPct = drop,
            hours = measured.second,
            averagePctPerHour = avg,
            nightsCompared = nights,
        )
    }
}
