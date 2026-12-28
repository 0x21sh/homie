package com.m57.hermescontrol.ui.cron

import com.m57.hermescontrol.data.model.CronJob
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime
import java.time.LocalTime

class RoutineScheduleTest {
    @Test
    fun `editable schedules round trip through the wire format`() {
        val time = LocalTime.of(9, 15)
        val cases =
            listOf(
                RoutineSchedule.Daily(time) to "15 9 * * *",
                RoutineSchedule.Weekdays(time) to "15 9 * * 1-5",
                RoutineSchedule.Weekly(0, time) to "15 9 * * 0",
                RoutineSchedule.EveryHours(5) to "every 5h",
                RoutineSchedule.Once(LocalDateTime.of(2028, 1, 25, 9, 15)) to "2028-01-25T09:15",
            )
        cases.forEach { (schedule, wire) ->
            assertEquals(wire, schedule.toServerString())
            assertEquals(schedule, RoutineSchedule.parse(wire))
        }
    }

    @Test
    fun `structured server response is read by kind rather than display text`() {
        val job =
            CronJob(
                id = "1",
                name = "Weekly",
                schedule = Json.parseToJsonElement("""{"kind":"cron","expr":"30 10 * * FRI","display":"Fridays"}"""),
            )
        assertEquals(RoutineSchedule.Weekly(5, LocalTime.of(10, 30)), RoutineSchedule.from(job))
    }

    @Test
    fun `unknown schedule is not rewritten`() {
        val expression = "0 9 1,15 * *"
        val schedule = RoutineSchedule.parse(expression)
        assertEquals(RoutineSchedule.Custom(expression), schedule)
        assertNull(schedule.toServerString())
    }
}
