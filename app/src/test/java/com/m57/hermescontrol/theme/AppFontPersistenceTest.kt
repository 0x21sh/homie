package com.m57.hermescontrol.theme

import com.m57.hermescontrol.data.config.ServerStoreSerializer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class AppFontPersistenceTest {
    @Test
    fun `every font survives a store round trip`() =
        runBlocking {
            AppFont.entries.forEach { font ->
                val out = ByteArrayOutputStream()
                ServerStoreSerializer.writeTo(ServerStoreSerializer.defaultValue.copy(appFontId = font.id), out)
                val read = ServerStoreSerializer.readFrom(ByteArrayInputStream(out.toByteArray()))
                assertEquals(font, AppFont.fromId(read.appFontId))
            }
        }

    @Test
    fun `new install and store without a font start with sans serif`() =
        runBlocking {
            assertEquals(AppFont.SANS_SERIF, AppFont.fromId(ServerStoreSerializer.defaultValue.appFontId))
            val read = ServerStoreSerializer.readFrom(ByteArrayInputStream("""{"baseUrl":"http://x"}""".toByteArray()))
            assertEquals(AppFont.SANS_SERIF, AppFont.fromId(read.appFontId))
        }

    @Test
    fun `stored standard font stays inter`() =
        runBlocking {
            val json = """{"chatFontScale":1.1,"appFontId":"standard"}"""
            val read = ServerStoreSerializer.readFrom(ByteArrayInputStream(json.toByteArray()))
            assertEquals(AppFont.STANDARD, AppFont.fromId(read.appFontId))
            assertEquals(1.1f, read.chatFontScale)
        }
}
