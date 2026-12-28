package com.openword.app.core.util

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Coroutine debouncer for search inputs and rapid user actions (SDPRG 01.10). */
class Debouncer(
    private val delayMs: Long = 350L,
    private val scope: CoroutineScope,
) {
    private var job: Job? = null

    fun submit(action: suspend () -> Unit) {
        job?.cancel()
        job = scope.launch {
            delay(delayMs)
            action()
        }
    }

    fun cancel() {
        job?.cancel()
        job = null
    }
}

/** Simple time-window throttler for click/scroll guards (SDPRG 01.10). */
class Throttler(
    private val windowMs: Long = 500L,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private var lastRunAt: Long = Long.MIN_VALUE / 2

    fun tryRun(action: () -> Unit): Boolean {
        val now = clock()
        if (now - lastRunAt < windowMs) return false
        lastRunAt = now
        action()
        return true
    }
}
