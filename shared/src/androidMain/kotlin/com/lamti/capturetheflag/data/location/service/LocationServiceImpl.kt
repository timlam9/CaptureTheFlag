package com.lamti.capturetheflag.data.location.service

import android.Manifest
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.lamti.capturetheflag.domain.session.GameSession
import com.lamti.capturetheflag.platform.BackgroundGame
import com.lamti.capturetheflag.utils.SERVICE_LOCATION_LOGGER_TAG
import io.github.aakira.napier.Napier
import org.koin.android.ext.android.inject

/** Keeps the app alive with the player's location while a game is on. */
class LocationServiceImpl : Service() {

    private val notificationHelper: NotificationHelper by inject()
    private val gameSession: GameSession by inject()

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Android restarts a killed service without an intent. The app starts the game again when it opens.
        if (intent == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        startForeground(NotificationHelper.NOTIFICATION_ID, notificationHelper.getNotification())
        gameSession.start()
        return START_STICKY
    }

    override fun onDestroy() {
        gameSession.stop(isGameOver = false)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

class AndroidBackgroundGame(private val context: Context, private val gameSession: GameSession) : BackgroundGame {

    private var isGameOn = false

    override fun start() {
        isGameOn = true
        startService()
    }

    override fun stop(isGameOver: Boolean) {
        isGameOn = false
        gameSession.stop(isGameOver)
        context.stopService(Intent(context, LocationServiceImpl::class.java))
    }

    /** Android refuses to start it while the app is in the background, so it is tried again when the app opens. */
    fun onAppOpened() {
        if (isGameOn) startService()
    }

    private fun startService() {
        if (gameSession.isRunning || !context.hasPermission(Manifest.permission.ACCESS_FINE_LOCATION)) return
        try {
            ContextCompat.startForegroundService(context, Intent(context, LocationServiceImpl::class.java))
        } catch (e: IllegalStateException) {
            Napier.w("[$SERVICE_LOCATION_LOGGER_TAG] The game continues when the app opens: ${e.message}")
        }
    }
}
