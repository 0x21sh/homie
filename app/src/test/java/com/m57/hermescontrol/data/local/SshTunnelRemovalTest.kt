package com.m57.hermescontrol.data.local

import android.content.SharedPreferences
import com.m57.hermescontrol.data.config.ConnectionProfile
import com.m57.hermescontrol.data.config.ServerStore
import com.m57.hermescontrol.data.config.ServerStoreState
import com.m57.hermescontrol.data.config.isRetiredTunnelUrl
import com.m57.hermescontrol.data.config.markSshTunnelRemoved
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class SshTunnelRemovalTest {
    private val state =
        ServerStoreState(
            connectionProfiles =
                listOf(
                    ConnectionProfile(id = "tunnel", name = "Box", baseUrl = "http://127.0.0.1:9119/"),
                    ConnectionProfile(id = "direct", name = "Cloud", baseUrl = "https://hermes.example.com/"),
                ),
            selectedProfileId = "tunnel",
        )

    private val marked = slot<(ServerStoreState) -> ServerStoreState>()
    private val editor = mockk<SharedPreferences.Editor>(relaxed = true)

    private fun preferences(stored: String?) =
        mockk<SharedPreferences> {
            every { contains("ssh_tunnel_configs") } returns (stored != null)
            every { getString("ssh_tunnel_configs", null) } returns stored
            every { edit() } returns editor
            every { editor.remove(any()) } returns editor
        }

    private fun store(persisted: Boolean = true) =
        mockk<ServerStore> {
            coEvery { updateAndPersist(capture(marked)) } returns persisted
        }

    private fun flags() = marked.captured(state).connectionProfiles.associate { it.id to it.sshTunnelRemoved }

    @Test
    fun `only connections with an enabled tunnel are marked and the secrets are erased`(
        @TempDir dir: File,
    ) = runBlocking {
        val hosts = File(dir, "ssh_known_hosts").apply { writeText("host key") }
        val stored =
            """{"http://127.0.0.1:9119":{"host":"box","password":"x"},
               "https://hermes.example.com:443":{"host":"box","enabled":false}}"""

        removeSshTunnelData(preferences(stored), store(), dir)

        assertEquals(mapOf("tunnel" to true, "direct" to false), flags())
        assertFalse(hosts.exists())
        verify { editor.remove("ssh_tunnel_configs") }
        verify { editor.commit() }
    }

    @Test
    fun `unreadable settings block every connection`(
        @TempDir dir: File,
    ) = runBlocking {
        removeSshTunnelData(preferences("not json"), store(), dir)

        assertEquals(mapOf("tunnel" to true, "direct" to true), flags())
    }

    @Test
    fun `settings stay until the mark reached the disk`(
        @TempDir dir: File,
    ) = runBlocking {
        removeSshTunnelData(preferences("{}"), store(persisted = false), dir)

        verify(exactly = 0) { editor.remove(any()) }
    }

    @Test
    fun `only the former address of the selected marked connection is blocked`() {
        val updated = state.markSshTunnelRemoved(setOf("http://127.0.0.1:9119"))

        assertTrue(updated.isRetiredTunnelUrl("http://127.0.0.1:9119/api/status"))
        assertFalse(updated.isRetiredTunnelUrl("http://192.168.1.5:9119/api/status"))
        assertFalse(updated.copy(selectedProfileId = "direct").isRetiredTunnelUrl("http://127.0.0.1:9119/"))
        assertFalse(state.isRetiredTunnelUrl("http://127.0.0.1:9119/"))
    }
}
