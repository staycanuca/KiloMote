package com.kilomote.desktop.net

class KeyFailGate {
    @Volatile private var failedAt = 0L

    fun <T> run(queuedAt: Long, isFailure: (T) -> Boolean, block: () -> T): T? {
        if (queuedAt < failedAt) return null
        val result = block()
        if (isFailure(result)) failedAt = System.currentTimeMillis()
        return result
    }

    fun reset() { failedAt = 0L }
}
