package pl.foxsoftware.batterywatch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import pl.foxsoftware.batterywatch.data.MorningReport
import pl.foxsoftware.batterywatch.data.Sample
import java.time.LocalDate
import java.time.ZoneId

/** Informe del ciclo: %/h desde el desenchufe hasta el siguiente enchufe, comparado con los cinco previos. */
class MorningReportTest {

    private val zone = ZoneId.of("Europe/Madrid")
    private val hour = 3_600_000L
    private val base = LocalDate.of(2026, 12, 1).atStartOfDay(zone).toInstant().toEpochMilli()

    private fun sample(ts: Long, level: Int, charging: Boolean = false) =
        Sample(ts, level, -300, 30.0, charging, 0.0)

    /** Un ciclo de descarga de [hours] horas, una muestra cada 30 min, y el cargador puesto al final. */
    private fun cycle(start: Long, hours: Int, perHour: Double, startLevel: Int = 100): List<Sample> {
        val out = (0..hours * 2).map { i ->
            sample(start + i * 30 * 60_000L, (startLevel - perHour * i * 0.5).toInt())
        }
        return out + sample(start + hours * hour, (startLevel - perHour * hours).toInt(), charging = true)
    }

    @Test
    fun measuresTheLastCycleAndComparesWithThePreviousOnes() {
        var t = base
        val samples = ArrayList<Sample>()
        // Seis ciclos de 8 h: los cinco primeros a 1,0 %/h y el último a 2,0 %/h
        for (i in 0 until 6) {
            samples += cycle(t, 8, if (i < 5) 1.0 else 2.0)
            t += 9 * hour
        }
        val report = MorningReport.report(samples)!!
        assertEquals(2.0, report.pctPerHour, 0.05)
        assertEquals(16, report.dropPct)
        assertEquals(5, report.cyclesCompared)
        assertEquals(1.0, report.averagePctPerHour!!, 0.05)
    }

    @Test
    fun withoutFivePreviousCyclesThereIsNoAverage() {
        var t = base
        val samples = ArrayList<Sample>()
        for (i in 0 until 3) { samples += cycle(t, 6, 1.0); t += 7 * hour }
        val report = MorningReport.report(samples)!!
        assertNull(report.averagePctPerHour)
        assertEquals(2, report.cyclesCompared)
    }

    @Test
    fun aShortCycleIsNotCounted() {
        val samples = ArrayList<Sample>()
        samples += cycle(base, 1, 1.0)
        samples += cycle(base + 2 * hour, 8, 1.0)
        assertEquals(1, MorningReport.cycleCount(samples))
    }

    @Test
    fun withoutAClosedCycleThereIsNoReport() {
        assertNull(MorningReport.report(emptyList()))
        // Sigue descargando y nadie ha enchufado: no hay ciclo cerrado
        assertNull(MorningReport.report((0..16).map { sample(base + it * 30 * 60_000L, 100 - it) }))
    }

    @Test
    fun aGapInsideTheCycleIsNotCountedAsDrain() {
        // 1 h + 1 h de datos, un hueco de 5 h y 1 h más: el hueco no suma ni puntos ni horas
        val samples = listOf(
            sample(base, 100), sample(base + hour, 98), sample(base + 2 * hour, 96),
            sample(base + 7 * hour, 90), sample(base + 8 * hour, 88),
            sample(base + 8 * hour, 88, charging = true),
        )
        val c = MorningReport.cycles(samples).single()
        assertEquals(3.0, c.hours, 1e-6)
        assertEquals(6, c.dropPct)
        assertEquals(2.0, c.pctPerHour, 1e-6)
    }
}
