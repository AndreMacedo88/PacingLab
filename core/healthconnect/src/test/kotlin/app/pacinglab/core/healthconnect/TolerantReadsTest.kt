package app.pacinglab.core.healthconnect

import android.health.connect.datatypes.DataOrigin
import android.health.connect.datatypes.ExerciseSessionType
import android.health.connect.datatypes.Metadata
import android.health.connect.datatypes.units.Length
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.StepsRecord
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isSameInstanceAs
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import android.health.connect.datatypes.DistanceRecord as PlatformDistanceRecord
import android.health.connect.datatypes.ExerciseSessionRecord as PlatformExerciseSessionRecord
import android.health.connect.datatypes.StepsRecord as PlatformStepsRecord

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class TolerantReadsTest {
    private val t0 = Instant.parse("2026-10-08T17:34:00Z")
    private val refused = IllegalArgumentException("startTime must be before endTime.")

    @Test
    fun `a distance stamped at one instant is kept, spread over a millisecond`() {
        val records = convertTolerantly(
            listOf(distance("minute", t0, t0.plusSeconds(60), 180.0), distance("instant", t0.plusSeconds(60), t0.plusSeconds(60), 4.0)),
            refused,
        ).map { it as DistanceRecord }

        assertThat(records.map { it.metadata.id }).containsExactly("minute", "instant")
        val mended = records.last()
        assertThat(mended.startTime).isEqualTo(t0.plusSeconds(60))
        assertThat(mended.endTime).isEqualTo(t0.plusSeconds(60).plusMillis(1))
        assertThat(mended.distance.inMeters).isEqualTo(4.0)
        assertThat(mended.metadata.dataOrigin.packageName).isEqualTo(FITBIT)
    }

    @Test
    fun `a step count stamped at one instant is kept`() {
        val steps = PlatformStepsRecord.Builder(metadata("steps"), t0, t0, 12).build()

        val record = convertTolerantly(listOf(steps), refused).single() as StepsRecord

        assertThat(record.count).isEqualTo(12)
        assertThat(record.endTime).isEqualTo(t0.plusMillis(1))
    }

    @Test
    fun `records the client cannot represent otherwise are left out`() {
        val emptySession = PlatformExerciseSessionRecord.Builder(
            metadata("session"),
            t0,
            t0,
            ExerciseSessionType.EXERCISE_SESSION_TYPE_BIKING,
        )
            .build()
        val kept = distance("kept", t0, t0.plusSeconds(60), 200.0)

        val records = convertTolerantly(listOf(emptySession, kept), refused)

        assertThat(records.map { it.metadata.id }).containsExactly("kept")
    }

    @Test
    fun `the original error stands when every record converts`() {
        assertFailure { convertTolerantly(listOf(distance("fine", t0, t0.plusSeconds(60), 200.0)), refused) }
            .transform { it }
            .isSameInstanceAs(refused)
    }

    private fun distance(id: String, start: Instant, end: Instant, meters: Double) =
        PlatformDistanceRecord.Builder(metadata(id), start, end, Length.fromMeters(meters)).build()

    private fun metadata(id: String): Metadata =
        Metadata.Builder().setId(id).setDataOrigin(DataOrigin.Builder().setPackageName(FITBIT).build()).build()

    private companion object {
        const val FITBIT = "com.fitbit.FitbitMobile"
    }
}
