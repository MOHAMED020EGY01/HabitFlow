package com.example.core.audio

import com.example.core.event.CelebrationBus
import com.example.core.event.CelebrationEvent
import com.example.core.model.domain.Habit
import com.example.core.model.domain.HabitDurationType
import com.example.core.util.CelebrationHelper
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CelebrationLogicTest {

    @Test
    fun `single check-in triggers TaskCompleted event`() = runTest(UnconfinedTestDispatcher()) {
        val habit = Habit(
            id = 1,
            name = "Read Books",
            description = "Daily reading",
            durationDays = 30,
            durationType = HabitDurationType.OCCURRENCE,
            targetOccurrenceCount = 10,
            colorHex = "#FF0000",
            isActive = true,
            reminderTimes = emptyList(),
            createdAt = System.currentTimeMillis(),
            startedAt = System.currentTimeMillis()
        )

        val events = mutableListOf<CelebrationEvent>()
        val job = backgroundScope.launch {
            CelebrationBus.events.toList(events)
        }

        CelebrationHelper.triggerCelebrationOnCheckIn(habit, currentCompletedCount = 2)

        assertTrue("Should have emitted event", events.isNotEmpty())
        assertTrue("Event should be TaskCompleted", events.last() is CelebrationEvent.TaskCompleted)
        job.cancel()
    }

    @Test
    fun `final target check-in triggers HabitCompleted event`() = runTest(UnconfinedTestDispatcher()) {
        val habit = Habit(
            id = 2,
            name = "Workout Goal",
            description = "Fitness",
            durationDays = 30,
            durationType = HabitDurationType.OCCURRENCE,
            targetOccurrenceCount = 5,
            colorHex = "#00FF00",
            isActive = true,
            reminderTimes = emptyList(),
            createdAt = System.currentTimeMillis(),
            startedAt = System.currentTimeMillis()
        )

        val events = mutableListOf<CelebrationEvent>()
        val job = backgroundScope.launch {
            CelebrationBus.events.toList(events)
        }

        CelebrationHelper.triggerCelebrationOnCheckIn(habit, currentCompletedCount = 4)

        assertTrue("Should have emitted event", events.isNotEmpty())
        assertTrue("Event should be HabitCompleted", events.last() is CelebrationEvent.HabitCompleted)
        val habitCompleted = events.last() as CelebrationEvent.HabitCompleted
        assertEquals("Workout Goal", habitCompleted.habitName)
        job.cancel()
    }
}
