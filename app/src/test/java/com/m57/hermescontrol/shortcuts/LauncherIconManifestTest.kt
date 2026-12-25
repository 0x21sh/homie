package com.m57.hermescontrol.shortcuts

import org.junit.Assert.assertEquals
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** The manifest decides what a new installation shows; it must agree with [LauncherIcon.Default]. */
class LauncherIconManifestTest {
    private val application =
        DocumentBuilderFactory
            .newInstance()
            .newDocumentBuilder()
            .parse(File("src/main/AndroidManifest.xml"))
            .getElementsByTagName("application")
            .item(0) as Element

    @Test
    fun newInstallationShowsOnlyTheZipper() {
        val aliases = application.getElementsByTagName("activity-alias")
        val enabled =
            (0 until aliases.length)
                .map { aliases.item(it) as Element }
                .filter { it.getAttribute("android:enabled") != "false" }
        assertEquals(LauncherIcon.Zipper, LauncherIcon.Default)
        assertEquals(listOf(".launcher.IconZipper"), enabled.map { it.getAttribute("android:name") })
        assertEquals(ZIPPER, enabled.single().getAttribute("android:icon"))
        // App info, installer and splash use the application icon.
        assertEquals(ZIPPER, application.getAttribute("android:icon"))
        assertEquals(ZIPPER, application.getAttribute("android:roundIcon"))
    }

    private companion object {
        const val ZIPPER = "@mipmap/ic_launcher_zipper"
    }
}
