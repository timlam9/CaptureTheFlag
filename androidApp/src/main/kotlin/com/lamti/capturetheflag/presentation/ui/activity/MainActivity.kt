package com.lamti.capturetheflag.presentation.ui.activity

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.lamti.capturetheflag.App
import com.lamti.capturetheflag.data.authentication.AndroidSocialLogin
import com.lamti.capturetheflag.data.location.service.AndroidBackgroundGame
import com.lamti.capturetheflag.domain.GameEngine
import com.lamti.capturetheflag.domain.player.Player
import com.lamti.capturetheflag.domain.session.GeofenceEvents
import com.lamti.capturetheflag.presentation.arcore.helpers.FullScreenHelper
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

class MainActivity : AppCompatActivity() {

    private val gameEngine: GameEngine by inject()
    private val geofenceEvents: GeofenceEvents by inject()
    private val backgroundGame: AndroidBackgroundGame by inject()
    private val socialLogin: AndroidSocialLogin by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        socialLogin.activity = this
        setContent { App() }

        // A flag that the player reaches with the phone locked turns the screen on.
        lifecycleScope.launch {
            geofenceEvents.enteredGeofenceID.collect { if (it.isNotEmpty()) showWhenLockedAndTurnScreenOn() }
        }
    }

    override fun onStart() {
        super.onStart()
        backgroundGame.onAppOpened()
    }

    override fun onDestroy() {
        if (isFinishing && gameEngine.player.value.status != Player.Status.Playing) backgroundGame.stop(isGameOver = false)
        if (socialLogin.activity === this) socialLogin.activity = null
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        FullScreenHelper.setFullScreenOnWindowFocusChanged(this, hasFocus)
    }

    private fun showWhenLockedAndTurnScreenOn() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
    }
}
