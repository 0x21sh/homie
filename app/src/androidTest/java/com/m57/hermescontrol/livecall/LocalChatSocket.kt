package com.m57.hermescontrol.livecall

import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicInteger

/** Test-only gateway frames. A real WebSocket lets the composer and scoped call startup reach CONNECTED. */
internal class LocalChatSocket(
    private val roster: String,
) : WebSocketListener() {
    val prompts = AtomicInteger()

    override fun onOpen(
        webSocket: WebSocket,
        response: Response,
    ) {
        webSocket.send("""{"method":"event","params":{"type":"gateway.ready","payload":{"session_authority":true}}}""")
    }

    override fun onMessage(
        webSocket: WebSocket,
        text: String,
    ) {
        val request = JSONObject(text)
        val method = request.optString("method")
        if (method == "prompt.submit") prompts.incrementAndGet()
        if (!request.has("id")) return
        val reply = JSONObject().put("jsonrpc", "2.0").put("id", request.get("id"))
        if (method == "profiles.list") {
            reply.put("result", JSONObject(roster))
        } else if (method == "gateway.ping") {
            reply.put("result", JSONObject().put("pong", true))
        } else {
            reply.put("error", JSONObject().put("code", -32601).put("message", "Not in test gateway"))
        }
        webSocket.send(reply.toString())
    }

    override fun onClosing(
        webSocket: WebSocket,
        code: Int,
        reason: String,
    ) {
        webSocket.close(code, null)
    }
}
