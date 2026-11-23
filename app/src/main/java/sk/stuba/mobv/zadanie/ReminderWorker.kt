package sk.stuba.mobv.zadanie

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import sk.stuba.mobv.zadanie.data.ProfileRepository
import sk.stuba.mobv.zadanie.data.QuizRepository
import sk.stuba.mobv.zadanie.domain.Reminder
import sk.stuba.mobv.zadanie.domain.decideReminder
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/** Periodická kontrola používania aplikácie (externý trigger pre pripomienky). */
class ReminderWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params), KoinComponent {

    private val quizRepository: QuizRepository by inject()
    private val profileRepository: ProfileRepository by inject()

    override suspend fun doWork(): Result {
        val lastActivity = listOfNotNull(
            profileRepository.lastAppOpen(),
            quizRepository.lastPlayedAt()?.toEpochMilli()
        ).maxOrNull()?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate() }

        val now = LocalDateTime.now()
        when (decideReminder(now, lastActivity, quizRepository.currentStreak(), profileRepository.lastReminderDay())) {
            Reminder.DAILY_CHALLENGE -> notify(applicationContext, "🔥 Denná výzva", "Dnes si ešte nehral. Zahraj kvíz a udrž si 7-dňovú sériu!")
            Reminder.INACTIVITY -> notify(applicationContext, "🧠 Chýbaš nám", "Už dlho si nehral. Čakajú ťa nové otázky!")
            null -> return Result.success()
        }
        profileRepository.setLastReminderDay(now.toLocalDate())
        return Result.success()
    }

    companion object {
        fun schedule(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "reminders",
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<ReminderWorker>(3, TimeUnit.HOURS).build()
            )
        }
    }
}

private const val CHANNEL_ID = "quiz"

fun createNotificationChannel(context: Context) {
    context.getSystemService(NotificationManager::class.java)
        .createNotificationChannel(NotificationChannel(CHANNEL_ID, "Trivia Quiz", NotificationManager.IMPORTANCE_DEFAULT))
}

fun notify(context: Context, title: String, text: String) {
    if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
    val intent = PendingIntent.getActivity(
        context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
    )
    val notification = NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle(title)
        .setContentText(text)
        .setContentIntent(intent)
        .setAutoCancel(true)
        .build()
    NotificationManagerCompat.from(context).notify(title.hashCode(), notification)
}
