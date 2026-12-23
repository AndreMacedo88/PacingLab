package app.pacinglab.core.data.repository

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

/**
 * Results kept by key and worked out once each, also when several ask for the same one at the same moment: when the
 * app starts, every card needs the same workouts, and decoding each of them once per card is most of the wait.
 * Whoever waits takes over when the one working is cancelled.
 */
internal class OncePerKey<K : Any, V : Any> {
    private val results = ConcurrentHashMap<K, V>()
    private val working = ConcurrentHashMap<K, Mutex>()

    suspend fun get(key: K, compute: suspend () -> V): V {
        results[key]?.let { return it }
        val result = working.computeIfAbsent(key) { Mutex() }.withLock {
            results[key] ?: compute().also { results[key] = it }
        }
        working.remove(key)
        return result
    }
}
