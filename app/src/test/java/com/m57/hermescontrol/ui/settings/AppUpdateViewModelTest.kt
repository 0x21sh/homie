package com.m57.hermescontrol.ui.settings

import android.app.Application
import android.content.pm.PackageManager
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.update.AppUpdateCache
import com.m57.hermescontrol.data.update.AppUpdateChecker
import com.m57.hermescontrol.data.update.AppUpdateState
import com.m57.hermescontrol.data.update.UpdateInfo
import com.m57.hermescontrol.data.update.UpdateNoticeManager
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.slot
import io.mockk.unmockkAll
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.io.IOException

/**
 * AppUpdateViewModel state machine (issue #867): silent first-launch check,
 * check/update flows, the unknown-sources gate, and the installer launch.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AppUpdateViewModelTest {
    private val testDispatcher = StandardTestDispatcher()
    private lateinit var app: Application
    private lateinit var packageManager: PackageManager
    private lateinit var checker: AppUpdateChecker

    private val currentVersion = "1.21.0"

    private fun updateInfo(
        tag: String = "v1.22.0",
        apkName: String = "hermes-mobile-v1.22.0.apk",
    ): UpdateInfo =
        UpdateInfo(
            tagName = tag,
            assets =
                listOf(
                    UpdateInfo.Asset(
                        name = apkName,
                        size = 12345678L,
                        browserDownloadUrl = "https://example.com/$apkName",
                    ),
                ),
        )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        UpdateNoticeManager.resetForTests()
        UpdateNoticeManager.enabled = true
        AppUpdateCache.reset()
        mockkObject(AuthManager)
        every { AuthManager.getUpdateCheckDoneForVersion() } returns null
        every { AuthManager.setUpdateCheckDoneForVersion(any()) } returns Unit
        every { AuthManager.setLastKnownLatestTag(any()) } returns Unit
        every { AuthManager.getLastUpdateCheckTimestamp() } returns 0L
        every { AuthManager.setLastUpdateCheckTimestamp(any()) } returns Unit
        every { AuthManager.getDismissedUpdateTag() } returns null
        every { AuthManager.setDismissedUpdateTag(any()) } returns Unit

        app = mockk(relaxed = true)
        every { app.cacheDir } returns File(System.getProperty("java.io.tmpdir") ?: "/tmp")
        every { app.packageName } returns "com.m57.hermescontrol"
        packageManager = mockk(relaxed = true)
        every { app.packageManager } returns packageManager
        every { packageManager.canRequestPackageInstalls() } returns true

        checker = mockk()
        coEvery { checker.fetchLatestRelease() } returns updateInfo()
        val downloadDestination = slot<File>()
        coEvery { checker.downloadApk(any(), capture(downloadDestination), any()) } coAnswers {
            downloadDestination.captured.writeBytes(byteArrayOf(1))
            true
        }
    }

    @After
    fun tearDown() {
        UpdateNoticeManager.resetForTests()
        UpdateNoticeManager.enabled = false
        unmockkAll()
        Dispatchers.resetMain()
    }

    private fun createViewModel(): AppUpdateViewModel = AppUpdateViewModel(app, checker, currentVersion, testDispatcher)

    // ── Silent first-launch check ───────────────────────────────────────

    // ── Manual check ────────────────────────────────────────────────────

    @Test
    fun checkForUpdate_bypassesLaunchDebounceAndReportsFreshOffer() =
        runTest {
            val vm = createViewModel()
            advanceUntilIdle()
            coEvery { checker.fetchLatestRelease(force = true) } returns updateInfo(tag = "v1.25.0")
            var result: AppUpdateState? = null

            vm.checkForUpdate { result = it }
            assertEquals(AppUpdateState.Checking, vm.state.value)
            advanceUntilIdle()

            coVerify(exactly = 1) { checker.fetchLatestRelease(force = true) }
            assertEquals("v1.25.0", (result as AppUpdateState.UpdateAvailable).latestTag)
            assertEquals(result, vm.state.value)
            coVerify(exactly = 0) { checker.downloadApk(any(), any(), any()) }
        }

    @Test
    fun checkForUpdate_marksDoneOnlyAfterSuccessfulDiscovery() =
        runTest {
            coEvery { checker.fetchLatestRelease() } throws IOException("boom")

            val vm = createViewModel()
            advanceUntilIdle()

            coVerify(exactly = 0) { AuthManager.setUpdateCheckDoneForVersion(currentVersion) }
        }

    // ── Update flow ─────────────────────────────────────────────────────

    @Test
    fun startUpdate_withoutUnknownSourcesPermission_opensGate() =
        runTest {
            every { packageManager.canRequestPackageInstalls() } returns false

            val vm = createViewModel()
            advanceUntilIdle()

            vm.startUpdate()
            advanceUntilIdle()

            assertEquals(AppUpdateState.NeedsUnknownSourcesPermission, vm.state.value)
            coVerify(exactly = 0) { checker.downloadApk(any(), any(), any()) }
        }

    @Test
    fun cancelDownload_cancelsJobAndRestoresAvailableState() =
        runTest {
            val vm = createViewModel()
            advanceUntilIdle()

            // In-flight download
            coEvery { checker.downloadApk(any(), any(), any()) } coAnswers {
                kotlinx.coroutines.delay(10000)
                true
            }

            vm.startUpdate()
            testDispatcher.scheduler.advanceTimeBy(100)

            assertTrue(vm.state.value is AppUpdateState.Downloading)

            vm.cancelDownload()
            advanceUntilIdle()

            assertTrue(vm.state.value is AppUpdateState.UpdateAvailable)
        }

    @Test
    fun dismissCurrentUpdate_persistsDismissedTagAndHidesDialog() =
        runTest {
            val vm = createViewModel()
            advanceUntilIdle()

            AppUpdateCache.showDialog()
            assertTrue(AppUpdateCache.isDialogVisible)

            vm.dismissCurrentUpdate()
            advanceUntilIdle()

            verify(exactly = 1) { AuthManager.setDismissedUpdateTag("v1.22.0") }
            assertFalse(AppUpdateCache.isDismissed("v1.22.0"))
            assertFalse(AppUpdateCache.isDialogVisible)
        }

    // ── Release candidate channel (opt-in) ──────────────────────────────
}
