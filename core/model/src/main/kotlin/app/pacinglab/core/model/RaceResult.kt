package app.pacinglab.core.model

import java.time.LocalDate

/** A race or all-out time trial the athlete entered: [meters] run in [seconds] on [date]. */
data class RaceResult(val date: LocalDate, val meters: Double, val seconds: Double)
