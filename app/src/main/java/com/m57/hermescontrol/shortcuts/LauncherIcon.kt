package com.m57.hermescontrol.shortcuts

import android.content.ComponentName
import android.content.Context
import androidx.annotation.AnyRes
import androidx.annotation.StringRes
import com.m57.hermescontrol.MainActivity
import com.m57.hermescontrol.R

// The component names are persisted by Android across updates. Do not rename or reuse them.
internal enum class LauncherIcon(
    private val alias: String,
    @AnyRes val image: Int,
    @StringRes val label: Int,
    private val retiredAliases: List<String> = emptyList(),
) {
    BitcoinGrey("IconBitcoinGrey", R.mipmap.ic_launcher_bitcoin_grey, R.string.settings_launcher_icon_bitcoin_grey),

    // Former choices stay registered under the default icon, see AndroidManifest.xml.
    BitcoinLight(
        "IconDefault",
        R.mipmap.ic_launcher,
        R.string.settings_launcher_icon_bitcoin_light,
        retiredAliases = listOf("IconGlacier", "IconDusk", "IconEmber"),
    ),
    Zipper("IconZipper", R.mipmap.ic_launcher_zipper, R.string.settings_launcher_icon_zipper),
    ;

    fun component(context: Context): ComponentName = component(context, alias)

    fun retiredComponents(context: Context): List<ComponentName> = retiredAliases.map { component(context, it) }

    private fun component(
        context: Context,
        alias: String,
    ): ComponentName =
        ComponentName(context.packageName, "${MainActivity::class.java.name.substringBeforeLast('.')}.launcher.$alias")

    companion object {
        val Default = BitcoinLight
    }
}

/** [enabled] has one entry per enabled launcher alias, so two aliases of the same icon count as a duplicate. */
internal class LauncherIconSelection(
    private val enabled: () -> List<LauncherIcon>,
    private val setEnabled: (LauncherIcon) -> Unit,
) {
    val active: LauncherIcon? get() = enabled().singleOrNull()

    fun apply(icon: LauncherIcon): Boolean =
        try {
            if (active != icon) setEnabled(icon)
            active == icon
        } catch (_: RuntimeException) {
            false
        }
}
