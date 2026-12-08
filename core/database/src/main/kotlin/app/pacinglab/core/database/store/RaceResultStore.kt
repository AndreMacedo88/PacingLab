package app.pacinglab.core.database.store

import app.pacinglab.core.database.PacingLabDatabase
import app.pacinglab.core.database.entity.RaceResultEntity
import app.pacinglab.core.model.RaceResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** Persists the races and time trials the athlete entered; a second result over the same distance on a day replaces the first. */
@Singleton
class RaceResultStore @Inject constructor(database: PacingLabDatabase) {
    private val dao = database.raceResultDao()

    fun observe(): Flow<List<RaceResult>> = dao.observeAll().map { rows ->
        rows.map { RaceResult(LocalDate.ofEpochDay(it.epochDay), it.meters, it.seconds) }
    }

    suspend fun save(results: Collection<RaceResult>) {
        if (results.isNotEmpty()) dao.upsert(results.map { RaceResultEntity(it.date.toEpochDay(), it.meters, it.seconds) })
    }

    suspend fun delete(date: LocalDate, meters: Double) = dao.delete(date.toEpochDay(), meters)
}
