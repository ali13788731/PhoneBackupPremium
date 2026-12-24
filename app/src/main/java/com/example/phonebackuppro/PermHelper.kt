package com.example.phonebackuppro

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

/** The Activity behind a Compose [Context] (needed to ask Android whether it will still show a permission dialog). */
fun Context.findActivity(): Activity? {
    var c: Context = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

fun permsGranted(ctx: Context, perms: Array<String>): Boolean =
    perms.all { ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED }

/**
 * True when Android will not show the system dialog any more for at least one missing permission
 * (the person chose "don't ask again" or refused twice). Only meaningful AFTER the dialog was shown once:
 * before that, Android also answers "no rationale".
 */
fun permanentlyDenied(ctx: Context, perms: Array<String>): Boolean {
    val act = ctx.findActivity() ?: return false
    return perms.any {
        ContextCompat.checkSelfPermission(ctx, it) != PackageManager.PERMISSION_GRANTED &&
            !ActivityCompat.shouldShowRequestPermissionRationale(act, it)
    }
}

fun openAppSettings(ctx: Context) {
    runCatching {
        ctx.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

fun openAllFilesAccess(ctx: Context) {
    if (android.os.Build.VERSION.SDK_INT >= 30) {
        val i = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.fromParts("package", ctx.packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { ctx.startActivity(i) }.onFailure {
            runCatching { ctx.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }
}
