package pl.foxsoftware.batterywatch.data

import android.app.AppOpsManager
import android.app.KeyguardManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.os.PowerManager
import android.os.Process
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import pl.foxsoftware.batterywatch.charging.ChargingTrigger
import pl.foxsoftware.batterywatch.domain.HistoryAnalyzer
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

data class Sample(
    val timestamp: Long,
    val levelPct: Int,
    /** null = brak odczytu prądu. */
    val dischargeMa: Int?,
    /** null = brak odczytu temperatury. */
    val temperatureC: Double?,
    /** Podłączony do zasilania, także gdy ochrona baterii wstrzymała ładowanie (np. na 80%). */
    val charging: Boolean,
    /** Fracción del intervalo con la pantalla encendida (0..1), o [UNKNOWN] si no se pudo medir. */
    val screenOnFraction: Double,
    /** Pantalla encendida al tomar la muestra: estado inicial del intervalo siguiente. */
    val screenAtEnd: Boolean = true,
    /** Bloqueado en el momento de la muestra; null en filas anteriores a la versión 2. */
    val locked: Boolean? = null,
    /** En reposo profundo (doze) en el momento de la muestra; null si no se sabe. */
    val dozing: Boolean? = null,
) {
    /** false cuando la fracción es un respaldo y no una medida. */
    val screenKnown: Boolean get() = screenOnFraction >= 0

    companion object {
        /** Valor de [screenOnFraction] cuando el sistema no dejó medir la pantalla. */
        const val UNKNOWN = -1.0
    }
}

data class HistoryStats(
    val screenOffPctPerHour: Double?,
    val screenOnPctPerHour: Double?,
    val screenOffHours: Double,
    val screenOnHours: Double,
    /** Horas con el cargador puesto: no son consumo, pero tampoco un hueco. */
    val chargingHours: Double,
)

class HistoryDb(context: Context) : SQLiteOpenHelper(context, "history.db", null, 2) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE samples (ts INTEGER PRIMARY KEY, level INTEGER, ma INTEGER, temp REAL, charging INTEGER, " +
                "screen_on REAL, screen_end INTEGER, locked INTEGER, dozing INTEGER)",
        )
        createDayApps(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE samples ADD COLUMN screen_end INTEGER")
            db.execSQL("ALTER TABLE samples ADD COLUMN locked INTEGER")
            db.execSQL("ALTER TABLE samples ADD COLUMN dozing INTEGER")
            createDayApps(db)
        }
    }

    private fun createDayApps(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS day_apps (day TEXT PRIMARY KEY, apps TEXT)")
    }

    fun insert(s: Sample) {
        writableDatabase.insertWithOnConflict("samples", null, ContentValues().apply {
            put("ts", s.timestamp)
            put("level", s.levelPct)
            put("ma", s.dischargeMa)
            put("temp", s.temperatureC)
            put("charging", if (s.charging) 1 else 0)
            put("screen_on", s.screenOnFraction)
            put("screen_end", if (s.screenAtEnd) 1 else 0)
            if (s.locked == null) putNull("locked") else put("locked", if (s.locked) 1 else 0)
            if (s.dozing == null) putNull("dozing") else put("dozing", if (s.dozing) 1 else 0)
        }, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun read(c: android.database.Cursor) = Sample(
        timestamp = c.getLong(0),
        levelPct = c.getInt(1),
        dischargeMa = if (c.isNull(2)) null else c.getInt(2),
        temperatureC = if (c.isNull(3)) null else c.getDouble(3),
        charging = c.getInt(4) == 1,
        screenOnFraction = c.getDouble(5),
        screenAtEnd = if (c.isNull(6)) true else c.getInt(6) == 1,
        locked = if (c.isNull(7)) null else c.getInt(7) == 1,
        dozing = if (c.isNull(8)) null else c.getInt(8) == 1,
    )

    private val columns = "ts, level, ma, temp, charging, screen_on, screen_end, locked, dozing"

    fun since(fromTs: Long): List<Sample> =
        readableDatabase.rawQuery("SELECT $columns FROM samples WHERE ts >= ? ORDER BY ts", arrayOf(fromTs.toString())).use { c ->
            buildList { while (c.moveToNext()) add(read(c)) }
        }

    fun last(): Sample? = readableDatabase.rawQuery(
        "SELECT $columns FROM samples ORDER BY ts DESC LIMIT 1", null,
    ).use { c -> if (c.moveToFirst()) read(c) else null }

    /** Apps que más gastaron con la pantalla apagada el día [day], tal como las vio el último análisis. */
    fun saveDayApps(day: String, apps: String) {
        writableDatabase.insertWithOnConflict(
            "day_apps", null, ContentValues().apply { put("day", day); put("apps", apps) },
            SQLiteDatabase.CONFLICT_REPLACE,
        )
    }

    fun dayApps(days: List<String>): Map<String, String> {
        if (days.isEmpty()) return emptyMap()
        val marks = days.joinToString(",") { "?" }
        return readableDatabase.rawQuery(
            "SELECT day, apps FROM day_apps WHERE day IN ($marks)", days.toTypedArray(),
        ).use { c ->
            buildMap { while (c.moveToNext()) put(c.getString(0), c.getString(1)) }
        }
    }

    companion object {
        /** Hueco máximo que se cuenta como intervalo continuo, igual que HistoryAnalyzer.GAP_MS. */
        const val MAX_GAP_MS = 3 * 3_600_000L

        /**
         * Ritmo de descarga por separado para los tramos con la pantalla casi siempre apagada o encendida.
         * Desde la 1.6.0 cada intervalo se reparte entre pantalla encendida y apagada según su fracción,
         * en vez de exigir que caiga entero en una banda: con uso normal, casi ningún tramo lo hacía y las
         * dos cifras se quedaban en 0,0 h. El hueco máximo es el mismo que en [HistoryAnalyzer.GAP_MS]: uno
         * más corto tiraría las noches, porque Doze retrasa la medida 2–2,7 h.
         */
        fun stats(samples: List<Sample>): HistoryStats {
            var offDrop = 0.0; var offH = 0.0; var onDrop = 0.0; var onH = 0.0; var chargeH = 0.0
            for ((a, b) in samples.zipWithNext()) {
                val h = (b.timestamp - a.timestamp) / 3_600_000.0
                if (h <= 0) continue
                // El tiempo cargando no es consumo y no entra en los porcentajes, pero se cuenta aparte:
                // antes se quedaba fuera de todo y acababa sumado en «sin datos», que no era verdad.
                if (a.charging || b.charging) { chargeH += h; continue }
                if (h > HistoryAnalyzer.GAP_MS / 3_600_000.0) continue
                // Sin poder medir la pantalla el tramo no entra en ningún ritmo (antes se contaba con el
                // estado de la muestra anterior y salía un porcentaje inventado).
                if (!b.screenKnown) continue
                val drop = (a.levelPct - b.levelPct).toDouble()
                if (drop < 0) continue
                val on = b.screenOnFraction.coerceIn(0.0, 1.0)
                onH += h * on
                onDrop += drop * on
                offH += h * (1 - on)
                offDrop += drop * (1 - on)
            }
            return HistoryStats(
                screenOffPctPerHour = if (offH >= 1) offDrop / offH else null,
                screenOnPctPerHour = if (onH >= 0.5) onDrop / onH else null,
                screenOffHours = offH,
                screenOnHours = onH,
                chargingHours = chargeH,
            )
        }
    }
}

/**
 * Reparto del tiempo de pantalla a partir de los cambios de estado. Puro y sin Android, para poder probarlo:
 * recibe la lista de cambios (instante, encendida) y el estado con el que empezaba el intervalo.
 */
object ScreenTimeline {

    fun fraction(changes: List<Pair<Long, Boolean>>, from: Long, to: Long, initialOn: Boolean?): Double {
        if (to <= from) return if (initialOn ?: true) 1.0 else 0.0
        if (changes.isEmpty()) return if (initialOn ?: true) 1.0 else 0.0
        // El estado inicial es el de la muestra anterior; solo si no lo hay se deduce del primer cambio.
        var state = initialOn ?: !changes.first().second
        var t = from
        var onMs = 0L
        for ((ts, s) in changes) {
            if (state) onMs += ts - t
            state = s
            t = ts
        }
        if (state) onMs += to - t
        return onMs.toDouble() / (to - from)
    }
}

/** Co 15 min zapisuje próbkę. Bez stałej usługi, żeby narzędzie samo nie zużywało baterii. */
class HistoryWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val live = DeviceReader(applicationContext).live()
        val db = HistoryDb(applicationContext)
        val prev = db.last()
        val from = prev?.timestamp ?: (live.timestamp - 15 * 60_000)
        db.insert(
            Sample(
                timestamp = live.timestamp,
                levelPct = live.levelPct,
                dischargeMa = live.dischargeMa,
                temperatureC = live.temperatureC,
                // Con el cargador puesto aunque la protección de batería frene la carga: no es consumo.
                charging = live.onPower,
                screenOnFraction = screenOnFraction(applicationContext, from, live.timestamp, live.screenOn, prev?.screenAtEnd),
                screenAtEnd = live.screenOn,
                locked = locked(applicationContext),
                dozing = dozing(applicationContext),
            ),
        )
        // Al desenchufar se cierra un ciclo: es el momento del informe del ciclo.
        if (prev?.charging == true && !live.onPower) {
            MorningReportScheduler.afterUnplug(applicationContext, live.timestamp)
        }
        // Wyzwalacz monitora ładowania uzbrajamy tylko przy odłączonej ładowarce, inaczej odpalałby co 15 min
        if (!live.onPower) {
            ChargingPrefs(applicationContext).suppressedUntilUnplug = false
            ChargingTrigger.arm(applicationContext)
        }
        return Result.success()
    }

    companion object {
        private const val NAME = "history-sampler"

        fun schedule(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                NAME, ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<HistoryWorker>(15, TimeUnit.MINUTES).build(),
            )
        }

        /** Bloqueado ahora mismo (sin permiso especial: isKeyguardLocked es público). */
        fun locked(context: Context): Boolean? = try {
            context.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked
        } catch (_: Exception) {
            null
        }

        /** En reposo profundo (doze) ahora mismo. */
        fun dozing(context: Context): Boolean? = try {
            context.getSystemService(PowerManager::class.java)?.isDeviceIdleMode
        } catch (_: Exception) {
            null
        }

        /**
         * Fracción del intervalo con la pantalla encendida, según los eventos SCREEN_INTERACTIVE/NON_INTERACTIVE.
         * [initialOn] es el estado al final de la muestra anterior: sin él había que adivinarlo y cada tramo
         * podía sumar hasta un intervalo entero mal contado.
         * Sin acceso a los datos de uso el sistema devuelve una lista vacía en vez de un error, que parecería
         * «sin cambios»: por eso el permiso se comprueba aquí y se devuelve [Sample.UNKNOWN].
         */
        fun screenOnFraction(context: Context, from: Long, to: Long, screenOnNow: Boolean, initialOn: Boolean?): Double {
            if (!canReadUsage(context)) return Sample.UNKNOWN
            if (to <= from) return if (screenOnNow) 1.0 else 0.0
            val usm = context.getSystemService(UsageStatsManager::class.java)
            val events = try {
                usm.queryEvents(from, to)
            } catch (_: SecurityException) {
                return Sample.UNKNOWN
            } catch (_: Exception) {
                return Sample.UNKNOWN
            }
            val changes = mutableListOf<Pair<Long, Boolean>>()
            val e = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(e)
                when (e.eventType) {
                    UsageEvents.Event.SCREEN_INTERACTIVE -> changes += e.timeStamp to true
                    UsageEvents.Event.SCREEN_NON_INTERACTIVE -> changes += e.timeStamp to false
                }
            }
            return ScreenTimeline.fraction(changes, from, to, initialOn ?: screenOnNow)
        }

        /** Do statystyk użycia wystarcza appop; w trybie domyślnym decyduje uprawnienie. */
        private fun canReadUsage(context: Context): Boolean {
            val mode = context.getSystemService(AppOpsManager::class.java)
                .unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
            return mode == AppOpsManager.MODE_ALLOWED || (
                mode == AppOpsManager.MODE_DEFAULT &&
                    context.checkSelfPermission(android.Manifest.permission.PACKAGE_USAGE_STATS) == PackageManager.PERMISSION_GRANTED
                )
        }
    }
}

/** Guarda el top de apps con la pantalla apagada del ciclo, para el resumen diario en CSV. */
object DayApps {
    private val clock = SimpleDateFormat("HH:mm", Locale.US)

    /**
     * La cifra es una foto del ciclo desde la última carga, no del día entero: se guarda con la hora a
     * la que se tomó, para que el CSV no haga creer que es el día completo.
     */
    fun save(
        db: HistoryDb,
        report: pl.foxsoftware.batterywatch.data.BatteryStatsReport,
        name: (Int) -> String,
        day: LocalDate = LocalDate.now(),
        now: Long = System.currentTimeMillis(),
    ) {
        val top = report.apps.filter { it.onBatteryScreenOffMah > 0 }
            .sortedByDescending { it.onBatteryScreenOffMah }
            .take(3)
        if (top.isEmpty()) return
        val apps = top.joinToString("; ") { "${name(it.uid)} ${it.onBatteryScreenOffMah.toInt()} mAh" }
        val stamp = synchronized(clock) { clock.format(Date(now)) }
        db.saveDayApps(day.toString(), "$stamp · $apps")
    }
}
