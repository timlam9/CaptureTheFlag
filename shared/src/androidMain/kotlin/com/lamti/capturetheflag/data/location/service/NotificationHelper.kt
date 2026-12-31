package com.lamti.capturetheflag.data.location.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import com.lamti.capturetheflag.platform.Notifier
import com.lamti.capturetheflag.platform.Sound
import com.lamti.capturetheflag.platform.uri
import com.lamti.capturetheflag.shared.R

@SuppressLint("UnspecifiedImmutableFlag")
class NotificationHelper(private val context: Context) : Notifier {

    private val notificationBuilder: NotificationCompat.Builder by lazy {
        NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle(context.applicationInfo.loadLabel(context.packageManager))
            .setSound(null)
            .setContentIntent(contentIntent)
            .setSmallIcon(R.drawable.ic_flag)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
    }

    private val notificationManager by lazy {
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    }

    private val contentIntent by lazy {
        val flag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
            PendingIntent.FLAG_MUTABLE
        else
            PendingIntent.FLAG_UPDATE_CURRENT

        PendingIntent.getActivity(
            context,
            0,
            context.packageManager.getLaunchIntentForPackage(context.packageName),
            flag
        )
    }

    fun getNotification(): Notification {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notificationManager.createNotificationChannel(createChannel())
        }

        return notificationBuilder.build()
    }

    @SuppressLint("UnspecifiedImmutableFlag", "MissingPermission")
    override fun notify(title: String, content: String, sound: Sound) {
        val soundUri = sound.uri(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notificationManager.createNotificationChannel(createHighPriorityChannel(sound, soundUri))
        }

        val flag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
            PendingIntent.FLAG_MUTABLE
        else
            PendingIntent.FLAG_UPDATE_CURRENT

        val fullScreenPendingIntent = PendingIntent.getActivity(
            context,
            0,
            context.packageManager.getLaunchIntentForPackage(context.packageName),
            flag
        )

        val notificationBuilder =
            NotificationCompat.Builder(context, highChannelID(sound))
                .setSmallIcon(R.drawable.ic_flag)
                .setContentTitle(title)
                .setContentText(content)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setSound(soundUri)
                .setFullScreenIntent(fullScreenPendingIntent, true)

        notificationManager.notify(HIGH_NOTIFICATION_ID, notificationBuilder.build())
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun createChannel() =
        NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = CHANNEL_DESCRIPTION
            setSound(null, null)
        }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun createHighPriorityChannel(sound: Sound, soundUri: Uri) =
        NotificationChannel(
            highChannelID(sound),
            "$HIGH_CHANNEL_NAME: ${sound.name}",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = HIGH_CHANNEL_DESCRIPTION
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            enableVibration(true)
            vibrationPattern = longArrayOf(100, 200, 300, 400, 500, 400, 300, 200, 400)

            val soundAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .build()
            setSound(soundUri, soundAttributes)
        }

    // A channel keeps the sound it was created with, so every sound has its own.
    private fun highChannelID(sound: Sound) = "$HIGH_CHANNEL_ID.${sound.file}"

    companion object {

        const val NOTIFICATION_ID = 2022
        private const val CHANNEL_ID = "com.capturetheflag.location"
        private const val CHANNEL_NAME = "Capture the flag channel"
        private const val CHANNEL_DESCRIPTION = "This is the CTF - Capture the flag channel"

        private const val HIGH_NOTIFICATION_ID = 2023
        private const val HIGH_CHANNEL_ID = "com.capturetheflag.high"
        private const val HIGH_CHANNEL_NAME = "Capture the flag high priority channel"
        private const val HIGH_CHANNEL_DESCRIPTION = "This is the high priority CTF - Capture the flag channel"
    }

}
