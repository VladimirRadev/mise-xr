package com.vladimirradev.potlight.core

enum class TimerState { RUNNING, WARNING, PAUSED, DONE }

data class TimerView(
    val id: Int,
    val label: String,
    val remainingMs: Long,
    val totalMs: Long,
    val state: TimerState,
    /** Done and not yet silenced: the orb pulses and the alarm repeats. */
    val ringing: Boolean = false,
) {
    /** 1 when just started, 0 when done; the height of the liquid in the glass. */
    val progress: Float get() = (remainingMs.toFloat() / totalMs).coerceIn(0f, 1f)

    /** The last ten seconds: the liquid boils. */
    val boiling: Boolean get() = remainingMs in 1..BOIL_MS && state != TimerState.PAUSED

    private companion object {
        const val BOIL_MS = 10_000L
    }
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
    private class Timer(val label: String, val totalMs: Long, var deadline: Long, var pausedRemaining: Long?) {
        /** What a full glass stands for: added time raises it, so the liquid sinks at once. */
        var fullMs = totalMs
        var lastRing: Long? = null
        var silenced = false
    }

    private val timers = linkedMapOf<Int, Timer>()
    private var nextId = 1

    fun start(label: String, seconds: Int): Int {
        require(seconds > 0) { "timer must be positive" }
        timers[nextId] = Timer(label, seconds * 1000L, clock() + seconds * 1000L, null)
        return nextId++
    }

    fun remainingMs(id: Int): Long = get(id).let { it.pausedRemaining ?: (it.deadline - clock()) }

    fun state(id: Int): TimerState {
        val t = get(id)
        val left = remainingMs(id)
        return when {
            left <= 0 -> TimerState.DONE
            t.pausedRemaining != null -> TimerState.PAUSED
            // Capped at half the timer, so a short timer is not amber from its first second.
            left <= minOf(WARNING_MS, t.totalMs / 2) -> TimerState.WARNING
            else -> TimerState.RUNNING
        }
    }

    // The controls below ignore an id that is gone: an orb's buttons can fire once more after X removed its timer.
    fun pause(id: Int) {
        val t = timers[id] ?: return
        // Pausing a timer that already reached zero would hide it from poll() and silence the alarm.
        if (t.pausedRemaining == null && remainingMs(id) > 0) t.pausedRemaining = remainingMs(id)
    }

    fun resume(id: Int) {
        val t = timers[id] ?: return
        t.pausedRemaining?.let { t.deadline = clock() + it; t.pausedRemaining = null }
    }

    /** What a tap on the timer's orb does: silence it when done, otherwise toggle pause. */
    fun tap(id: Int) {
        if (id !in timers) return
        when (state(id)) {
            TimerState.DONE -> silence(id)
            TimerState.PAUSED -> resume(id)
            else -> pause(id)
        }
    }

    fun addTime(id: Int, seconds: Int) {
        require(seconds > 0) { "added time must be positive" }
        val t = timers[id] ?: return
        // A fired timer restarts from now, so "+1 min" on a ringing pot means one more minute.
        val base = if (remainingMs(id) <= 0) 0L else remainingMs(id)
        val left = base + seconds * 1000L
        if (t.pausedRemaining != null) t.pausedRemaining = left else t.deadline = clock() + left
        t.fullMs = maxOf(t.fullMs, left)
        t.lastRing = null
        t.silenced = false
    }

    /** Stops a ringing timer's alarm; it stays on the board as done. A timer that is still counting is not muted. */
    fun silence(id: Int) {
        if (id in timers && state(id) == TimerState.DONE) get(id).silenced = true
    }

    /** Runs a timer again from its full length; same id, so its orb stays where the cook put it. */
    fun restart(id: Int) {
        val t = timers[id] ?: return
        t.deadline = clock() + t.totalMs
        t.fullMs = t.totalMs
        t.pausedRemaining = null
        t.lastRing = null
        t.silenced = false
    }

    fun cancel(id: Int) {
        timers.remove(id)
    }

    /** Ids of timers that should ring now: just reached zero, or still unsilenced [RING_REPEAT_MS] after the last ring. */
    fun poll(): List<Int> {
        val now = clock()
        return timers.filter { (id, t) ->
            !t.silenced && t.pausedRemaining == null && remainingMs(id) <= 0 &&
                t.lastRing.let { it == null || now - it >= RING_REPEAT_MS }
        }.onEach { it.value.lastRing = now }.keys.toList()
    }

    /** In start order, so cards and orbs never swap places under the user's pointer. */
    fun timers(): List<TimerView> =
        timers.map { (id, t) ->
            val state = state(id)
            TimerView(id, t.label, remainingMs(id), t.fullMs, state, ringing = state == TimerState.DONE && !t.silenced)
        }

    private fun get(id: Int) = requireNotNull(timers[id]) { "no timer $id" }

    companion object {
        const val WARNING_MS = 60_000L
        const val RING_REPEAT_MS = 5_000L
    }
}
