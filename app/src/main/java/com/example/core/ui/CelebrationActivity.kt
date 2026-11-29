package com.example.core.ui

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.example.core.audio.SoundEffectsManager
import kotlinx.coroutines.delay

class CelebrationActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)

        window.setBackgroundDrawableResource(android.R.color.transparent)
        window.setLayout(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT
        )
        @Suppress("DEPRECATION")
        window.addFlags(
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
            WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
        )

        val habitName = intent?.getStringExtra(EXTRA_HABIT_NAME) ?: "Habit"

        setContent {
            LaunchedEffect(Unit) {
                SoundEffectsManager.playApplause(applicationContext)
                
                // Auto finish activity after confetti animation completes (2.8 seconds)
                delay(2800)
                finish()
                @Suppress("DEPRECATION")
                overridePendingTransition(0, 0)
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Transparent)
            ) {
                CelebrationOverlay(
                    modifier = Modifier.fillMaxSize(),
                    autoStart = true,
                    habitName = habitName
                ) {
                    // Transparent overlay displaying confetti particles
                }
            }
        }
    }

    override fun finish() {
        super.finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    companion object {
        const val EXTRA_HABIT_NAME = "extra_habit_name"
    }
}
