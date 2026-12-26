package com.m57.hermescontrol.notification

import com.m57.hermescontrol.data.config.ConnectionProfile
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.data.session.ProfileSwitchCoordinator
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockkObject
import io.mockk.unmockkObject
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CronGatewayTargetTest {
    private val target = CronGatewayTarget("other", "http://b.local/", "work")
    private val profile = ConnectionProfile(id = target.profileId, name = "B", baseUrl = target.baseUrl)
    private var selected = "primary"
    private var agent = "default"

    @Before
    fun setUp() {
        mockkObject(AuthManager, ProfileSwitchCoordinator)
        every { AuthManager.getConnectionProfiles() } returns listOf(profile)
        every { AuthManager.isNotifyCronCompletions() } returns true
        every { AuthManager.isNotifyCronAcrossConnections() } returns true
        every { AuthManager.getSelectedProfileId() } answers { selected }
        every { AuthManager.getProfileToken(target.profileId) } returns "test-token"
        every { AuthManager.destructiveProfileId() } answers { agent }
        every { AuthManager.currentDataScope() } answers {
            DataScope(selected, if (selected == target.profileId) target.baseUrl else "http://a.local/", agent)
        }
        coEvery { ProfileSwitchCoordinator.switchConnectionProfile(target.profileId) } coAnswers {
            selected = target.profileId
        }
        coEvery { ProfileSwitchCoordinator.switchProfile(target.activeProfileId) } coAnswers {
            agent = target.activeProfileId
            NetworkResult.Success(Unit)
        }
    }

    @After
    fun tearDown() {
        unmockkObject(AuthManager, ProfileSwitchCoordinator)
    }

    @Test
    fun opensExactGatewayAndAgent() =
        runTest {
            assertTrue(target.applySelection())
            coVerify(ordering = io.mockk.Ordering.ORDERED) {
                ProfileSwitchCoordinator.switchConnectionProfile(target.profileId)
                ProfileSwitchCoordinator.switchProfile(target.activeProfileId)
            }
        }

    @Test
    fun rejectsRemovedEditedOrSignedOutTarget() =
        runTest {
            every { AuthManager.getConnectionProfiles() } returns emptyList()
            assertFalse(target.applySelection())
            every { AuthManager.getConnectionProfiles() } returns listOf(profile.copy(baseUrl = "http://c.local/"))
            assertFalse(target.applySelection())
            every { AuthManager.getConnectionProfiles() } returns listOf(profile)
            every { AuthManager.getProfileToken(target.profileId) } returns null
            assertFalse(target.applySelection())
            coVerify(exactly = 0) { ProfileSwitchCoordinator.switchConnectionProfile(any()) }
            coVerify(exactly = 0) { ProfileSwitchCoordinator.switchProfile(any()) }
        }
}
