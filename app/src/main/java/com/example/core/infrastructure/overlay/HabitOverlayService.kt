package com.example.core.infrastructure.overlay

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.app.HabitApplication
import com.example.R
import com.example.core.event.CelebrationBus
import com.example.core.event.CelebrationEvent
import com.example.core.infrastructure.notification.NotificationHelper
import com.example.core.infrastructure.overlay.composable.HabitOverlayContent
import com.example.core.ui.CelebrationOverlay
import kotlinx.coroutines.*
import java.time.LocalDate
import kotlin.math.abs

class HabitOverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private var overlayView: View? = null
    private var isOverlayAdded = false
    private var lifecycleOwner: ServiceLifecycleOwner? = null
    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        val habitId    = intent?.getIntExtra("HABIT_ID", -1) ?: -1
        val habitName  = intent?.getStringExtra("HABIT_NAME")  ?: applicationContext.getString(com.example.R.string.channel_habit_reminders)
        val habitColor = intent?.getStringExtra("HABIT_COLOR") ?: "#7C4DFF"
        val habitDesc  = intent?.getStringExtra("HABIT_DESC")  ?: ""

        android.util.Log.e("ReminderChain", "[HabitOverlayService] onStartCommand action: '$action' for '$habitName'")
        
        try {
            startForegroundWithNotification(habitName)
        } catch (e: Exception) {
            android.util.Log.e("ReminderChain", "[HabitOverlayService] CRITICAL: startForegroundWithNotification failed", e)
        }

        if (action == ACTION_SHOW_CELEBRATION) {
            showCelebrationOverlay(habitName)
        } else {
            serviceScope.launch {
                val app = applicationContext as HabitApplication
                try {
                    app.ensureInitialized()
                } catch (e: Exception) {
                    android.util.Log.e("HabitOverlay", "Initialization timed out, proceeding with risk", e)
                }
                showOverlay(habitId, habitName, habitColor, habitDesc)
            }
        }

        return START_NOT_STICKY
    }

    private fun startForegroundWithNotification(habitName: String) {
        NotificationHelper.createNotificationChannels(this)
        val notification = NotificationHelper.buildOverlayServiceNotification(this, habitName)

        try {
            startForeground(1001, notification)
        } catch (e: Exception) {
            android.util.Log.e("ReminderChain", "[HabitOverlayService] startForeground FAILED", e)
        }
    }

    private fun showCelebrationOverlay(habitName: String) {
        if (isOverlayAdded) dismissOverlayViewOnly()

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else
            @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )

        val activeLifecycleOwner = ServiceLifecycleOwner().apply {
            start()
            resume()
        }
        lifecycleOwner = activeLifecycleOwner

        val composeView = ComposeView(applicationContext).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setViewTreeLifecycleOwner(activeLifecycleOwner)
            setViewTreeViewModelStoreOwner(activeLifecycleOwner)
            setViewTreeSavedStateRegistryOwner(activeLifecycleOwner)
            setContent {
                com.example.core.ui.theme.HabitFlowTheme(darkTheme = true) {
                    LaunchedEffect(Unit) {
                        CelebrationBus.emit(CelebrationEvent.HabitCompleted(habitName))
                    }
                    CelebrationOverlay(modifier = Modifier.fillMaxSize()) {
                        // Floating celebration particles only
                    }
                }
            }
        }

        try {
            windowManager.addView(composeView, params)
            overlayView = composeView
            isOverlayAdded = true

            // Auto dismiss floating confetti after 2.8 seconds
            serviceScope.launch {
                delay(2800)
                dismissOverlay()
            }
        } catch (e: Exception) {
            Log.e("HabitOverlay", "Failed to add celebration overlay view", e)
            dismissOverlay()
        }
    }

    private fun showOverlay(
        habitId: Int,
        habitName: String,
        habitColor: String,
        habitDesc: String
    ) {
        if (isOverlayAdded) {
            dismissOverlayViewOnly()
        }

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else
            @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
            x = 0
            y = 0
        }

        val activeLifecycleOwner = ServiceLifecycleOwner().apply {
            start()
            resume()
        }
        lifecycleOwner = activeLifecycleOwner

        val app = applicationContext as HabitApplication
        val langCode = app.currentLanguageCode
        val localizedContext = com.example.core.util.LocaleDirectionHelper.getLocalizedContext(applicationContext, langCode)
        
        val quoteProvider = com.example.core.util.MotivationalQuoteProvider(localizedContext)
        val randomQuote = quoteProvider.getRandomQuote()

        val composeView = ComposeView(localizedContext).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setViewTreeLifecycleOwner(activeLifecycleOwner)
            setViewTreeViewModelStoreOwner(activeLifecycleOwner)
            setViewTreeSavedStateRegistryOwner(activeLifecycleOwner)
            setContent {
                val direction = if (com.example.core.util.LocaleDirectionHelper.isRtl(langCode)) {
                    androidx.compose.ui.unit.LayoutDirection.Rtl
                } else {
                    androidx.compose.ui.unit.LayoutDirection.Ltr
                }
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalLayoutDirection provides direction
                ) {
                    com.example.core.ui.theme.HabitFlowTheme(darkTheme = true) {
                        HabitOverlayContent(
                            habitName  = habitName,
                            habitColor = habitColor,
                            habitDesc  = habitDesc,
                            quote      = randomQuote,
                            onDone = {
                                app.reminderAudioRepository.stop()
                                com.example.core.audio.SoundEffectsManager.playApplause(applicationContext)
                                serviceScope.launch {
                                    val habit = app.repository.getHabitById(habitId)
                                    val completedBefore = app.repository.getCompletedDaysCount(habitId)
                                    val today = LocalDate.now().toString()
                                    app.repository.logHabitCompletion(
                                        habitId   = habitId,
                                        date      = today,
                                        completed = true
                                    )
                                    com.example.core.infrastructure.widget.HabitWidgetSyncUpdater.updateNowForced(applicationContext)
                                    OverlayQueueManager.getInstance(applicationContext).onOverlayDismissed()

                                    val isFull = if (habit != null) {
                                        val totalScheduled = habit.getScheduledDaysCount()
                                        val projectedEnd = habit.getProjectedEndDate()
                                        val isLastScheduledDay = projectedEnd != null && projectedEnd.isEqual(LocalDate.now())
                                        when (habit.durationType) {
                                            com.example.core.model.domain.HabitDurationType.OCCURRENCE -> {
                                                val target = habit.targetOccurrenceCount ?: 1
                                                (completedBefore + 1) >= target
                                            }
                                            com.example.core.model.domain.HabitDurationType.CALENDAR -> {
                                                (totalScheduled > 0 && (completedBefore + 1) >= totalScheduled) || isLastScheduledDay
                                            }
                                        }
                                    } else false

                                    if (isFull) {
                                        showCelebrationOverlay(habitName)
                                    } else {
                                        dismissOverlayViewOnly()
                                        stopSelf()
                                    }
                                }
                            },
                            onDismiss = {
                                app.reminderAudioRepository.stop()
                                dismissOverlay()
                            }
                        )
                    }
                }
            }
        }

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var isDragging = false

        composeView.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    isDragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (abs(dx) > 8 || abs(dy) > 8) isDragging = true
                    if (isDragging) {
                        params.x = initialX + dx
                        params.y = initialY + dy
                        try {
                            windowManager.updateViewLayout(composeView, params)
                        } catch (e: Exception) {
                            Log.e("HabitOverlay", "Failed to update overlay layout", e)
                        }
                    }
                    true
                }
                else -> false
            }
        }

        try {
            windowManager.addView(composeView, params)
            overlayView = composeView
            isOverlayAdded = true
        } catch (e: Exception) {
            Log.e("ReminderChain", "[HabitOverlayService] showOverlay: Failed to add overlay view", e)
            activeLifecycleOwner.stop()
            lifecycleOwner = null
            stopSelf()
        }
    }

    private fun dismissOverlayViewOnly() {
        if (!isOverlayAdded) return
        try {
            (overlayView as? ComposeView)?.disposeComposition()
            overlayView?.let { windowManager.removeView(it) }
        } catch (e: Exception) {
            Log.w("HabitOverlay", "[STATE] Error removing view from WindowManager", e)
        } finally {
            overlayView = null
            isOverlayAdded = false
            lifecycleOwner?.stop()
            lifecycleOwner = null
        }
    }

    private fun dismissOverlay() {
        dismissOverlayViewOnly()
        OverlayQueueManager.getInstance(applicationContext).onOverlayDismissed()
        stopSelf()
    }

    override fun onDestroy() {
        (applicationContext as? HabitApplication)?.reminderAudioRepository?.stop()
        dismissOverlay()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_SHOW_CELEBRATION = "com.example.action.SHOW_CELEBRATION"

        fun showCelebration(context: Context, habitName: String) {
            try {
                val intent = Intent(context, HabitOverlayService::class.java).apply {
                    action = ACTION_SHOW_CELEBRATION
                    putExtra("HABIT_NAME", habitName)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}

private class ServiceLifecycleOwner : LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val controller = SavedStateRegistryController.create(this)

    init {
        controller.performRestore(null)
    }

    fun start() {
        lifecycleRegistry.currentState = Lifecycle.State.STARTED
    }

    fun resume() {
        lifecycleRegistry.currentState = Lifecycle.State.RESUMED
    }

    fun stop() {
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        store.clear()
    }

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = controller.savedStateRegistry
}
