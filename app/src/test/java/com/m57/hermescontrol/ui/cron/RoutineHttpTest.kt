package com.m57.hermescontrol.ui.cron

import com.m57.hermescontrol.data.model.CreateCronJobRequest
import com.m57.hermescontrol.data.model.UpdateCronJobRequest
import com.m57.hermescontrol.data.remote.HermesApiService
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class RoutineHttpTest {
    @Test
    fun `routine lifecycle uses the expected HTTP methods and minimal update`() {
        MockWebServer().use { server ->
            server.start()
            val api =
                Retrofit
                    .Builder()
                    .baseUrl(server.url("/"))
                    .addConverterFactory(Json.asConverterFactory("application/json".toMediaType()))
                    .build()
                    .create(HermesApiService::class.java)
            repeat(2) {
                server.enqueue(MockResponse().setBody("""{"id":"fixture","name":"Calendar"}"""))
            }
            repeat(4) { server.enqueue(MockResponse().setResponseCode(204)) }
            runBlocking {
                val schedule = checkNotNull(RoutineSchedule.EveryHours(5).toServerString())
                assertTrue(
                    api.createCronJob(CreateCronJobRequest("Calendar", schedule, "Read", "bot-chat")).isSuccessful,
                )
                assertTrue(
                    api
                        .updateCronJob(
                            "fixture",
                            UpdateCronJobRequest(
                                mapOf("prompt" to JsonPrimitive("Summarize")),
                            ),
                        ).isSuccessful,
                )
                assertTrue(api.pauseCronJob("fixture").isSuccessful)
                assertTrue(api.resumeCronJob("fixture").isSuccessful)
                assertTrue(api.triggerCronJob("fixture").isSuccessful)
                assertTrue(api.deleteCronJob("fixture").isSuccessful)
            }
            val create = server.takeRequest()
            assertEquals("POST /api/cron/jobs", "${create.method} ${create.path}")
            assertEquals(
                JsonPrimitive("every 5h"),
                Json.parseToJsonElement(create.body.readUtf8()).jsonObject["schedule"],
            )
            val update = server.takeRequest()
            assertEquals("PUT /api/cron/jobs/fixture", "${update.method} ${update.path}")
            assertEquals(
                Json.parseToJsonElement("""{"updates":{"prompt":"Summarize"}}"""),
                Json.parseToJsonElement(update.body.readUtf8()),
            )
            for (action in listOf("pause", "resume", "trigger")) {
                val request = server.takeRequest()
                assertEquals("POST /api/cron/jobs/fixture/$action", "${request.method} ${request.path}")
            }
            val delete = server.takeRequest()
            assertEquals("DELETE /api/cron/jobs/fixture", "${delete.method} ${delete.path}")
        }
    }
}
