package pl.foxsoftware.batterywatch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.foxsoftware.batterywatch.data.MorningReport
import pl.foxsoftware.batterywatch.data.Sample
import java.time.LocalDate
import java.time.ZoneId

/** Informe de la noche: %/h entre las 00:00 y las 07:00 comparado con la media de las noches anteriores. */
class MorningReportTest {

    private val zone = ZoneId.of("Europe/Madrid")

    private fun sample(ts: Long, level: Int, charging: Boolean = false) =
        Sample(ts, level, -300, 30.0, charging, 0.0)

    /** Una noche con una muestra cada 30 min y un consumo constante de [perHour] puntos por hora. */
    private fun night(day: LocalDate, startLevel: Int, perHour: Double): List<Sample> {
        val from = day.atStartOfDay(zone).toInstant().toEpochMilli()
        return (0..14).map { i ->
            sample(from + i * 30 * 60_000L, (startLevel - perHour * i * 0.5).toInt())
        }
    }

    private fun at(day: LocalDate, hour: Int) = day.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun measuresLastNightAndComparesWithAverage() {
        val today = LocalDate.of(2026, 12, 15)
        val samples = (1..10).flatMap { night(today.minusDays(it.toLong()), 100, 1.0) } +
            night(today, 100, 2.0)
        val report = MorningReport.report(samples, at(today, 9), zone)
        assertNotNull(report)
        report!!
        assertEquals(2.0, report.pctPerHour, 0.1)
        assertEquals(10, report.nightsCompared)
        assertEquals(1.0, report.averagePctPerHour!!, 0.1)
        assertTrue(report.dropPct >= 13)
    }

    @Test
    fun withoutEnoughPreviousNightsThereIsNoAverage() {
        val today = LocalDate.of(2026, 12, 15)
        val samples = (1..3).flatMap { night(today.minusDays(it.toLong()), 100, 1.0) } + night(today, 100, 1.5)
        val report = MorningReport.report(samples, at(today, 9), zone)!!
        assertNull(report.averagePctPerHour)
        assertEquals(3, report.nightsCompared)
    }

    @Test
    fun chargingTimeIsIgnored() {
        val today = LocalDate.of(2026, 12, 15)
        val from = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val samples = listOf(
            sample(from, 80, charging = true),
            sample(from + 30 * 60_000L, 85, charging = true),
            sample(from + 60 * 60_000L, 90),
            sample(from + 90 * 60_000L, 89),
            sample(from + 120 * 60_000L, 88),
        )
        // Solo 1 h sin cargar: por debajo del mínimo, no hay informe
        assertNull(MorningReport.report(samples, at(today, 9), zone))
    }

    @Test
    fun beforeSevenInTheMorningItMeasuresTheNightThatJustEnded() {
        val today = LocalDate.of(2026, 12, 15)
        val samples = night(today.minusDays(1), 100, 1.0) + night(today, 100, 1.0)
        val report = MorningReport.report(samples, at(today, 6), zone)!!
        assertEquals(today.minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(), report.nightStart)
        assertEquals(1.0, report.pctPerHour, 0.1)
    }

    @Test
    fun aLongGapBreaksTheMeasurement() {
        val today = LocalDate.of(2026, 12, 15)
        val from = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val samples = listOf(
            sample(from, 100),
            sample(from + 4 * 3_600_000L, 90),
            sample(from + 5 * 3_600_000L, 89),
        )
        // El hueco de 4 h se descarta y solo queda 1 h contada
        assertNull(MorningReport.report(samples, at(today, 9), zone))
    }
}
