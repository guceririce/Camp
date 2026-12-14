package de.pr.camp

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

import android.Manifest
import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/** Benachrichtigungen für alle Aktionen: als Banner oben auf dem Bildschirm. */
object AppNotifier {
    // Neue ID, damit ein bestehender Kanal mit alter Wichtigkeit ersetzt wird
    private const val CHANNEL_ID = "camp_actions_high"
    private var nextId = 1
    var openLogOnStart by androidx.compose.runtime.mutableStateOf(false)

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val kanal = NotificationChannel(
                CHANNEL_ID,
                "Cockpit Aktionen",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Meldungen zu jeder Aktion, auch als Banner oben"
                enableVibration(true)
                setShowBadge(true)
            }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(kanal)
        }
    }

    fun requestPermissionIfNeeded(activity: Activity) {
        if (!hasPermission(activity)) {
            ActivityCompat.requestPermissions(
                activity,
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                101
            )
        }
    }

    fun hasPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED

    fun show(context: Context, title: String, text: String) {
        if (!hasPermission(context)) return
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_log", true)
        }
        val contentPending = PendingIntent.getActivity(
            context,
            nextId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val benachrichtigung = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentIntent(contentPending)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setShowWhen(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(nextId++, benachrichtigung)
        } catch (e: SecurityException) {
            // Erlaubnis wurde entzogen: die Aktion läuft trotzdem
        }
    }
}