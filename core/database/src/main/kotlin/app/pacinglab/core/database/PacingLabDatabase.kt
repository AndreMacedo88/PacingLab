package app.pacinglab.core.database

import androidx.room3.AutoMigration
import androidx.room3.Database
import androidx.room3.RoomDatabase
import app.pacinglab.core.database.dao.DailyVitalsDao
import app.pacinglab.core.database.dao.EffortDao
import app.pacinglab.core.database.dao.ExcludedWorkoutDao
import app.pacinglab.core.database.dao.MeasurementDao
import app.pacinglab.core.database.dao.NightClimateDao
import app.pacinglab.core.database.dao.PhysiologyDao
import app.pacinglab.core.database.dao.RaceResultDao
import app.pacinglab.core.database.dao.ReactionTestDao
import app.pacinglab.core.database.dao.SessionWeatherDao
import app.pacinglab.core.database.dao.SleepDao
import app.pacinglab.core.database.dao.StillHeartRateDao
import app.pacinglab.core.database.dao.SyncStateDao
import app.pacinglab.core.database.dao.WellnessDao
import app.pacinglab.core.database.dao.WorkoutDao
import app.pacinglab.core.database.entity.DailyVitalsEntity
import app.pacinglab.core.database.entity.EffortEntity
import app.pacinglab.core.database.entity.ExcludedWorkoutEntity
import app.pacinglab.core.database.entity.MeasurementEntity
import app.pacinglab.core.database.entity.NightClimateEntity
import app.pacinglab.core.database.entity.PhysiologyEntity
import app.pacinglab.core.database.entity.RaceResultEntity
import app.pacinglab.core.database.entity.ReactionTestEntity
import app.pacinglab.core.database.entity.SessionWeatherEntity
import app.pacinglab.core.database.entity.SleepSessionEntity
import app.pacinglab.core.database.entity.StillHeartRateEntity
import app.pacinglab.core.database.entity.SyncStateEntity
import app.pacinglab.core.database.entity.WellnessEntity
import app.pacinglab.core.database.entity.WorkoutEntity
import app.pacinglab.core.database.entity.WorkoutStreamEntity
import kotlinx.coroutines.flow.MutableStateFlow

@Database(
    entities = [
        WorkoutEntity::class,
        WorkoutStreamEntity::class,
        MeasurementEntity::class,
        SleepSessionEntity::class,
        SyncStateEntity::class,
        PhysiologyEntity::class,
        WellnessEntity::class,
        EffortEntity::class,
        DailyVitalsEntity::class,
        SessionWeatherEntity::class,
        StillHeartRateEntity::class,
        NightClimateEntity::class,
        ReactionTestEntity::class,
        ExcludedWorkoutEntity::class,
        RaceResultEntity::class,
    ],
    version = 17,
    exportSchema = true,
    autoMigrations = [
        // 2: workouts.route_pending
        AutoMigration(from = 1, to = 2),
        // 3: workouts.recording_method
        AutoMigration(from = 2, to = 3),
        // 4: physiology
        AutoMigration(from = 3, to = 4),
        // 5: physiology.max_hr may be empty (estimated from workouts)
        AutoMigration(from = 4, to = 5),
        // 6: sleep_sessions.heart_rate
        AutoMigration(from = 5, to = 6),
        // 7: wellness (morning rating)
        AutoMigration(from = 6, to = 7),
        // 8: efforts (session RPE)
        AutoMigration(from = 7, to = 8),
        // 9: daily_vitals (Google Health API)
        AutoMigration(from = 8, to = 9),
        // 10: daily_vitals.vo2max and vo2max_variance, session_weather
        AutoMigration(from = 9, to = 10),
        // 11: daily_vitals.brief_awakenings
        AutoMigration(from = 10, to = 11),
        // 12: still_heart_rate (daytime strain)
        AutoMigration(from = 11, to = 12),
        // 13: night_climate (Home Assistant)
        AutoMigration(from = 12, to = 13),
        // 14: reaction_tests (alertness)
        AutoMigration(from = 13, to = 14),
        // 15: excluded_workouts (left out of fitness estimates)
        AutoMigration(from = 14, to = 15),
        // 16: daily_vitals.run_vo2max (Google Health), race_results (VDOT)
        AutoMigration(from = 15, to = 16),
        // 17: workouts.revision
        AutoMigration(from = 16, to = 17),
    ],
)
abstract class PacingLabDatabase : RoomDatabase() {
    abstract fun workoutDao(): WorkoutDao

    abstract fun measurementDao(): MeasurementDao

    abstract fun sleepDao(): SleepDao

    abstract fun syncStateDao(): SyncStateDao

    abstract fun physiologyDao(): PhysiologyDao

    abstract fun wellnessDao(): WellnessDao

    abstract fun effortDao(): EffortDao

    abstract fun dailyVitalsDao(): DailyVitalsDao

    abstract fun sessionWeatherDao(): SessionWeatherDao

    abstract fun stillHeartRateDao(): StillHeartRateDao

    abstract fun nightClimateDao(): NightClimateDao

    abstract fun reactionTestDao(): ReactionTestDao

    abstract fun excludedWorkoutDao(): ExcludedWorkoutDao

    abstract fun raceResultDao(): RaceResultDao

    /**
     * Goes up after every write to the tables nights are built from (sleep_sessions, measurements and daily_vitals).
     * The stores that write them count here, so that a shared result can say which writes it includes.
     */
    internal val nightWrites = MutableStateFlow(0L)

    companion object {
        const val FILE_NAME = "pacinglab.db"
    }
}
