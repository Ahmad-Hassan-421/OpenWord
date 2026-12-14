package com.openword.backend.security

import java.util.concurrent.ConcurrentHashMap

class SlidingWindowRateLimiter {
    private val buckets = ConcurrentHashMap<String, ArrayDeque<Long>>()

    fun allow(key: String, maxRequests: Int, windowMillis: Long): Boolean {
        val now = System.currentTimeMillis()
        val cutoff = now - windowMillis
        val queue = buckets.computeIfAbsent(key) { ArrayDeque() }
        synchronized(queue) {
            while (queue.isNotEmpty() && queue.first() < cutoff) {
                queue.removeFirst()
            }
            if (queue.size >= maxRequests) {
                return false
            }
            queue.addLast(now)
            return true
        }
    }
}
