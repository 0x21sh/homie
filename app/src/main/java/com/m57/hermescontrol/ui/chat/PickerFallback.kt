package com.m57.hermescontrol.ui.chat

import com.m57.hermescontrol.data.model.ModelOptionsResponse
import com.m57.hermescontrol.data.model.ModelRoute
import com.m57.hermescontrol.data.remote.OkHttpProvider
import com.m57.hermescontrol.data.ws.ConnectionStatus
import com.m57.hermescontrol.data.ws.HermesWsClient
import com.m57.hermescontrol.data.ws.contract.ModelOptionsParams
import com.m57.hermescontrol.data.ws.contract.RpcMethods
import com.m57.hermescontrol.ui.model.components.isCurrentModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.decodeFromJsonElement

/** Fork (homie): the model the user picked and the fallback that answered instead. */
data class PickerFallback(
    val picked: ModelRoute,
    val served: ModelRoute,
)

internal fun ModelOptionsResponse.pickerFallback(): PickerFallback? {
    val served = servingFallback ?: return null
    val pickedModel = model?.takeIf { it.isNotBlank() } ?: return null
    val pickedProvider = provider?.takeIf { it.isNotBlank() } ?: return null
    return PickerFallback(ModelRoute(pickedModel, pickedProvider), served)
}

/**
 * The picker marks the user's choice, not the fallback that answered. Only the exact served model is
 * replaced, so a late read cannot undo a newer pick.
 */
internal fun pickerCurrentModel(
    current: String?,
    fallback: PickerFallback?,
): String? =
    if (fallback != null && isCurrentModel(current, fallback.served.provider, fallback.served.model)) {
        "${fallback.picked.provider}/${fallback.picked.model}"
    } else {
        current
    }

/** `model.options` of one live session; null when offline or refused (the picker then stays as it was). */
internal suspend fun readSessionModelOptions(sessionId: String): ModelOptionsResponse? {
    if (HermesWsClient.connectionStatus.value != ConnectionStatus.CONNECTED) return null
    return try {
        val json =
            HermesWsClient.call(
                RpcMethods.MODEL_OPTIONS,
                ModelOptionsParams(sessionId = sessionId),
                suppressErrorEvent = true,
            )
        // The answer is the whole catalog: decode it off the main thread.
        withContext(Dispatchers.Default) { OkHttpProvider.json.decodeFromJsonElement<ModelOptionsResponse>(json) }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}
