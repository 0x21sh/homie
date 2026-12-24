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
    fun `store written before the font setting defaults to the standard pair`() =
        runBlocking {
            val read = ServerStoreSerializer.readFrom(ByteArrayInputStream("""{"baseUrl":"http://x"}""".toByteArray()))
            assertEquals(AppFont.STANDARD, AppFont.fromId(read.appFontId))
        }
}
