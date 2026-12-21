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
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Interruptor del aviso matinal y día del último aviso, para no repetirlo. */
class MorningReportPrefs(context: Context) {
    private val sp = context.getSharedPreferences("morning", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = sp.getBoolean("enabled", true)
        set(v) = sp.edit().putBoolean("enabled", v).apply()

    var lastDay: String?
        get() = sp.getString("last_day", null)
        set(v) = sp.edit().putString("last_day", v).apply()
}

/**
 * Programa el aviso de la mañana para la próxima hora [HOUR]:00. Se reprograma solo al terminar
 * cada ejecución, así que no hace falta un trabajo periódico (que no respeta la hora por Doze).
 */
object MorningReportScheduler {
    private const val NAME = "morning-report"
    const val HOUR = 8

    fun schedule(context: Context) {
        if (!MorningReportPrefs(context).enabled) return
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        var target = LocalDate.now(zone).atTime(HOUR, 0).atZone(zone).toInstant().toEpochMilli()
        if (target <= now) target += 86_400_000L
        val request = OneTimeWorkRequestBuilder<MorningReportWorker>()
            .setInitialDelay(target - now, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(NAME, ExistingWorkPolicy.REPLACE, request)
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(NAME)
    }
}

/** Calcula el informe de la noche y lo manda como notificación; después programa el de mañana. */
class MorningReportWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val prefs = MorningReportPrefs(ctx)
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone).toString()
        val now = System.currentTimeMillis()
        if (prefs.enabled && prefs.lastDay != today) {
            val samples = HistoryDb(ctx).since(now - (MorningReport.AVERAGE_NIGHTS + 2) * 86_400_000L)
            val report = MorningReport.report(samples, now, zone)
            // Solo avisa cuando hay media de cinco noches con la que comparar: sin ella el aviso no dice nada.
            if (report != null && report.averagePctPerHour != null) {
                notify(ctx, report)
                prefs.lastDay = today
            }
        }
        MorningReportScheduler.schedule(ctx)
        return Result.success()
    }

    private fun fmt(v: Double): String = String.format(Locale.getDefault(), "%.1f", v)

    private fun notify(ctx: Context, r: NightReport) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, ctx.getString(R.string.morning_channel), NotificationManager.IMPORTANCE_DEFAULT),
        )
        val rate = fmt(r.pctPerHour)
        // Siempre hay media: el aviso no se manda sin ella.
        val avg = r.averagePctPerHour ?: return
        val text = ctx.getString(
            if (r.pctPerHour <= avg) R.string.morning_text_below else R.string.morning_text_above,
            rate,
            r.nightsCompared,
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
