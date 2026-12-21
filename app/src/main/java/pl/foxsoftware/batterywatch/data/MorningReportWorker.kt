package pl.foxsoftware.batterywatch.data

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import pl.foxsoftware.batterywatch.MainActivity
import pl.foxsoftware.batterywatch.R
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Interruptor del informe y último ciclo avisado, para no repetirlo. */
class MorningReportPrefs(context: Context) {
    private val sp = context.getSharedPreferences("morning", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = sp.getBoolean("enabled", true)
        set(v) = sp.edit().putBoolean("enabled", v).apply()

    /** Fin del último ciclo del que ya se avisó; 0 = ninguno. */
    var lastCycleEnd: Long
        get() = sp.getLong("last_cycle_end", 0L)
        set(v) = sp.edit().putLong("last_cycle_end", v).apply()
}

/**
 * Programa el informe cuando se desenchufa. De madrugada espera a las 08:00, para no sonar mientras duerme;
 * a cualquier otra hora sale en el momento.
 */
object MorningReportScheduler {
    private const val NAME = "cycle-report"
    private const val QUIET_FROM_HOUR = 23
    private const val QUIET_TO_HOUR = 7
    private const val MORNING_HOUR = 8

    /** [unplugAt] es el instante del desenchufe. */
    fun afterUnplug(context: Context, unplugAt: Long, zone: ZoneId = ZoneId.systemDefault()) {
        if (!MorningReportPrefs(context).enabled) return
        val zoned = Instant.ofEpochMilli(unplugAt).atZone(zone)
        val quiet = zoned.hour >= QUIET_FROM_HOUR || zoned.hour < QUIET_TO_HOUR
        val delay = if (quiet) {
            val day = if (zoned.hour >= QUIET_FROM_HOUR) zoned.toLocalDate().plusDays(1) else zoned.toLocalDate()
            val target = day.atTime(MORNING_HOUR, 0).atZone(zone).toInstant().toEpochMilli()
            (target - System.currentTimeMillis()).coerceAtLeast(0L)
        } else {
            0L
        }
        val request = OneTimeWorkRequestBuilder<MorningReportWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(NAME, ExistingWorkPolicy.REPLACE, request)
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(NAME)
    }
}

/** Calcula el informe del último ciclo cerrado y lo manda como notificación. */
class MorningReportWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val prefs = MorningReportPrefs(ctx)
        if (!prefs.enabled) return Result.success()
        val now = System.currentTimeMillis()
        val samples = HistoryDb(ctx).since(now - (MorningReport.AVERAGE_CYCLES + 2) * 86_400_000L)
        val report = MorningReport.report(samples) ?: return Result.success()
        // Un aviso por ciclo, y solo cuando hay media con la que comparar: sin ella el aviso no dice nada.
        if (report.cycleEnd == prefs.lastCycleEnd) return Result.success()
        val avg = report.averagePctPerHour ?: return Result.success()
        notify(ctx, report, avg)
        prefs.lastCycleEnd = report.cycleEnd
        return Result.success()
    }

    private fun fmt(v: Double): String = String.format(Locale.getDefault(), "%.1f", v)

    private fun notify(ctx: Context, r: CycleReport, avg: Double) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, ctx.getString(R.string.morning_channel), NotificationManager.IMPORTANCE_DEFAULT),
        )
        val text = ctx.getString(
            if (r.pctPerHour <= avg) R.string.morning_text_below else R.string.morning_text_above,
            fmt(r.pctPerHour),
            fmt(r.hours),
            r.cyclesCompared,
            fmt(avg),
        )
        val intent = Intent(ctx, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_TAB, MainActivity.TAB_HISTORY)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pending = PendingIntent.getActivity(
            ctx, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = Notification.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_tab_history)
            .setContentTitle(ctx.getString(R.string.morning_title))
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        runCatching { nm.notify(ID, notification) }
    }

    private companion object {
        const val CHANNEL = "morning_report"
        const val ID = 4402
    }
}
