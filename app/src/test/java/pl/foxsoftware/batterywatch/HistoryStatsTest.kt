package pl.foxsoftware.batterywatch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import pl.foxsoftware.batterywatch.data.HistoryDb
import pl.foxsoftware.batterywatch.data.Sample
import pl.foxsoftware.batterywatch.data.ScreenTimeline

/** Reparto proporcional del tiempo de pantalla y siembra del estado inicial (1.6.0). */
class HistoryStatsTest {

    private val hour = 3_600_000L

    private fun sample(ts: Long, level: Int, fraction: Double, charging: Boolean = false, dozing: Boolean? = null) =
        Sample(ts, level, -300, 30.0, charging, fraction, true, null, dozing)

    @Test
    fun mixedIntervalIsSplitByFraction() {
        // 3 h con la mitad del tiempo encendida y 6 puntos de caída: 1,5 h y 3 puntos en cada lado
        val stats = HistoryDb.stats(listOf(sample(0, 80, 0.5), sample(3 * hour, 74, 0.5)))
        assertEquals(1.5, stats.screenOffHours, 1e-6)
        assertEquals(1.5, stats.screenOnHours, 1e-6)
        assertEquals(2.0, stats.screenOffPctPerHour!!, 1e-6)
        assertEquals(2.0, stats.screenOnPctPerHour!!, 1e-6)
    }

    @Test
    fun hoursAreShownEvenWhenThereIsNotEnoughForARate() {
        // Media hora al 30 % de pantalla: ni 1 h apagada ni 0,5 h encendida, pero las horas se cuentan
        val stats = HistoryDb.stats(listOf(sample(0, 80, 0.3), sample(hour / 2, 79, 0.3)))
        assertEquals(0.35, stats.screenOffHours, 1e-6)
        assertEquals(0.15, stats.screenOnHours, 1e-6)
        assertNull(stats.screenOffPctPerHour)
        assertNull(stats.screenOnPctPerHour)
    }

    @Test
    fun unknownScreenFractionIsNotCounted() {
        val stats = HistoryDb.stats(listOf(sample(0, 80, Sample.UNKNOWN), sample(3 * hour, 72, Sample.UNKNOWN)))
        assertEquals(0.0, stats.screenOffHours, 1e-6)
        assertEquals(0.0, stats.screenOnHours, 1e-6)
        assertNull(stats.screenOffPctPerHour)
    }

    @Test
    fun gapOverThreeHoursIsSkipped() {
        val stats = HistoryDb.stats(listOf(sample(0, 80, 0.0), sample(4 * hour, 60, 0.0)))
        assertEquals(0.0, stats.screenOffHours, 1e-6)
        assertNull(stats.screenOffPctPerHour)
    }

    @Test
    fun chargingIntervalsAreSkipped() {
        val stats = HistoryDb.stats(listOf(sample(0, 80, 0.0, charging = true), sample(2 * hour, 60, 0.0)))
        assertEquals(0.0, stats.screenOffHours, 1e-6)
    }

    @Test
    fun chargingTimeIsCountedApartAndDoesNotDiluteTheRates() {
        // 4 h cargando entre dos tramos de descarga: fuera de los porcentajes, pero como horas de carga
        val samples = listOf(
            sample(0, 80, 0.0),
            sample(2 * hour, 74, 0.0),
            sample(3 * hour, 78, 0.0, charging = true),
            sample(5 * hour, 95, 0.0, charging = true),
            sample(6 * hour, 95, 0.0),
            sample(8 * hour, 93, 0.0),
        )
        val stats = HistoryDb.stats(samples)
        assertEquals(4.0, stats.chargingHours, 1e-6)
        assertEquals(4.0, stats.screenOffHours, 1e-6)
        assertEquals(0.0, stats.screenOnHours, 1e-6)
        // 8 puntos en 4 h sin cargar: la carga no diluye la media
        assertEquals(2.0, stats.screenOffPctPerHour!!, 1e-6)
    }

    @Test
    fun levelRisingIsNotCountedAsDrain() {
        val stats = HistoryDb.stats(listOf(sample(0, 60, 0.0), sample(2 * hour, 70, 0.0)))
        assertEquals(0.0, stats.screenOffHours, 1e-6)
    }

    @Test
    fun previousSampleStateSeedsTheInterval() {
        // La pantalla se apaga a los 30 min. Si al empezar ya estaba apagada, la hora entera fue apagada.
        val changes = listOf(30 * 60_000L to false)
        assertEquals(0.0, ScreenTimeline.fraction(changes, 0, hour, false), 1e-6)
        // Sin estado inicial se adivinaba lo contrario del primer cambio: medio intervalo mal contado.
        assertEquals(0.5, ScreenTimeline.fraction(changes, 0, hour, null), 1e-6)
    }

    @Test
    fun noChangesMeansTheStateStayed() {
        assertEquals(1.0, ScreenTimeline.fraction(emptyList(), 0, hour, true), 1e-6)
        assertEquals(0.0, ScreenTimeline.fraction(emptyList(), 0, hour, false), 1e-6)
    }

    @Test
    fun twoChangesSplitTheInterval() {
        // Encendida al empezar, se apaga a los 15 min y se enciende a los 45: 30 de 60 min encendida
        val changes = listOf(15 * 60_000L to false, 45 * 60_000L to true)
        assertEquals(0.5, ScreenTimeline.fraction(changes, 0, hour, true), 1e-6)
    }
}
