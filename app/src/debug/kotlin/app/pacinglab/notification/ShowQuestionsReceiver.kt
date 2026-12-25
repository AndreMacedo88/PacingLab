package app.pacinglab.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.pacinglab.core.analytics.recovery.NightlyMetric
import app.pacinglab.core.analytics.recovery.NightlyRange
import app.pacinglab.core.analytics.recovery.VitalSign
import app.pacinglab.core.analytics.recovery.Vitals
import app.pacinglab.core.data.di.ApplicationScope
import app.pacinglab.core.data.reminder.EffortQuestion
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Duration
import java.time.LocalDate

/** Posts the morning and gym questions and the illness notice with made-up details, for a look at them on a phone (debug builds only). */
class ShowQuestionsReceiver : BroadcastReceiver() {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Questions {
        fun notifier(): PlatformQuestionNotifier

        fun illness(): PlatformIllnessNotifier

        fun clock(): Clock

        @ApplicationScope
        fun scope(): CoroutineScope
    }

    override fun onReceive(context: Context, intent: Intent) {
        val questions = EntryPointAccessors.fromApplication(context, Questions::class.java)
        val now = questions.clock().instant()
        val pending = goAsync()
        questions.scope().launch {
            try {
                questions.notifier().askRested(LocalDate.now(questions.clock()))
                questions.notifier().askEffort(
                    EffortQuestion(
                        workoutIds = listOf("sample-gym"),
                        start = now.minus(Duration.ofMinutes(SAMPLE_MINUTES + 10)),
                        zoneOffset = null,
                        durationMillis = Duration.ofMinutes(SAMPLE_MINUTES).toMillis(),
                    ),
                )
                questions.illness().show(
                    Vitals(
                        LocalDate.now(questions.clock()),
                        listOf(
                            VitalSign(NightlyMetric.HRV, 34.0, NightlyRange(50.0, 65.0, nights = 30)),
                            VitalSign(NightlyMetric.BREATHING_RATE, 17.2, NightlyRange(13.5, 14.8, nights = 30)),
                        ),
                    ),
                )
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        const val SAMPLE_MINUTES = 52L
    }
}
