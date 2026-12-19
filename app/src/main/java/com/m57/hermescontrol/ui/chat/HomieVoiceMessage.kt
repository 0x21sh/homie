package com.m57.hermescontrol.ui.chat

import android.content.Context
import android.net.Uri
import com.m57.hermescontrol.data.model.Attachment
import java.io.File
import java.util.UUID

/**
 * Fork (homie): "voice message" mode of the composer mic, like the official Hermes app.
 *
 * The recording is sent right away as an audio attachment with a fixed prompt; the app does not
 * wait for a transcript. Dictation (record, transcribe through the gateway, text into the composer)
 * stays the [com.m57.hermescontrol.data.model.VoiceInputMode.GATEWAY] path.
 */
internal object HomieVoiceMessage {
    /** Same prompt the official app sends with a voice message. */
    const val PROMPT = "Listen to this voice message and respond to it."

    private const val DIR = "voice_messages"
    private const val MIME = "audio/mp4"
    private const val KEEP_MS = 24L * 60 * 60 * 1000

    /** Moves [recording] to a stable file and returns it as a pending attachment, or null on failure. */
    fun stage(
        context: Context,
        recording: File,
        now: Long = System.currentTimeMillis(),
    ): Attachment? {
        if (!recording.isFile || recording.length() == 0L) return null
        val dir = File(context.cacheDir, DIR).apply { mkdirs() }
        // Uploads read the file later; old clips are swept here instead of right after sending.
        dir.listFiles()?.filter { now - it.lastModified() > KEEP_MS }?.forEach { it.delete() }
        val target = File(dir, "voice-message-${UUID.randomUUID()}.m4a")
        if (!recording.renameTo(target)) {
            recording.copyTo(target, overwrite = true)
            recording.delete()
        }
        return Attachment(
            uri = Uri.fromFile(target).toString(),
            name = target.name,
            mimeType = MIME,
            size = target.length(),
        )
    }
}
