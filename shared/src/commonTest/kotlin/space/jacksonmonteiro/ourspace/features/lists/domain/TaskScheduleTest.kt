package space.jacksonmonteiro.ourspace.features.lists.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertNull

/** Verifica a recorrência em dias de calendário, sem dependência do relógio. */
class TaskScheduleTest {
    @Test
    fun recurringTaskStaysCompletedUntilTheNextDueDate() {
        val task = SpaceTask(
            id = "weekly", title = "Lavar roupa", categoryId = null, recurrence = "weekly",
            occurrenceId = "next", dueDate = "2026-12-07", revision = 2,
            completedOccurrenceId = "previous",
        )

        assertEquals(true, task.isCompletedOn("2026-12-06"))
        assertEquals(false, task.isCompletedOn("2026-12-07"))
        assertEquals(false, task.isCompletedOn("2026-12-08"))
    }

    @Test
    fun recurringTaskWithoutCompletionRemainsPendingEvenWhenScheduledAhead() {
        val task = SpaceTask(
            id = "monthly", title = "Limpar geladeira", categoryId = null, recurrence = "every30Days",
            occurrenceId = "first", dueDate = "2026-12-30", revision = 1,
            completedOccurrenceId = null,
        )

        assertEquals(false, task.isCompletedOn("2026-11-30"))
    }

    @Test
    fun restoredRecurringOccurrenceIsPendingAndCanBeCompletedAgain() {
        val completed = SpaceTask(
            id = "weekly", title = "Lavar roupa", categoryId = null, recurrence = "weekly",
            occurrenceId = "next", dueDate = "2026-12-07", revision = 2,
            completedOccurrenceId = "previous",
        )
        val restored = completed.copy(
            occurrenceId = completed.completedOccurrenceId,
            dueDate = "2026-11-30",
            completedOccurrenceId = null,
        )

        assertEquals(true, completed.isCompletedOn("2026-12-01"))
        assertEquals(false, restored.isCompletedOn("2026-12-01"))
        assertEquals("2026-11-30", restored.dueDate)
    }

    @Test
    fun restoredOneTimeOccurrenceIsPendingAgain() {
        val completed = SpaceTask(
            id = "once", title = "Comprar lâmpada", categoryId = null, recurrence = "once",
            occurrenceId = null, dueDate = null, revision = 2,
            completedOccurrenceId = "only-occurrence",
        )
        val restored = completed.copy(occurrenceId = completed.completedOccurrenceId, completedOccurrenceId = null)

        assertEquals(true, completed.isCompletedOn("2026-12-01"))
        assertEquals(false, restored.isCompletedOn("2026-12-01"))
    }

    @Test
    fun completedOneTimeTaskStaysCompleted() {
        val task = SpaceTask(
            id = "once", title = "Comprar lâmpada", categoryId = null, recurrence = "once",
            occurrenceId = null, dueDate = "2026-12-07", revision = 2,
            completedOccurrenceId = "only-occurrence",
        )

        assertEquals(true, task.isCompletedOn("2026-12-07"))
    }

    @Test
    fun weeklySkipsOverdueOccurrencesAcrossYear() {
        val schedule = TaskSchedule(Recurrence.Weekly, "2026-12-21")
        assertEquals(1, schedule.weekday)
        assertEquals("2027-01-04", schedule.nextAfter("2026-12-31"))
        assertEquals("2027-01-11", schedule.nextAfter("2027-01-04"))
        assertEquals("2026-12-28", schedule.lastOnOrBefore("2026-12-31"))
    }

    @Test
    fun thirtyDaysUsesOriginalAnchorAcrossLeapMonth() {
        val schedule = TaskSchedule(Recurrence.Every30Days, "2028-01-31")
        assertEquals("2028-03-01", schedule.nextAfter("2028-02-29"))
        assertEquals("2028-03-31", schedule.nextAfter("2028-03-01"))
    }

    @Test
    fun onceNeverSchedulesAgain() {
        assertNull(TaskSchedule(Recurrence.Once, null).nextAfter("2026-11-30"))
        assertNull(TaskSchedule(Recurrence.Once, "2026-11-30").nextAfter("2026-11-30"))
        assertNull(TaskSchedule(Recurrence.Once, "2026-11-30").lastOnOrBefore("2026-11-30"))
    }

    @Test
    fun invalidDateOrMissingRecurringAnchorIsRejected() {
        assertFails { TaskSchedule(Recurrence.Weekly, null) }
        assertFails { TaskSchedule(Recurrence.Once, "2026-02-29") }
    }

    @Test
    fun extendedIntervalsRemainAnchoredAcrossYearsAndLateCompletion() {
        val sixty = TaskSchedule(Recurrence.Every60Days, "2026-12-31")
        assertEquals("2027-03-01", sixty.nextAfter("2027-02-28"))
        assertEquals("2027-04-30", sixty.nextAfter("2027-03-15"))
        assertEquals("2027-03-01", sixty.lastOnOrBefore("2027-03-15"))
        assertEquals("2027-01-01", TaskSchedule(Recurrence.Custom, "2026-12-31", 1).nextAfter("2026-12-31"))
        assertEquals("2028-02-29", TaskSchedule(Recurrence.Custom, "2027-03-01", 365).nextAfter("2027-03-01"))
    }

    @Test
    fun customIntervalRequiresBoundsAndFirstDueDate() {
        listOf(null, 0, -1, 366).forEach {
            assertFails { TaskSchedule(Recurrence.Custom, "2026-12-31", it) }
        }
        assertFails { TaskSchedule(Recurrence.Custom, null, 45) }
        assertFails { TaskSchedule(Recurrence.Every60Days, null) }
        assertFails { TaskSchedule(Recurrence.Weekly, "2026-12-31", 45) }
    }

    @Test
    fun customRecurrenceReturnsToPendingOnDueDate() {
        val task = SpaceTask("custom", "Revisar", null, "custom", "next", "2027-01-02", 2, "previous", 45)
        assertEquals(true, task.isCompletedOn("2027-01-01"))
        assertEquals(false, task.isCompletedOn("2027-01-02"))
        assertEquals(false, task.copy(dueDate = "2026-11-18", completedOccurrenceId = null).isCompletedOn("2027-01-01"))
    }
}
