package com.m57.hermescontrol.data.update

import com.m57.hermescontrol.data.local.AuthManager
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkAll
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

/**
 * Launch update check (issue #890): the once-per-version guard, the
 * cache write, and the persisted latest tag.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class UpdateNoticeManagerTest {
    private val testDispatcher = StandardTestDispatcher()
    private val currentVersion = "1.21.0"

    private fun updateInfo(tag: String = "v1.22.0"): UpdateInfo =
        UpdateInfo(
            tagName = tag,
            assets =
                listOf(
                    UpdateInfo.Asset(
                        name = "hermes-mobile-v1.22.0.apk",
                        size = 12345678L,
                        browserDownloadUrl = "https://example.com/hermes-mobile-v1.22.0.apk",
                    ),
                ),
        )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        UpdateNoticeManager.resetForTests()
        AppUpdateCache.reset()
        // Unit tests run against the debug variant where the feature is
        // disabled by default — flip the knob on so the behavior is testable.
        UpdateNoticeManager.enabled = true
        mockkObject(AuthManager)
        every { AuthManager.getUpdateCheckDoneForVersion() } returns null
        every { AuthManager.setUpdateCheckDoneForVersion(any()) } returns Unit
        every { AuthManager.getLastKnownLatestTag() } returns null
        every { AuthManager.setLastKnownLatestTag(any()) } returns Unit
        every { AuthManager.getLastUpdateCheckTimestamp() } returns 0L
        every { AuthManager.setLastUpdateCheckTimestamp(any()) } returns Unit
        every { AuthManager.getDismissedUpdateTag() } returns null
        every { AuthManager.setDismissedUpdateTag(any()) } returns Unit
    }

    @After
    fun tearDown() {
        UpdateNoticeManager.resetForTests()
        UpdateNoticeManager.enabled = false
        unmockkAll()
        Dispatchers.resetMain()
    }

    @Test
    fun checkOnLaunch_ignoresPersistedDailyCheckTimestampAfterColdStart() =
        runTest {
            val now = 1000000000000L
            every { AuthManager.getUpdateCheckDoneForVersion() } returns currentVersion
            every { AuthManager.getLastUpdateCheckTimestamp() } returns now - 1000L // 1 sec ago
            val checker = mockk<AppUpdateChecker>()
            coEvery { checker.fetchLatestRelease() } returns updateInfo()

            UpdateNoticeManager.checkOnLaunch(checker, currentVersion, testDispatcher, now = now)
            advanceUntilIdle()

            coVerify(exactly = 1) { checker.fetchLatestRelease(false) }
            assertTrue(AppUpdateCache.state.value is AppUpdateState.UpdateAvailable)
            verify(exactly = 1) { AuthManager.setUpdateCheckDoneForVersion(currentVersion) }
        }

    @Test
    fun checkOnLaunch_debouncesRepeatedForegroundChecksAfterSuccess() =
        runTest {
            val checker = mockk<AppUpdateChecker>()
            coEvery { checker.fetchLatestRelease(false) } returns updateInfo()
            val now = 1_000_000L

            UpdateNoticeManager.checkOnLaunch(checker, currentVersion, testDispatcher, now)
            advanceUntilIdle()
            UpdateNoticeManager.checkOnLaunch(checker, currentVersion, testDispatcher, now + 1_000L)
            advanceUntilIdle()

            coVerify(exactly = 1) { checker.fetchLatestRelease(false) }
        }

    @Test
    fun checkNow_replacesInFlightBackgroundCheckAndIgnoresItsLateResult() =
        runTest {
            val checker = mockk<AppUpdateChecker>()
            val lateResult = CompletableDeferred<UpdateInfo>()
            coEvery { checker.fetchLatestRelease(force = false) } coAnswers {
                withContext(NonCancellable) { lateResult.await() }
            }
            coEvery { checker.fetchLatestRelease(force = true) } returns updateInfo("v1.23.0")

            UpdateNoticeManager.checkOnLaunch(checker, currentVersion, testDispatcher)
            runCurrent()
            assertEquals(AppUpdateState.Checking, AppUpdateCache.state.value)

            UpdateNoticeManager.checkNow(checker, currentVersion, testDispatcher)
            runCurrent()
            assertEquals("v1.23.0", AppUpdateCache.state.value.releaseTag())

            lateResult.complete(updateInfo("v1.22.0"))
            advanceUntilIdle()
            assertEquals("v1.23.0", AppUpdateCache.state.value.releaseTag())
        }

    @Test
    fun noticeTag_returnsNullWhenTagDismissedByUser() {
        every { AuthManager.getDismissedUpdateTag() } returns "v1.22.0"
        every { AuthManager.getLastKnownLatestTag() } returns "v1.22.0"

        assertNull(UpdateNoticeManager.noticeTag(currentVersion))
    }

    @Test
    fun checkOnLaunch_stableReleasePromptsInstalledRc() =
        runTest {
            val checker = mockk<AppUpdateChecker>()
            coEvery { checker.fetchLatestRelease() } returns updateInfo(tag = "v1.25")

            UpdateNoticeManager.checkOnLaunch(checker, "1.25.0-rc.1", testDispatcher)
            advanceUntilIdle()

            assertTrue(AppUpdateCache.state.value is AppUpdateState.UpdateAvailable)
            assertEquals("v1.25", UpdateNoticeManager.noticeTag("1.25.0-rc.1"))
            verify { AuthManager.setLastKnownLatestTag("v1.25") }
        }

    @Test
    fun noticeTag_doesNotUsePersistedTagForStableInstall() {
        every { AuthManager.getLastKnownLatestTag() } returns "v1.25"
        assertNull(UpdateNoticeManager.noticeTag("1.25.rc.1"))
        assertNull(UpdateNoticeManager.noticeTag("1.25"))
    }

    @Test
    fun checkOnLaunch_noReleaseDoesNotPersistSuccessfulCheck() =
        runTest {
            val checker = mockk<AppUpdateChecker>()
            coEvery { checker.fetchLatestRelease(false) } returns null

            UpdateNoticeManager.checkOnLaunch(checker, currentVersion, testDispatcher)
            advanceUntilIdle()

            verify(exactly = 0) { AuthManager.setUpdateCheckDoneForVersion(any()) }
            verify(exactly = 0) { AuthManager.setLastUpdateCheckTimestamp(any()) }
        }

    @Test
    fun noticeTag_doesNotAdvertisePersistedTagWithoutFreshApkMetadata() {
        every { AuthManager.getLastKnownLatestTag() } returns "v1.22.0"

        assertNull(UpdateNoticeManager.noticeTag(currentVersion))
    }

    // ── debug builds: feature disabled by default (BuildConfig.DEBUG) ───

    // ── Release candidate channel (opt-in) ──────────────────────────────

    @Test
    fun checkOnLaunch_retriesAfterFailureBackoffInsteadOfPersistingFailureAsDone() =
        runTest {
            val checker = mockk<AppUpdateChecker>()
            coEvery { checker.fetchLatestRelease(false) } throws IOException("offline") andThen updateInfo()
            val now = 100_000L

            UpdateNoticeManager.checkOnLaunch(checker, currentVersion, testDispatcher, now)
            advanceUntilIdle()
            UpdateNoticeManager.checkOnLaunch(checker, currentVersion, testDispatcher, now + 1_000L)
            advanceUntilIdle()
            UpdateNoticeManager.checkOnLaunch(
                checker,
                currentVersion,
                testDispatcher,
                now + UpdateNoticeManager.FAILURE_BACKOFF_MS + 1L,
            )
            advanceUntilIdle()

            coVerify(exactly = 2) { checker.fetchLatestRelease(false) }
            assertTrue(AppUpdateCache.state.value is AppUpdateState.UpdateAvailable)
        }

    @Test
    fun noticeTag_dismissalAppliesOnlyToThatRelease() {
        AppUpdateCache.update(
            AppUpdateState.UpdateAvailable("v1.22.0", "https://example.com/1.apk", 1L),
        )
        AppUpdateCache.dismiss("v1.22.0")

        assertNull(UpdateNoticeManager.noticeTag(currentVersion))

        AppUpdateCache.update(
            AppUpdateState.UpdateAvailable("v1.23.0", "https://example.com/2.apk", 1L),
        )
        assertEquals("v1.23.0", UpdateNoticeManager.noticeTag(currentVersion))
    }
}
