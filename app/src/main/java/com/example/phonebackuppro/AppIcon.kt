package com.example.phonebackuppro

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/** Home-screen icon in the colour of the chosen theme (one activity-alias per theme in the manifest). */
object AppIcon {
    fun apply(ctx: Context, accent: Int) {
        val pm = ctx.packageManager
        val want = accent.coerceIn(0, Accents.lastIndex)
        fun name(i: Int) = ComponentName(ctx.packageName, "com.example.phonebackuppro.Icon$i")
        fun set(i: Int, on: Boolean) {
            val state = if (on) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            if (pm.getComponentEnabledSetting(name(i)) != state) pm.setComponentEnabledSetting(name(i), state, PackageManager.DONT_KILL_APP)
        }
        runCatching {
            // untouched first install: the default alias is already the right one
            if (want == 0 && pm.getComponentEnabledSetting(name(0)) == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT) return
            set(want, true)                                  // new one first: there is never a moment without an icon
            Accents.indices.filter { it != want }.forEach { set(it, false) }
        }
    }
}
