package com.foldnotes.app.data

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import com.foldnotes.app.MainActivity
import com.foldnotes.app.R
import com.foldnotes.app.model.Note

object Reminders {
    const val EXTRA_NOTE = "note"
    private const val CHANNEL = "reminders"

    private fun alarm(ctx: Context, id: String): PendingIntent = PendingIntent.getBroadcast(
        ctx, id.hashCode(), Intent(ctx, ReminderReceiver::class.java).setAction("com.foldnotes.app.REMIND").putExtra(EXTRA_NOTE, id),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun sync(ctx: Context, n: Note) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        if (n.reminder > System.currentTimeMillis() && n.trashed == 0L) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, n.reminder, alarm(ctx, n.id))
        else am.cancel(alarm(ctx, n.id))
    }

    fun show(ctx: Context, n: Note) {
        if (Build.VERSION.SDK_INT >= 33 && ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Pripomienky poznámok", NotificationManager.IMPORTANCE_HIGH))
        val open = PendingIntent.getActivity(
            ctx, n.id.hashCode(), Intent(ctx, MainActivity::class.java).setAction("com.foldnotes.app.OPEN").putExtra(EXTRA_NOTE, n.id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        nm.notify(
            n.id.hashCode(),
            NotificationCompat.Builder(ctx, CHANNEL).setSmallIcon(R.drawable.ic_note)
                .setContentTitle(if (n.locked) "Pripomienka" else n.title.ifBlank { "Poznámka" })
                .setContentText(if (n.locked) "Zamknutá poznámka" else n.preview.ifBlank { "Ťukni a otvor poznámku" })
                .setContentIntent(open).setAutoCancel(true).build(),
        )
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val repo = NotesRepository(ctx)
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            repo.loadAll().filter { it.reminder != 0L }.forEach { Reminders.sync(ctx, it) }
        } else {
            val id = intent.getStringExtra(Reminders.EXTRA_NOTE) ?: return
            repo.loadAll().firstOrNull { it.id == id && it.trashed == 0L }?.let { Reminders.show(ctx, it) }
        }
    }
}
