package com.vladimirradev.mise.core

enum class TimerState { RUNNING, WARNING, PAUSED, DONE }

data class TimerView(val id: Int, val label: String, val remainingMs: Long, val state: TimerState)

/** Several kitchen timers at once. [clock] returns milliseconds; injected so tests control time. */
class TimerBoard(private val clock: () -> Long) {
    private class Timer(val label: String, var deadline: Long, var pausedRemaining: Long?, var fired: Boolean)

    private val timers = linkedMapOf<Int, Timer>()
    private var nextId = 1

    fun start(label: String, seconds: Int): Int {
        require(seconds > 0) { "timer must be positive" }
        timers[nextId] = Timer(label, clock() + seconds * 1000L, null, false)
        return nextId++
    }

    fun remainingMs(id: Int): Long = get(id).let { it.pausedRemaining ?: (it.deadline - clock()) }

    fun state(id: Int): TimerState {
        val t = get(id)
        val left = remainingMs(id)
        return when {
            left <= 0 -> TimerState.DONE
            t.pausedRemaining != null -> TimerState.PAUSED
            left <= WARNING_MS -> TimerState.WARNING
            else -> TimerState.RUNNING
        }
    }

    fun pause(id: Int) {
        val t = get(id)
        if (t.pausedRemaining == null) t.pausedRemaining = remainingMs(id)
    }

    fun resume(id: Int) {
        val t = get(id)
        t.pausedRemaining?.let { t.deadline = clock() + it; t.pausedRemaining = null }
    }

    fun addTime(id: Int, seconds: Int) {
        require(seconds > 0) { "added time must be positive" }
        val t = get(id)
        // A fired timer restarts from now, so "+1 min" on a ringing pot means one more minute.
        val base = if (remainingMs(id) <= 0) 0L else remainingMs(id)
        val left = base + seconds * 1000L
        if (t.pausedRemaining != null) t.pausedRemaining = left else t.deadline = clock() + left
        t.fired = false
    }

    fun cancel(id: Int) {
        timers.remove(id)
    }

    /** Ids of timers that reached zero since the last poll; each firing is reported once. */
    fun poll(): List<Int> = timers.filter { (id, t) -> !t.fired && t.pausedRemaining == null && remainingMs(id) <= 0 }
        .onEach { it.value.fired = true }.keys.toList()

    fun timers(): List<TimerView> =
        timers.map { (id, t) -> TimerView(id, t.label, remainingMs(id), state(id)) }.sortedBy { it.remainingMs }

    private fun get(id: Int) = requireNotNull(timers[id]) { "no timer $id" }

    companion object {
        const val WARNING_MS = 60_000L
    }
}
