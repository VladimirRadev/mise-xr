package com.vladimirradev.mise.core

enum class TimerState { RUNNING, WARNING, PAUSED, DONE }

data class TimerView(val id: Int, val label: String, val remainingMs: Long, val totalMs: Long, val state: TimerState) {
    /** 1 when just started, 0 when done; drives the orb size. */
    val progress: Float get() = (remainingMs.toFloat() / totalMs).coerceIn(0f, 1f)
}

/** Kitchen clock text: rounds up to whole seconds, "1:02:05" past an hour, "+0:30" when overdue. */
fun clockText(ms: Long): String {
    val overdue = ms < 0
    val s = if (overdue) -ms / 1000 else (ms + 999) / 1000
    val body = if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
    return if (overdue) "+$body" else body
}

/** Several kitchen timers at once. [clock] returns milliseconds; injected so tests control time. */
class TimerBoard(private val clock: () -> Long) {
    private class Timer(val label: String, val totalMs: Long, var deadline: Long, var pausedRemaining: Long?, var fired: Boolean)

    private val timers = linkedMapOf<Int, Timer>()
    private var nextId = 1

    fun start(label: String, seconds: Int): Int {
        require(seconds > 0) { "timer must be positive" }
        timers[nextId] = Timer(label, seconds * 1000L, clock() + seconds * 1000L, null, false)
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
        // Pausing a timer that already reached zero would hide it from poll() and silence the alarm.
        if (t.pausedRemaining == null && remainingMs(id) > 0) t.pausedRemaining = remainingMs(id)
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

    /** In start order, so cards and orbs never swap places under the user's pointer. */
    fun timers(): List<TimerView> =
        timers.map { (id, t) -> TimerView(id, t.label, remainingMs(id), t.totalMs, state(id)) }

    private fun get(id: Int) = requireNotNull(timers[id]) { "no timer $id" }

    companion object {
        const val WARNING_MS = 60_000L
    }
}
