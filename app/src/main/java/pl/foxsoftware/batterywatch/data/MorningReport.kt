package pl.foxsoftware.batterywatch.data

/** Consumo del último ciclo y cómo se compara con la media de los ciclos anteriores. */
data class CycleReport(
    val cycleStart: Long,
    val cycleEnd: Long,
    val pctPerHour: Double,
    val dropPct: Int,
    val hours: Double,
    /** Media de %/h de los ciclos anteriores; null si aún no hay bastantes. */
    val averagePctPerHour: Double?,
    val cyclesCompared: Int,
)

/**
 * Informe del ciclo: al desenchufar, cuánto gastó la batería desde el enchufe anterior y cómo se compara con
 * la media de los cinco ciclos previos.
 *
 * Antes medía la noche (00:00-07:00) y exigía una noche sin cargar, así que a quien carga todas las noches no
 * le salía nunca. Un ciclo se compara por %/h, así que da igual que dure 6 h o 18 h.
 *
 * Cálculo puro, sin Android, para poder probarlo en la JVM.
 */
object MorningReport {

    /** Ciclos previos con los que se compara el último. */
    const val AVERAGE_CYCLES = 30

    /** Ciclos previos mínimos para enseñar una media. */
    const val MIN_CYCLES_FOR_AVERAGE = 5

    /** Menos de estas horas de datos y el resultado no significa nada. */
    const val MIN_HOURS = 2.0

    /** Un tramo de más de estas horas es un hueco de muestreo, no consumo. */
    private const val MAX_GAP_HOURS = 3.0

    /** Un ciclo de descarga: del desenchufe al siguiente enchufe. */
    data class Cycle(val start: Long, val end: Long, val pctPerHour: Double, val dropPct: Int, val hours: Double)

    /**
     * Ciclos cerrados que hay en [samples], del más antiguo al más reciente. Un ciclo empieza en la primera
     * muestra sin cargador después de una con cargador y termina en la siguiente con cargador. Los tramos con
     * menos de [MIN_HOURS] de datos no cuentan: no dan un número que signifique nada.
     */
    fun cycles(samples: List<Sample>): List<Cycle> {
        val out = ArrayList<Cycle>()
        var start: Long? = null
        var drop = 0
        var hours = 0.0
        var lastLevel: Int? = null
        var lastTs: Long? = null
        for (s in samples) {
            if (s.charging) {
                val from = start
                if (from != null && hours >= MIN_HOURS) {
                    out += Cycle(from, s.timestamp, drop / hours, drop, hours)
                }
                start = null; drop = 0; hours = 0.0; lastLevel = null; lastTs = null
                continue
            }
            val from = start
            if (from == null) {
                start = s.timestamp
            } else {
                val prevLevel = lastLevel
                val prevTs = lastTs
                if (prevLevel != null && prevTs != null) {
                    val h = (s.timestamp - prevTs) / 3_600_000.0
                    if (h > 0 && h <= MAX_GAP_HOURS && prevLevel >= s.levelPct) {
                        drop += prevLevel - s.levelPct
                        hours += h
                    }
                }
            }
            lastLevel = s.levelPct
            lastTs = s.timestamp
        }
        return out
    }

    /** Media de %/h de los [count] ciclos anteriores al último; null si no hay bastantes. */
    fun average(cycles: List<Cycle>, count: Int = AVERAGE_CYCLES): Pair<Double?, Int> {
        val previous = cycles.dropLast(1).takeLast(count)
        return if (previous.size >= MIN_CYCLES_FOR_AVERAGE) {
            Pair(previous.map { it.pctPerHour }.average(), previous.size)
        } else {
            Pair(null, previous.size)
        }
    }

    /** El informe del último ciclo cerrado, o null si no hay ninguno con datos suficientes. */
    fun report(samples: List<Sample>): CycleReport? {
        val all = cycles(samples)
        val last = all.lastOrNull() ?: return null
        val (avg, compared) = average(all)
        return CycleReport(last.start, last.end, last.pctPerHour, last.dropPct, last.hours, avg, compared)
    }

    /** Ciclos cerrados con datos suficientes, para la línea de progreso de los ajustes. */
    fun cycleCount(samples: List<Sample>): Int = cycles(samples).size
}
