package com.kasirkupos.app.core.security

import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.ceil

@Singleton
class PinAttemptLimiter internal constructor(
    private val nowProvider: () -> Long,
) {
    @Inject
    constructor() : this(System::currentTimeMillis)

    private data class AttemptRecord(
        val failures: Int = 0,
        val lockedUntilMillis: Long = 0L,
    )

    private val records = ConcurrentHashMap<String, AttemptRecord>()

    /** Returns remaining cooldown seconds if locked, or 0 if attempt is allowed. */
    fun remainingCooldownSeconds(key: String): Long {
        val record = records[key] ?: return 0L
        val remainingMillis = record.lockedUntilMillis - nowProvider()
        if (remainingMillis <= 0L) return 0L
        return ceil(remainingMillis / 1000.0).toLong().coerceAtLeast(1L)
    }

    /** Records a failed attempt and applies progressive cooldown after threshold. */
    fun recordFailure(key: String): Long {
        val now = nowProvider()
        val updated = records.compute(key) { _, prev ->
            val currentFailures = if (prev != null && prev.lockedUntilMillis <= now) {
                prev.failures + 1
            } else {
                (prev?.failures ?: 0) + 1
            }
            val lockDurationMillis = when {
                currentFailures >= HARD_LOCK_THRESHOLD -> HARD_LOCK_MILLIS
                currentFailures >= SOFT_LOCK_THRESHOLD -> SOFT_LOCK_MILLIS
                else -> 0L
            }
            AttemptRecord(
                failures = currentFailures,
                lockedUntilMillis = if (lockDurationMillis > 0L) now + lockDurationMillis else 0L,
            )
        }
        val lockedUntil = updated?.lockedUntilMillis ?: 0L
        val remainingMillis = lockedUntil - now
        return if (remainingMillis > 0L) ceil(remainingMillis / 1000.0).toLong().coerceAtLeast(1L) else 0L
    }

    fun reset(key: String) {
        records.remove(key)
    }

    companion object {
        const val SOFT_LOCK_THRESHOLD = 5
        const val HARD_LOCK_THRESHOLD = 10
        private const val SOFT_LOCK_MILLIS = 30_000L
        private const val HARD_LOCK_MILLIS = 300_000L
    }
}
