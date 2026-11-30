package id.xiaosystems.kostmanage.data.local

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Global serialization gate separating business writes and full database restores.
 * Restore acquires exclusive access so concurrent writes cannot interleave.
 */
class WriteGate {
    private val mutex = Mutex()

    suspend fun <T> withBusinessWrite(block: suspend () -> T): T {
        return mutex.withLock {
            block()
        }
    }

    suspend fun <T> withRestoreLock(block: suspend () -> T): T {
        return mutex.withLock {
            block()
        }
    }
}
