package app.pacinglab.core.analytics.performance

import assertk.assertThat
import assertk.assertions.isCloseTo
import assertk.assertions.isNull
import org.junit.jupiter.api.Test

class DanielsGilbertTest {
    @Test
    fun `a race gives the VDOT of Daniels' tables`() {
        // Daniels' tables: 5 km in 19:57 is VDOT 50, in 20:39 VDOT 48.
        assertThat(DanielsGilbert.vdot(5_000.0, 19 * 60 + 57.0)!!).isCloseTo(50.0, 0.1)
        assertThat(DanielsGilbert.vdot(5_000.0, 20 * 60 + 39.0)!!).isCloseTo(48.0, 0.1)
    }

    @Test
    fun `VDOT of a predicted time gives back the value it came from`() {
        val seconds = RacePredictions.secondsFromVo2Max(53.3, 10_000.0)!!

        assertThat(DanielsGilbert.vdot(10_000.0, seconds)!!).isCloseTo(53.3, 1e-6)
    }

    @Test
    fun `distances outside the tables give nothing`() {
        assertThat(DanielsGilbert.vdot(800.0, 120.0)).isNull()
        assertThat(DanielsGilbert.vdot(50_000.0, 4 * 3600.0)).isNull()
    }

    @Test
    fun `speed and cost are inverses`() {
        assertThat(DanielsGilbert.cost(DanielsGilbert.speedAt(45.0))).isCloseTo(45.0, 1e-9)
    }

    @Test
    fun `heart rate at the regression's top stands for all of VO2max`() {
        assertThat(DanielsGilbert.shareAtHeartRate(1.00466)).isCloseTo(1.0, 1e-12)
        assertThat(DanielsGilbert.shareAtHeartRate(0.85)).isCloseTo(0.7985, 1e-4)
    }
}
