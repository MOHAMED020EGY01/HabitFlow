package com.example.core.event

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

sealed class CelebrationEvent {
    /** Triggered on completing a single task check-in (plays applause sound) */
    object TaskCompleted : CelebrationEvent()

    /** Triggered on completing the full habit/goal (plays applause sound + confetti particle burst) */
    data class HabitCompleted(val habitName: String) : CelebrationEvent()
}

object CelebrationBus {
    private val _events = MutableSharedFlow<CelebrationEvent>(
        replay = 0,
        extraBufferCapacity = 16
    )
    val events = _events.asSharedFlow()

    fun emit(event: CelebrationEvent) {
        _events.tryEmit(event)
    }
}
