package pl.foxsoftware.batterywatch.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import android.content.Intent
import android.provider.Settings
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LifecycleEventEffect
import pl.foxsoftware.batterywatch.R
import pl.foxsoftware.batterywatch.data.BatteryOptimization
import pl.foxsoftware.batterywatch.data.CsvExport
import pl.foxsoftware.batterywatch.data.MorningReport
import pl.foxsoftware.batterywatch.data.MorningReportPrefs
import pl.foxsoftware.batterywatch.data.MorningReportScheduler
import pl.foxsoftware.batterywatch.domain.DaySummary
import pl.foxsoftware.batterywatch.domain.FindingsEngine
import java.text.DateFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

/** Cuantos dias se pintan de golpe antes de ofrecer "ver todos". */
private const val DAYS_PREVIEW = 45

@Composable
fun HistoryScreen(vm: MainViewModel) {
    // null = todo el historial guardado
    var hours by rememberSaveable { mutableStateOf<Int?>(24) }
    var showAllDays by rememberSaveable { mutableStateOf(false) }
    val history by vm.history.collectAsState()
    LaunchedEffect(hours) {
        showAllDays = false
        vm.loadHistory(hours)
    }
    // Al volver a la app (por ejemplo al día siguiente) el rango y las muestras ya son otros.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.loadHistory(hours) }

    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
        // El nombre del rango se usa también en los botones de exportar, para que digan qué llevan dentro.
        val rangeOptions = listOf(
            24 to "24 h",
            72 to stringResource(R.string.hist_3d),
            168 to stringResource(R.string.hist_7d),
            720 to stringResource(R.string.hist_30d),
            2160 to stringResource(R.string.hist_90d),
            8760 to stringResource(R.string.hist_1y),
            null to stringResource(R.string.hist_all),
        )
        val rangeLabel = rangeOptions.firstOrNull { it.first == hours }?.second ?: rangeOptions.first().second
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            rangeOptions.forEach { (h, label) ->
                FilterChip(selected = hours == h, onClick = { hours = h }, label = { Text(label) })
            }
        }
        val ctx = LocalContext.current
        // El CSV sigue el idioma con el que se están pintando los textos: separador y decimal incluidos.
        val csvStyle = CsvExport.Style.forLocale(LocalConfiguration.current.locales[0])
        if (history?.usageGranted == false) {
            Card(
                Modifier.fillMaxWidth().padding(top = 12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text(stringResource(R.string.hist_usage_missing_title), style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(R.string.hist_usage_missing_text), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = {
                        runCatching { ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
                    }) { Text(stringResource(R.string.hist_usage_open)) }
                }
            }
        }
        val morningPrefs = remember { MorningReportPrefs(ctx) }
        var morning by remember { mutableStateOf(morningPrefs.enabled) }
        Card(Modifier.fillMaxWidth().padding(top = 12.dp)) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.morning_settings), style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringResource(R.string.morning_settings_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    // Mientras falten ciclos no hay media ni aviso: se dice cuántos van.
                    val cycles = history?.cycleCount ?: 0
                    if (morning && cycles < MorningReport.MIN_CYCLES_FOR_AVERAGE) {
                        Text(
                            stringResource(
                                R.string.morning_cycles_count, cycles, MorningReport.MIN_CYCLES_FOR_AVERAGE,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Switch(
                    checked = morning,
                    onCheckedChange = {
                        morning = it
                        morningPrefs.enabled = it
                        if (!it) MorningReportScheduler.cancel(ctx)
                    },
                )
            }
        }
        val h = history ?: return@Column
        val samples = h.samples
        val stats = h.stats
        val first = samples.firstOrNull()?.let { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(it.timestamp)) }
        Text(
            if (first != null) stringResource(R.string.hist_samples_since, samples.size, first)
            else stringResource(R.string.hist_samples, samples.size),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 8.dp),
        )
        val csvHeaders = historyCsvHeaders()
        CsvExportButton(
            label = stringResource(R.string.csv_export_samples, rangeLabel),
            suggestedName = { CsvExport.rangedFileName("history", hours, LocalDate.now()) },
        ) { CsvExport.samplesCsv(csvHeaders, samples, csvStyle) }
        // Cuatro tarjetas en dos filas: apagada y encendida arriba, cargando y sin datos abajo. Cada tramo
        // va a una sola tarjeta, así que las cuatro suman el rango entero.
        val windowHours = (h.to - h.from) / 3_600_000.0
        val noDataHours = (windowHours - stats.screenOffHours - stats.screenOnHours - stats.chargingHours)
            .coerceAtLeast(0.0)
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile(
                stringResource(R.string.screen_off),
                stats.screenOffPctPerHour?.let { "%.1f%%/h".format(it) } ?: "–",
                Modifier.weight(1f),
                stringResource(R.string.hist_from_hours, stats.screenOffHours),
            )
            StatTile(
                stringResource(R.string.screen_on),
                stats.screenOnPctPerHour?.let { "%.1f%%/h".format(it) } ?: "–",
                Modifier.weight(1f),
                stringResource(R.string.hist_from_hours, stats.screenOnHours),
            )
        }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile(
                stringResource(R.string.stat_charging),
                "%.1f h".format(stats.chargingHours),
                Modifier.weight(1f),
                stringResource(R.string.hist_from_hours, windowHours),
            )
            StatTile(
                stringResource(R.string.stat_no_data),
                "%.1f h".format(noDataHours),
                Modifier.weight(1f),
                stringResource(R.string.hist_from_hours, windowHours),
            )
        }
        Text(
            stringResource(R.string.hist_window_total, windowHours),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )

        // Exención de optimización de batería: opcional, y solo se ofrece si aún no la tiene.
        var exempt by remember { mutableStateOf(BatteryOptimization.isExempt(ctx)) }
        val lifecycleOwner = LocalLifecycleOwner.current
        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) exempt = BatteryOptimization.isExempt(ctx)
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }
        Card(Modifier.fillMaxWidth().padding(top = 12.dp)) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.battery_exempt_title), style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringResource(if (exempt) R.string.battery_exempt_on else R.string.battery_exempt_off),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (!exempt) {
                    TextButton(onClick = { BatteryOptimization.request(ctx) }) {
                        Text(stringResource(R.string.battery_exempt_button))
                    }
                }
            }
        }
        SectionTitle(stringResource(R.string.hist_level_chart))
        TimeLineChart(h.levelSeries, h.from, h.to, minY = 0f, maxY = 100f)
        SectionTitle(stringResource(R.string.chart_temperature))
        TimeLineChart(h.tempSeries, h.from, h.to)

        if (h.days.isNotEmpty()) {
            SectionTitle(stringResource(R.string.hist_days))
            Text(
                stringResource(R.string.hist_days_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            val shown = if (showAllDays) h.days else h.days.take(DAYS_PREVIEW)
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    shown.forEach { DayRow(it) }
                }
            }
            if (shown.size < h.days.size) {
                TextButton(onClick = { showAllDays = true }) {
                    Text(stringResource(R.string.hist_show_all_days, h.days.size))
                }
            }
            val dayHeaders = dailyCsvHeaders()
            CsvExportButton(
                label = stringResource(R.string.csv_export_days, rangeLabel),
                suggestedName = { CsvExport.rangedFileName("days", hours, LocalDate.now()) },
            ) {
                CsvExport.dailyCsv(
                    dayHeaders,
                    h.days.map { d ->
                        CsvExport.DailyRow(
                            date = d.date.toString(),
                            screenOnHours = d.screenOnHours,
                            screenOffPctPerHour = d.screenOffPctPerHour,
                            dropPct = d.dropPct,
                            charges = d.charges,
                            maxTempC = d.maxTempC,
                            deepSleepPct = d.deepSleepPct,
                            coverageHours = d.coverageHours,
                            topApps = h.dayApps[d.date.toString()].orEmpty(),
                        )
                    },
                    csvStyle,
                )
            }
        }
        Text(
            stringResource(R.string.hist_empty_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 12.dp),
        )
    }
}

/** Cabeceras del CSV en el idioma de la interfaz. */
@Composable
private fun historyCsvHeaders(): List<String> = listOf(
    stringResource(R.string.csv_h_time),
    stringResource(R.string.csv_h_timestamp_ms),
    stringResource(R.string.csv_h_level),
    stringResource(R.string.csv_h_ma),
    stringResource(R.string.csv_h_temp),
    stringResource(R.string.csv_h_charging),
    stringResource(R.string.csv_h_screen_pct),
    stringResource(R.string.csv_h_locked),
    stringResource(R.string.csv_h_dozing),
)

/** Cabeceras del resumen diario. */
@Composable
private fun dailyCsvHeaders(): List<String> = listOf(
    stringResource(R.string.csv_h_day),
    stringResource(R.string.csv_h_screen_on_hours),
    stringResource(R.string.csv_h_off_rate),
    stringResource(R.string.csv_h_drop),
    stringResource(R.string.csv_h_charges),
    stringResource(R.string.csv_h_max_temp),
    stringResource(R.string.csv_h_deep_sleep),
    stringResource(R.string.csv_h_coverage),
    stringResource(R.string.csv_h_top_apps),
)

@Composable
private fun DayRow(d: DaySummary) {
    val formatter = remember {
        val pattern = android.text.format.DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEdMMM")
        DateTimeFormatter.ofPattern(pattern, Locale.getDefault())
    }
    val today = d.date == LocalDate.now()
    val date = d.date.format(formatter) + when {
        today -> " · " + stringResource(R.string.hist_day_today)
        d.partial -> " · " + stringResource(R.string.hist_day_partial)
        else -> ""
    }
    val offRate = d.screenOffPctPerHour?.let { "%.1f%%/h".format(it) } ?: "–"
    KeyValueRow(
        date,
        "${d.dropPct}%",
        stringResource(
            R.string.hist_day_sub,
            offRate,
            FindingsEngine.fmt((d.screenOnHours * 3_600_000).toLong()),
            d.charges,
            d.maxTempC?.let { "%.0f °C".format(it) } ?: "–",
        ),
    )
}
