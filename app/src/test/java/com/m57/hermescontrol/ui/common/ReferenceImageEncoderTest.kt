package com.m57.hermescontrol.ui.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class ReferenceImageEncoderTest {
    @Test
    fun referenceImageEncoderDownscalesAndCapsUnder4MiBAsDataUrl() {
        assertEquals(1024 to 768, ReferenceImageEncoder.computeScaledSize(4032, 3024))
        assertEquals(512 to 256, ReferenceImageEncoder.computeScaledSize(512, 256))

        val pngPayload = byteArrayOf(1, 2, 3, 4)
        val encodedPng =
            ReferenceImageEncoder.encodeWithSizeCap(
                width = 2048,
                height = 1024,
                hasAlpha = true,
                encodePng = { w, h ->
                    assertEquals(1024, w)
                    assertEquals(512, h)
                    pngPayload
                },
                encodeJpeg = { _, _, _ -> error("Should not fall back to JPEG when PNG fits") },
            )
        assertEquals("image/png", encodedPng.mimeType)
        assertEquals(
            "data:image/png;base64,${Base64.getEncoder().encodeToString(pngPayload)}",
            encodedPng.dataUri,
        )

        val triedQualities = mutableListOf<Int>()
        val encodedJpeg =
            ReferenceImageEncoder.encodeWithSizeCap(
                width = 3000,
                height = 2000,
                hasAlpha = false,
                maxBytes = 100,
                encodePng = { _, _ -> error("Opaque image should not encode PNG") },
                encodeJpeg = { _, _, quality ->
                    triedQualities += quality
                    if (quality > 74) ByteArray(200) else ByteArray(80)
                },
            )
        assertEquals("image/jpeg", encodedJpeg.mimeType)
        assertEquals(80, encodedJpeg.byteCount)
        assertEquals(listOf(90, 82, 74), triedQualities)
        assertTrue(encodedJpeg.dataUri.startsWith("data:image/jpeg;base64,"))
    }
}
