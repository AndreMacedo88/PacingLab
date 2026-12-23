package app.pacinglab.core.data.repository

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class OncePerKeyTest {
    private val results = OncePerKey<String, Int>()

    @Test
    fun `several who ask at once share one calculation`() = runTest {
        var calculations = 0

        val all = (1..5).map {
            async {
                results.get("a") {
                    yield()
                    ++calculations
                }
            }
        }.awaitAll()

        assertThat(calculations).isEqualTo(1)
        assertThat(all).containsExactly(1, 1, 1, 1, 1)
        assertThat(results.get("a") { 7 }).isEqualTo(1)
        assertThat(results.get("b") { 7 }).isEqualTo(7)
    }

    @Test
    fun `when the one working is cancelled, the next takes over`() = runTest {
        val never = CompletableDeferred<Int>()
        val first = launch { results.get("a") { never.await() } }
        runCurrent()
        val second = async { results.get("a") { 2 } }
        runCurrent()

        first.cancelAndJoin()

        assertThat(second.await()).isEqualTo(2)
    }
}
