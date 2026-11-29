package com.example.core.infrastructure.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.ActionCallback
import com.example.app.HabitApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MarkHabitDoneAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val habitId = parameters[habitIdKey] ?: return
        val app = context.applicationContext as HabitApplication
        
        // Fix: Ensure application is initialized before accessing repository
        try {
            app.ensureInitialized()
        } catch (_: Exception) {
            return
        }
        
        android.util.Log.d("HabitWidgetPerf", "[LOG] MarkHabitDoneAction started for habit $habitId. Timestamp: ${System.currentTimeMillis()}")
        
        // 0. Verify scheduling before DB write
        val habit = withContext(Dispatchers.IO) { app.repository.getHabitById(habitId) }
        if (habit != null) {
            val today = java.time.LocalDate.now()
            if (!habit.isScheduledOn(today)) {
                android.util.Log.w("HabitWidgetPerf", "[LOG] MarkHabitDoneAction: Attempted to mark done on non-active day for habit $habitId")
                return
            }
        } else {
            return
        }

        // 1. Direct DB write (awaited) & Instant Celebration
        val repository = HabitWidgetRepository(app.repository)
        var isFullCompletion = false
        withContext(Dispatchers.IO) {
            val completedBefore = app.repository.getCompletedDaysCount(habitId)
            repository.markHabitDoneToday(habitId)
            
            // Play applause sound instantly on home screen
            com.example.core.audio.SoundEffectsManager.playApplause(context.applicationContext)
            
            // Check full completion state
            val totalScheduled = habit.getScheduledDaysCount()
            val projectedEnd = habit.getProjectedEndDate()
            val isLastScheduledDay = projectedEnd != null && projectedEnd.isEqual(java.time.LocalDate.now())
            isFullCompletion = when (habit.durationType) {
                com.example.core.model.domain.HabitDurationType.OCCURRENCE -> {
                    val target = habit.targetOccurrenceCount ?: 1
                    (completedBefore + 1) >= target
                }
                com.example.core.model.domain.HabitDurationType.CALENDAR -> {
                    (totalScheduled > 0 && (completedBefore + 1) >= totalScheduled) || isLastScheduledDay
                }
            }

            // Stop active reminder sound if any
            app.reminderAudioRepository.stop()
            
            // Check for instant cycle completion if this was the last day
            com.example.core.domain.usecase.HabitStatusManager.checkHabitCompletion(
                app.applicationContext,
                app.repository,
                habitId
            )
        }
        android.util.Log.d("HabitWidgetPerf", "[LOG] MarkHabitDoneAction DB write completed. Timestamp: ${System.currentTimeMillis()}")

        // Launch transparent confetti overlay activity over home screen on full habit completion
        if (isFullCompletion) {
            try {
                val intent = android.content.Intent(context, com.example.core.ui.CelebrationActivity::class.java).apply {
                    flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_NO_ANIMATION
                    putExtra(com.example.core.ui.CelebrationActivity.EXTRA_HABIT_NAME, habit.name)
                }
                context.startActivity(intent)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        // 2. Direct widget update (Bypassing Glance locking mechanism)
        try {
            val widget: GlanceAppWidget = AllHabitsWidget()
            WidgetDirectUpdater.pushDirectUpdate(context, widget, glanceId)
            android.util.Log.d("HabitWidgetPerf", "[LOG] MarkHabitDoneAction direct update pushed. Timestamp: ${System.currentTimeMillis()}")
        } catch (e: Exception) {
            android.util.Log.e("HabitWidget", "Failed to push direct update in MarkHabitDoneAction", e)
        }

        // 3. Trigger full sync in background (reconciliation)
        HabitWidgetSyncUpdater.updateNow(context.applicationContext)
    }

    companion object {
        val habitIdKey = ActionParameters.Key<Int>("HABIT_ID")
    }
}
