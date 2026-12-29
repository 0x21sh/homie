package com.m57.hermescontrol.data.config

import androidx.datastore.core.DataStore
import androidx.datastore.core.Serializer
import com.m57.hermescontrol.data.remote.ServerEndpoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import java.io.InputStream
import java.io.OutputStream

class ServerStore private constructor(
    private val dataStore: DataStore<ServerStoreState>,
    private val scope: CoroutineScope,
    initial: ServerStoreState,
) {
    private val _stateFlow = MutableStateFlow(initial)
    val stateFlow: StateFlow<ServerStoreState> = _stateFlow.asStateFlow()

    companion object {
        // Do not expose a default snapshot before disk/migrations finish (issue #1171).
        suspend fun create(
            dataStore: DataStore<ServerStoreState>,
            scope: CoroutineScope,
        ): ServerStore = ServerStore(dataStore, scope, dataStore.data.first().selfHealed())
    }

    fun getLatestState(): ServerStoreState = _stateFlow.value

    fun update(transform: (ServerStoreState) -> ServerStoreState) {
        val current = getLatestState()
        val updated = transform(current).selfHealed()
        _stateFlow.value = updated
        scope.launch(Dispatchers.IO) {
            try {
                dataStore.updateData { updated }
            } catch (e: Exception) {
                // Fail-safe
            }
        }
    }

    /** [update] that waits for the write; false when it did not reach disk. */
    suspend fun updateAndPersist(transform: (ServerStoreState) -> ServerStoreState): Boolean {
        val updated = transform(getLatestState()).selfHealed()
        _stateFlow.value = updated
        return runCatching { dataStore.updateData { updated } }.isSuccess
    }
}

object ServerStoreSerializer : Serializer<ServerStoreState> {
    // Stores written while 1.2 was the default left the value out, even when the user had picked it.
    private const val OMITTED_CHAT_FONT_SCALE = 1.2f

    // Stores written while "on" was the default left the value out, even when the user had opted in.
    private const val OMITTED_NOTIFY_KANBAN_ALERTS = true

    private val json =
        Json {
            ignoreUnknownKeys = true
            prettyPrint = false
        }

    override val defaultValue: ServerStoreState =
        ServerStoreState(baseUrl = ServerEndpoint.DEFAULT_BASE_URL)

    override suspend fun readFrom(input: InputStream): ServerStoreState =
        try {
            val stored = json.parseToJsonElement(input.readBytes().decodeToString()).jsonObject
            var state = json.decodeFromJsonElement(ServerStoreState.serializer(), stored)
            if ("chatFontScale" !in stored) state = state.copy(chatFontScale = OMITTED_CHAT_FONT_SCALE)
            if ("notifyKanbanAlerts" !in stored) {
                state = state.copy(notifyKanbanAlerts = OMITTED_NOTIFY_KANBAN_ALERTS)
            }
            state
        } catch (e: Exception) {
            defaultValue
        }

    override suspend fun writeTo(
        t: ServerStoreState,
        output: OutputStream,
    ) {
        val serialized = json.encodeToString(ServerStoreState.serializer(), t)
        output.write(serialized.toByteArray())
    }
}
