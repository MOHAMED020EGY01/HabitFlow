package com.example.core.util

import com.example.core.event.CelebrationBus
import com.example.core.event.CelebrationEvent
import com.example.core.model.domain.Habit
import com.example.core.model.domain.HabitDurationType
import com.example.core.repository.HabitRepository
import java.time.LocalDate

object CelebrationHelper {
    /**
     * Determines whether checking in a habit completes a single task or completes the entire habit goal.
     * Triggers either [CelebrationEvent.HabitCompleted] (sound + confetti) or [CelebrationEvent.TaskCompleted] (sound).
     */
    fun triggerCelebrationOnCheckIn(habit: Habit, currentCompletedCount: Int) {
        val newCompletedCount = currentCompletedCount + 1
        val isFullCompletion = when (habit.durationType) {
            HabitDurationType.OCCURRENCE -> {
                val target = habit.targetOccurrenceCount ?: 1
                newCompletedCount >= target
            }
            HabitDurationType.CALENDAR -> {
                val totalScheduled = habit.getScheduledDaysCount()
                val projectedEnd = habit.getProjectedEndDate()
                val isLastScheduledDay = projectedEnd != null && projectedEnd.isEqual(LocalDate.now())
                (totalScheduled > 0 && newCompletedCount >= totalScheduled) || isLastScheduledDay
            }
        }

        if (isFullCompletion) {
            CelebrationBus.emit(CelebrationEvent.HabitCompleted(habit.name))
        } else {
            CelebrationBus.emit(CelebrationEvent.TaskCompleted)
        }
    }

    /**
     * Asynchronously loads habit details from repository and triggers celebration.
     * Safe to call from anywhere (Repository, Services, Widgets, ViewModels).
     */
    suspend fun triggerCelebrationForHabit(repository: HabitRepository, habitId: Int) {
        try {
            val habit = repository.getHabitById(habitId)
            if (habit != null) {
                val completedCount = repository.getCompletedDaysCount(habitId)
                val isFullCompletion = when (habit.durationType) {
                    HabitDurationType.OCCURRENCE -> {
                        val target = habit.targetOccurrenceCount ?: 1
                        completedCount >= target
                    }
                    HabitDurationType.CALENDAR -> {
                        val totalScheduled = habit.getScheduledDaysCount()
                        val projectedEnd = habit.getProjectedEndDate()
                        val isLastScheduledDay = projectedEnd != null && projectedEnd.isEqual(LocalDate.now())
                        (totalScheduled > 0 && completedCount >= totalScheduled) || isLastScheduledDay
                    }
                }

                if (isFullCompletion) {
                    CelebrationBus.emit(CelebrationEvent.HabitCompleted(habit.name))
                } else {
                    CelebrationBus.emit(CelebrationEvent.TaskCompleted)
                }
            } else {
                CelebrationBus.emit(CelebrationEvent.TaskCompleted)
            }
        } catch (e: Exception) {
            CelebrationBus.emit(CelebrationEvent.TaskCompleted)
        }
    }
}
