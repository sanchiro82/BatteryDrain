package pl.foxsoftware.batterywatch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.foxsoftware.batterywatch.data.ChargeSession
import pl.foxsoftware.batterywatch.data.CsvExport
import pl.foxsoftware.batterywatch.data.Sample
import pl.foxsoftware.batterywatch.domain.ChargeSample
import java.time.LocalDate
import java.util.Locale

/**
 * El CSV se abre en Excel. En español va «;» y coma decimal; en inglés «,» y punto. Siempre BOM y CRLF.
 */
class CsvExportTest {

    private val es = CsvExport.Style.Spanish
    private val en = CsvExport.Style.English

    private val sampleHeaders = listOf("tiempo", "nivel", "mA", "temp", "cargando", "pantalla", "bloqueado", "reposo")
    private val sessionHeaders = listOf("id", "inicio", "fin", "cargador", "W", "inicio_nivel", "fin_nivel", "temp_max", "mA_pico", "minutos", "inicio_estimado")
    private val chargeHeaders = listOf("tiempo", "nivel", "mA", "mV", "temp", "pantalla", "contador", "estado")

    private fun sample(ts: Long, level: Int, temp: Double = 31.44) =
        Sample(ts, level, -300, temp, false, 0.25)

    private fun session(id: Long, start: Long, end: Long?) = ChargeSession(
        id = id, startTs = start, endTs = end, plug = "ac", maxChargerW = 18.0,
        startLevel = 20, endLevel = 80, maxTempC = 33.2, peakMa = 3000,
    )

    private fun charge(ts: Long) = ChargeSample(
        timestamp = ts, levelPct = 50, currentMa = 1200, voltageMv = 4200, temperatureC = 32.5,
        screenOn = false, chargeCounterUah = 1_900_000, status = 2,
    )

    @Test
    fun appsTableHasOneRowPerAppInBothStyles() {
        val headers = listOf("app", "uid", "total mAh", "% of on-battery")
        val rows = listOf(
            CsvExport.AppRow(
                name = "Chrome", uid = 10123, totalMah = 49.0, screenOffMah = 40.0, screenOnMah = 9.0,
                chargingMah = 0.0, sharePct = 62.5, foregroundMs = 60_000, backgroundMs = 120_000,
                cachedMs = 0, wakeups = 3, cpuMs = 90_000, wifiBytes = 1_048_576, mobileBytes = 0,
            ),
        )
        val en = CsvExport.appsCsv(headers, rows, CsvExport.Style.English)
        assertTrue(en.contains("Chrome,10123,49.0,40.0,9.0,0.0,62.5,1,2,0,3,2,1.0,0.0"))
        val es = CsvExport.appsCsv(headers, rows, CsvExport.Style.Spanish)
        assertTrue(es.contains("Chrome;10123;49,0;40,0;9,0;0,0;62,5;1;2;0;3;2;1,0;0,0"))
    }

    @Test
    fun startsWithBomAndHeader() {
        val csv = CsvExport.samplesCsv(sampleHeaders, listOf(sample(1_700_000_000_000L, 80)), es)
        assertTrue(csv.startsWith(CsvExport.BOM))
        assertEquals(
            "tiempo;nivel;mA;temp;cargando;pantalla;bloqueado;reposo",
            csv.removePrefix(CsvExport.BOM).substringBefore("\r\n"),
        )
    }

    @Test
    fun oneRowPerSamplePlusHeader() {
        val csv = CsvExport.samplesCsv(sampleHeaders, listOf(sample(1L, 90), sample(2L, 80), sample(3L, 70)), es)
        assertEquals(4, csv.split("\r\n").filter { it.isNotEmpty() }.size)
    }

    @Test
    fun decimalsUseCommaAndNoThousandSeparator() {
        val csv = CsvExport.samplesCsv(sampleHeaders, listOf(sample(1_700_000_000_000L, 80, temp = 31.44)), es)
        val data = csv.split("\r\n")[1]
        assertTrue(data, data.contains("31,4"))
        assertFalse(data, data.contains("31.4"))
        assertTrue(data, data.endsWith(";0;25;;"))
    }

    @Test
    fun englishStyleUsesCommaAndDot() {
        val csv = CsvExport.samplesCsv(sampleHeaders, listOf(sample(1_700_000_000_000L, 80, temp = 31.44)), en)
        val data = csv.split("\r\n")[1]
        assertTrue(data, data.contains("31.4"))
        assertFalse(data, data.contains("31,4"))
        assertTrue(data, data.endsWith(",0,25,,"))
    }

    @Test
    fun englishCellWithCommaIsQuoted() {
        assertEquals("\"a,b\"", CsvExport.cell("a,b", en))
        assertEquals("a;b", CsvExport.cell("a;b", en))
        assertEquals("\"a;b\"", CsvExport.cell("a;b", es))
    }

    @Test
    fun styleFollowsTheInterfaceLanguage() {
        assertEquals(es, CsvExport.Style.forLocale(Locale.forLanguageTag("es-ES")))
        assertEquals(es, CsvExport.Style.forLocale(Locale.forLanguageTag("de-DE")))
        assertEquals(en, CsvExport.Style.forLocale(Locale.forLanguageTag("en-US")))
        assertEquals(en, CsvExport.Style.forLocale(Locale.forLanguageTag("en-GB")))
    }

    @Test
    fun cellsWithSeparatorOrQuotesAreEscaped() {
        assertEquals("\"a;b\"", CsvExport.cell("a;b", es))
        assertEquals("\"di \"\"hola\"\"\"", CsvExport.cell("di \"hola\"", es))
        assertEquals("normal", CsvExport.cell("normal", es))
        assertEquals("\"dos\nlineas\"", CsvExport.cell("dos\nlineas", es))
    }

    @Test
    fun fallbackFractionLeavesTheCellEmpty() {
        val unknown = Sample(1_700_000_000_000L, 80, -300, 31.4, false, Sample.UNKNOWN, true, null, null)
        val data = CsvExport.samplesCsv(sampleHeaders, listOf(unknown), es).split("\r\n")[1]
        assertTrue(data, data.endsWith(";0;;;"))
    }

    @Test
    fun lockedAndDozingColumnsCarryZeroOrOne() {
        val s = Sample(1_700_000_000_000L, 80, -300, 31.4, false, 0.5, true, locked = true, dozing = false)
        val data = CsvExport.samplesCsv(sampleHeaders, listOf(s), es).split("\r\n")[1]
        assertTrue(data, data.endsWith(";50;1;0"))
    }

    @Test
    fun dailySummaryHasOneRowPerDay() {
        val rows = listOf(
            CsvExport.DailyRow("2026-12-15", 3.52, 1.4, 41, 2, 33.4, 78.0, 20.5, "14:05 · Instagram 402 mAh; Chrome 210 mAh"),
            CsvExport.DailyRow("2026-12-16", 2.0, null, 12, 0, 30.1, null, 9.0, ""),
        )
        val csv = CsvExport.dailyCsv(listOf("día", "horas", "ritmo", "bajada", "cargas", "temp", "reposo", "datos", "apps"), rows, es)
        val lines = csv.removePrefix(CsvExport.BOM).split("\r\n").filter { it.isNotEmpty() }
        assertEquals(3, lines.size)
        // la celda de apps lleva «;» dentro, así que va entre comillas
        assertEquals(
            "2026-12-15;3,5;1,4;41;2;33,4;78;20,5;\"14:05 · Instagram 402 mAh; Chrome 210 mAh\"",
            lines[1],
        )
        assertEquals("2026-12-16;2,0;;12;0;30,1;;9,0;", lines[2])
    }

    @Test
    fun emptyValuesLeaveEmptyCell() {
        assertEquals("", CsvExport.num(null, es))
        assertEquals("", CsvExport.num(Double.NaN, es))
        assertEquals("", CsvExport.num(null, en))
    }

    @Test
    fun fileNameCarriesTheRange() {
        val day = LocalDate.of(2026, 12, 21)
        assertEquals("batterydrain-history-7d-2026-12-21.csv", CsvExport.rangedFileName("history", 168, day))
        assertEquals("batterydrain-days-7d-2026-12-21.csv", CsvExport.rangedFileName("days", 168, day))
        assertEquals("batterydrain-history-24h-2026-12-21.csv", CsvExport.rangedFileName("history", 24, day))
        assertEquals("batterydrain-history-all-2026-12-21.csv", CsvExport.rangedFileName("history", null, day))
        assertEquals("36h", CsvExport.rangeTag(36))
    }

    @Test
    fun activeSessionHasNoEndOrMinutes() {
        val csv = CsvExport.sessionsCsv(sessionHeaders, listOf(session(7, 1_700_000_000_000L, null)), es)
        val data = csv.split("\r\n")[1]
        assertTrue(data, data.startsWith("7;"))
        // fin vacío y minutos vacíos: "...;2023-11-14 23:13:20;;ac;...;3000;"
        assertTrue(data, data.contains(";;ac;"))
        assertTrue(data, data.endsWith("3000;;0"))
    }

    @Test
    fun finishedSessionCarriesDurationInMinutes() {
        val start = 1_700_000_000_000L
        val csv = CsvExport.sessionsCsv(sessionHeaders, listOf(session(8, start, start + 90 * 60_000L)), es)
        val data = csv.split("\r\n")[1]
        assertTrue(data, data.endsWith(";90,0;0"))
        assertTrue(data, data.contains(";18,0;20;80;33,2;3000;"))
    }

    @Test
    fun sessionSamplesKeepCounterAndStatus() {
        val csv = CsvExport.sessionSamplesCsv(chargeHeaders, listOf(charge(1_700_000_000_000L)), es)
        val data = csv.split("\r\n")[1]
        assertTrue(data, data.contains(";1200;4200;32,5;0;1900000;2"))
    }
}
