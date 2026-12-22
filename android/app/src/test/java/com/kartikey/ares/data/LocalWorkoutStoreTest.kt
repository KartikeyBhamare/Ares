package com.kartikey.ares.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.LocalDate

class LocalWorkoutStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val date = LocalDate.of(2026, 12, 17)

    // Unconfined runs each read and write straight away, which keeps the test simple.
    private fun store() = LocalWorkoutStore(folder.root.resolve("workouts.json"), CoroutineScope(Dispatchers.Unconfined), Dispatchers.Unconfined)

    @Test
    fun `saved sets survive a restart`() = runBlocking {
        val first = store()
        first.save(date, "Band Row", 1, SetEntry(reps = 12, band = Band.RED))
        first.save(date, "Plank", 2, SetEntry(seconds = 25))
        first.save(date, "Band Row", 2, SetEntry())
        first.save(date, "Band Row", 2, null)

        val reopened = store().log.first()
        assertEquals(SetEntry(reps = 12, band = Band.RED), reopened.entry(date, "Band Row", 1))
        assertEquals(SetEntry(seconds = 25), reopened.entry(date, "Plank", 2))
        assertEquals(2, reopened.setCount())
    }

    @Test
    fun `import merges and reports the set count`() = runBlocking {
        val s = store()
        s.save(date, "Band Row", 1, SetEntry(reps = 10, band = Band.GREEN))
        val incoming = emptyMap<String, DayLog>().with(date, "Band Row", 1, SetEntry()).with(date.minusDays(1), "Band Squat", 1, SetEntry())
        assertEquals(2, s.import(incoming))
        val log = s.log.first()
        assertEquals(SetEntry(reps = 10, band = Band.GREEN), log.entry(date, "Band Row", 1))
        assertTrue(log.isDone(date.minusDays(1), "Band Squat", 1))
    }

    @Test
    fun `a damaged file starts empty instead of crashing`() = runBlocking {
        folder.root.resolve("workouts.json").writeText("{not json")
        assertTrue(store().log.first().isEmpty())
    }

    @Test
    fun `the file format round-trips, names with dots and slashes included`() {
        val log = emptyMap<String, DayLog>()
            .with(date, "Band Chest Press / Push-ups", 3, SetEntry(reps = 11, band = Band.BLACK))
            .with(date, "Odd.Name", 1, SetEntry(seconds = 30))
        assertEquals(log, LogJson.parse(LogJson.format(log)))
    }
}
