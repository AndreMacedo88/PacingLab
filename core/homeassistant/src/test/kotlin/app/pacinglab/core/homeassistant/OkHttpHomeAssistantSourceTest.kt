package app.pacinglab.core.homeassistant

import app.pacinglab.core.model.home.HomeAssistantAddressException
import app.pacinglab.core.model.home.HomeAssistantAuthException
import app.pacinglab.core.model.home.StatisticsPeriod
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.doesNotContain
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.Instant

/** What the athlete can mistype never reaches the network, and comes back as an exception the callers know. */
class OkHttpHomeAssistantSourceTest {
    private val source = OkHttpHomeAssistantSource()

    @Test
    fun `an address no server can have is refused as such by every call`() = runTest {
        for (address in listOf(
            "https://",
            "https://home assistant.example",
            "https://homeassistant.example:99999",
            "homeassistant.example",
        )) {
            assertFailure { source.server(address, "token") }.isInstanceOf<HomeAssistantAddressException>()
            assertFailure { source.sensors(address, "token") }.isInstanceOf<HomeAssistantAddressException>()
            assertFailure { source.sendWebhook(address, "webhook", "{}") }.isInstanceOf<HomeAssistantAddressException>()
            assertFailure {
                source.statistics(address, "token", listOf("sensor.a"), Instant.EPOCH, Instant.EPOCH, StatisticsPeriod.HOUR)
            }.isInstanceOf<HomeAssistantAddressException>()
        }
    }

    @Test
    fun `a token with characters no header can carry counts as refused and is not quoted`() = runTest {
        for (token in listOf("made-up\ntoken", "made-up-t\u00f8ken")) {
            val error = runCatching { source.server("https://homeassistant.example", token) }.exceptionOrNull()

            assertThat(error).isNotNull().isInstanceOf<HomeAssistantAuthException>()
            assertThat(error!!.message!!).doesNotContain("made-up")
        }
    }
}
