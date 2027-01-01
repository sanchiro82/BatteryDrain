package pl.foxsoftware.batterywatch.domain

import pl.foxsoftware.batterywatch.R
import kotlin.math.max

/** Jedna próbka zapisana podczas ładowania (co ~10 s). */
data class ChargeSample(
    val timestamp: Long,
    val levelPct: Int,
    /** Prąd do baterii w mA (dodatni = ładowanie, ujemny = telefon bierze więcej niż daje ładowarka). */
    val currentMa: Int,
    val voltageMv: Int,
    /** null = system nie podał temperatury. */
    val temperatureC: Double?,
    val screenOn: Boolean,
    val chargeCounterUah: Long?,
    /** BatteryManager.BATTERY_STATUS_*. */
    val status: Int,
) {
    val powerW: Double get() = currentMa * voltageMv / 1_000_000.0
}

data class ChargeSummary(
    val durationMs: Long,
    val startLevel: Int,
    val endLevel: Int,
    val pctPerHour: Double?,
    val mahAdded: Double,
    val mahFromCounter: Boolean,
    val estimatedCapacityMah: Int?,
    val avgCurrentMa: Int,
    val peakCurrentMa: Int,
    val avgPowerW: Double,
    val peakPowerW: Double,
    /** null = żadna próbka nie miała temperatury. */
    val maxTempC: Double?,
    val avgTempC: Double?,
    val minutesAbove40C: Double,
    val minutesAtFull: Double,
    val minutesPaused: Double,
    val throttledMinutes: Double,
    val screenOnFraction: Double,
    val avgMaScreenOn: Int?,
    val avgMaScreenOff: Int?,
    /** Czas od startu do 80% (gdy start był poniżej 80%). */
    val timeTo80Ms: Long?,
    /** Szacowany czas do 100% od ostatniej próbki. */
    val etaFullMs: Long?,
)

/** [id] jest stały (do testów i kluczy UI), tekst rozwiązuje UI. */
data class ChargeNote(val id: String, val severity: Severity, val title: Txt, val detail: Txt)

object ChargingAnalyzer {

    const val STATUS_CHARGING = 2
    const val STATUS_NOT_CHARGING = 4
    const val STATUS_FULL = 5

    /** Przerwy dłuższe niż to (np. zabity proces) nie są liczone jako czas ładowania. */
    private const val MAX_GAP_MS = 120_000L

    /**
     * [capacityHintMah]: capacidad para la previsión por corriente cuando la sesión no dio su propia medida;
     * null = previsión solo por el ritmo del nivel, sin adivinar la capacidad del teléfono.
     * [startLevelHint] es el nivel con el que estaba la batería al enchufar cuando el monitor arrancó
     * tarde: se usa en vez del de la primera muestra de 10 s, que ya está cargando.
     */
    fun summarize(samples: List<ChargeSample>, capacityHintMah: Int? = null, startLevelHint: Int? = null): ChargeSummary? {
        if (samples.size < 2) return null
        val first = samples.first()
        val last = samples.last()
        val startLevel = startLevelHint ?: first.levelPct

        var totalMs = 0L
        var mahIntegral = 0.0
        var maMs = 0.0; var wMs = 0.0; var tempMs = 0.0; var tempKnownMs = 0L
        var above40 = 0L; var atFull = 0L; var paused = 0L; var throttled = 0L
        var onMs = 0L; var onMaMs = 0.0; var offMs = 0L; var offMaMs = 0.0

        // Szczytowy prąd poniżej 80%: punkt odniesienia do wykrywania dławienia temperaturowego
        val peakBelow80 = samples.filter { it.levelPct < 80 && it.status == STATUS_CHARGING }.maxOfOrNull { it.currentMa } ?: 0

        for ((a, b) in samples.zipWithNext()) {
            val dt = b.timestamp - a.timestamp
            if (dt <= 0 || dt > MAX_GAP_MS) continue
            totalMs += dt
            mahIntegral += a.currentMa * dt / 3_600_000.0
            maMs += a.currentMa.toDouble() * dt
            wMs += a.powerW * dt
            val temp = a.temperatureC
            if (temp != null) {
                tempMs += temp * dt
                tempKnownMs += dt
                if (temp >= 40.0) above40 += dt
            }
            if (a.levelPct >= 100) atFull += dt
            if (a.status == STATUS_NOT_CHARGING) paused += dt
            if (a.status == STATUS_CHARGING && a.levelPct < 80 && temp != null && temp >= 39.0 &&
                peakBelow80 > 500 && a.currentMa < peakBelow80 * 0.6
            ) throttled += dt
            if (a.screenOn) { onMs += dt; onMaMs += a.currentMa.toDouble() * dt } else { offMs += dt; offMaMs += a.currentMa.toDouble() * dt }
        }
        if (totalMs == 0L) return null

        val counterDelta = if (first.chargeCounterUah != null && last.chargeCounterUah != null) {
            (last.chargeCounterUah - first.chargeCounterUah) / 1000.0
        } else null
        val fromCounter = counterDelta != null && counterDelta > 0
        val mah = if (fromCounter) counterDelta!! else max(mahIntegral, 0.0)

        val gained = last.levelPct - startLevel
        val hours = (last.timestamp - first.timestamp) / 3_600_000.0
        val capacity = if (gained >= 15 && mah > 0) (mah * 100 / gained).toInt() else null

        val timeTo80 = if (startLevel < 80) {
            samples.firstOrNull { it.levelPct >= 80 }?.let { it.timestamp - first.timestamp }
        } else null

        return ChargeSummary(
            durationMs = last.timestamp - first.timestamp,
            startLevel = startLevel,
            endLevel = last.levelPct,
            pctPerHour = if (hours >= 5.0 / 60 && gained > 0) gained / hours else null,
            mahAdded = mah,
            mahFromCounter = fromCounter,
            estimatedCapacityMah = capacity,
            avgCurrentMa = (maMs / totalMs).toInt(),
            peakCurrentMa = samples.maxOf { it.currentMa },
            avgPowerW = wMs / totalMs,
            peakPowerW = samples.maxOf { it.powerW },
            maxTempC = samples.mapNotNull { it.temperatureC }.maxOrNull(),
            avgTempC = if (tempKnownMs > 0) tempMs / tempKnownMs else null,
            minutesAbove40C = above40 / 60_000.0,
            minutesAtFull = atFull / 60_000.0,
            minutesPaused = paused / 60_000.0,
            throttledMinutes = throttled / 60_000.0,
            screenOnFraction = onMs.toDouble() / totalMs,
            avgMaScreenOn = if (onMs >= 60_000) (onMaMs / onMs).toInt() else null,
            avgMaScreenOff = if (offMs >= 60_000) (offMaMs / offMs).toInt() else null,
            timeTo80Ms = timeTo80,
            etaFullMs = etaToFull(samples, capacity ?: capacityHintMah),
        )
    }

    /**
     * Najpierw z tempa zmiany poziomu w ostatnich 10 min, a gdy poziom stoi, z prądu.
     * Powyżej 80% prąd maleje, więc wynik z prądu to dolna granica.
     */
    fun etaToFull(samples: List<ChargeSample>, capacityMah: Int?): Long? {
        val last = samples.lastOrNull() ?: return null
        if (last.levelPct >= 100 || last.status != STATUS_CHARGING) return null
        val windowStart = samples.lastOrNull { last.timestamp - it.timestamp >= 10 * 60_000 }
        if (windowStart != null) {
            val gained = last.levelPct - windowStart.levelPct
            val h = (last.timestamp - windowStart.timestamp) / 3_600_000.0
            if (gained >= 2 && h > 0) return ((100 - last.levelPct) / (gained / h) * 3_600_000).toLong()
        }
        if (capacityMah == null || capacityMah <= 0) return null
        val recentMa = samples.takeLast(6).map { it.currentMa }.average()
        if (recentMa < 50) return null
        val remainingMah = capacityMah * (100 - last.levelPct) / 100.0
        return (remainingMah / recentMa * 3_600_000).toLong()
    }

    fun notes(s: ChargeSummary, maxChargerW: Double?, designCapacityMah: Int?, wired: Boolean): List<ChargeNote> = buildList {
        val maxTemp = s.maxTempC
        when {
            maxTemp == null -> Unit
            maxTemp >= 45 -> add(
                ChargeNote(
                    "temp_high", Severity.HIGH, txt(R.string.note_temp_high_title, maxTemp), txt(R.string.note_temp_high_detail),
                ),
            )
            maxTemp >= 41 -> add(
                ChargeNote(
                    "temp_warm", Severity.MEDIUM,
                    txt(R.string.note_temp_warm_title, maxTemp),
                    txt(R.string.note_temp_warm_detail, s.minutesAbove40C),
                ),
            )
        }
        if (s.throttledMinutes >= 3) add(
            ChargeNote(
                "throttled", Severity.MEDIUM,
                txt(R.string.note_throttled_title),
                txt(R.string.note_throttled_detail, s.throttledMinutes),
            ),
        )
        if (s.minutesAtFull >= 60) add(
            ChargeNote(
                "at_full", Severity.LOW,
                txt(R.string.note_at_full_title, s.minutesAtFull / 60),
                txt(R.string.note_at_full_detail),
            ),
        )
        if (s.screenOnFraction > 0.3 && s.avgMaScreenOn != null && s.avgMaScreenOff != null && s.avgMaScreenOff > s.avgMaScreenOn) add(
            ChargeNote(
                "screen_use", Severity.INFO,
                txt(R.string.note_screen_use_title),
                txt(R.string.note_screen_use_detail, s.screenOnFraction * 100, s.avgMaScreenOn, s.avgMaScreenOff),
            ),
        )
        if (wired && s.startLevel < 70 && s.peakPowerW in 0.1..10.0) add(
            ChargeNote(
                "slow", Severity.LOW,
                txt(R.string.note_slow_title, s.peakPowerW),
                joinTxt(maxChargerW?.let { txt(R.string.note_slow_charger, it) }, txt(R.string.note_slow_detail)),
            ),
        )
        if (s.minutesPaused >= 10) add(
            ChargeNote(
                "paused", Severity.INFO,
                txt(R.string.note_paused_title, s.minutesPaused),
                txt(R.string.note_paused_detail),
            ),
        )
        val cap = s.estimatedCapacityMah
        if (cap != null && designCapacityMah != null && designCapacityMah > 0) {
            val pct = cap * 100.0 / designCapacityMah
            add(
                ChargeNote(
                    "capacity", if (pct < 80) Severity.MEDIUM else Severity.INFO,
                    txt(R.string.note_capacity_title, cap, pct),
                    txt(
                        if (s.mahFromCounter) R.string.note_capacity_detail_counter else R.string.note_capacity_detail_integral,
                        s.startLevel, s.endLevel,
                    ),
                ),
            )
        }
    }

    /** Zmniejsza liczbę punktów do wykresu (średnia w kubełkach). */
    /** Un punto de un gráfico con eje de tiempo: instante medio del tramo, valor medio y fracción de pantalla. */
    data class TimeBucket(val timestamp: Long, val value: Float, val screenOnFraction: Float)

    /**
     * Trocea [samples] en [points] tramos de **tiempo** iguales entre la primera y la última muestra y devuelve,
     * por tramo, su instante medio, el valor medio de [value] y la fracción de tiempo con la pantalla encendida.
     *
     * Con eje de tiempo cada tramo ocupa el mismo ancho en horas, así que la banda de pantalla encendida ocupa
     * lo que ocupa de verdad y coincide con el porcentaje del resumen. Antes el gráfico repartía los puntos a
     * partes iguales sin mirar el tiempo, y la banda acababa midiendo número de muestras: con más muestras por
     * estar la pantalla encendida, salía más ancha que el 7 % que decía el resumen.
     *
     * Los tramos sin datos (huecos de más de [MAX_GAP_MS]) no se devuelven, y como el gráfico coloca cada punto
     * por su hora, el hueco se ve como hueco.
     */
    fun timeBuckets(
        samples: List<ChargeSample>,
        points: Int = 300,
        // null = esa muestra no tiene el dato (por ejemplo, temperatura ausente): no entra en la media.
        value: (ChargeSample) -> Float?,
    ): List<TimeBucket> {
        if (samples.size < 2) return emptyList()
        val t0 = samples.first().timestamp
        val span = samples.last().timestamp - t0
        if (span <= 0) return emptyList()
        val n = points.coerceAtMost(samples.size).coerceAtLeast(2)
        val bucketMs = span.toDouble() / n
        val sums = DoubleArray(n)
        val weights = DoubleArray(n)
        val onWeights = DoubleArray(n)
        for (i in samples.indices) {
            val next = samples.getOrNull(i + 1) ?: break
            val d = next.timestamp - samples[i].timestamp
            if (d <= 0 || d > MAX_GAP_MS) continue
            val v = value(samples[i]) ?: continue
            val k = ((samples[i].timestamp - t0) / bucketMs).toInt().coerceIn(0, n - 1)
            sums[k] += v * d
            weights[k] += d
            if (samples[i].screenOn) onWeights[k] += d
        }
        return (0 until n).mapNotNull { k ->
            if (weights[k] <= 0.0) return@mapNotNull null
            TimeBucket(
                timestamp = t0 + (bucketMs * (k + 0.5)).toLong(),
                value = (sums[k] / weights[k]).toFloat(),
                screenOnFraction = (onWeights[k] / weights[k]).toFloat(),
            )
        }
    }

    fun downsample(values: List<Float>, maxPoints: Int = 300): List<Float> {
        if (values.size <= maxPoints) return values
        val bucket = values.size.toDouble() / maxPoints
        return List(maxPoints) { i ->
            val from = (i * bucket).toInt()
            val to = ((i + 1) * bucket).toInt().coerceAtMost(values.size).coerceAtLeast(from + 1)
            values.subList(from, to).average().toFloat()
        }
    }
}
