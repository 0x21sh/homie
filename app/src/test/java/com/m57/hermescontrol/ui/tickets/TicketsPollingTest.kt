package com.m57.hermescontrol.ui.tickets

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class)
class TicketsPollingTest {
    private class TestOwner : LifecycleOwner {
        val registry = LifecycleRegistry(this)

        override val lifecycle: Lifecycle
            get() = registry
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `polling runs every 30 seconds only while started and resumes when visible again`() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            Dispatchers.setMain(dispatcher)
            val owner = TestOwner()
            owner.registry.currentState = Lifecycle.State.CREATED
            var calls = 0
            val job =
                launch {
                    runTicketsPolling(owner.lifecycle, 30_000L) { calls++ }
                }
            runCurrent()
            assertEquals(0, calls)

            owner.registry.currentState = Lifecycle.State.STARTED
            runCurrent()
            assertEquals(1, calls)
            advanceTimeBy(29_999L)
            runCurrent()
            assertEquals(1, calls)
            advanceTimeBy(1L)
            runCurrent()
            assertEquals(2, calls)

            owner.registry.currentState = Lifecycle.State.CREATED
            runCurrent()
            advanceTimeBy(120_000L)
            runCurrent()
            assertEquals(2, calls)

            owner.registry.currentState = Lifecycle.State.STARTED
            runCurrent()
            assertEquals(3, calls)
            job.cancel()
        }
}
