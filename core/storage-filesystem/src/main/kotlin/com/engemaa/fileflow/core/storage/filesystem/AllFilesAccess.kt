package com.engemaa.fileflow.core.storage.filesystem

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.ContextCompat

/**
 * The All files access permission, and the two ways to ask for it.
 *
 * On Android 11 and newer this is the special MANAGE_EXTERNAL_STORAGE
 * permission, granted only from a system settings screen. Below Android 11
 * the same job is done by the old read/write storage permission.
 */
object AllFilesAccess {

    /**
     * Whether all files access is held.
     *
     * A check that cannot answer is answered "no": this runs while the app is opening, and an
     * app that cannot open because a permission could not be read is worse than an app that
     * offers the permission screen once too often.
     */
    fun isGranted(context: Context): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
            ) == PackageManager.PERMISSION_GRANTED
        }
    }.getOrDefault(false)

    /** Opens the screen where the permission is switched on for this app. */
    fun settingsIntent(context: Context): Intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Intent(
            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
            Uri.parse("package:" + context.packageName),
        )
    } else {
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:" + context.packageName),
        )
    }

    /**
     * Opens the permission screen, falling back to the app's settings page on
     * devices that do not handle the per-app intent.
     */
    fun openSettings(context: Context) {
        val appSpecific = settingsIntent(context)
        val allFiles = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
        val appSettings = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:" + context.packageName),
        )
        for (intent in listOf(appSpecific, allFiles, appSettings)) {
            try {
                context.startActivity(intent)
                return
            } catch (notHandled: Exception) {
                // Try the next screen; the last one always exists.
            }
        }
    }

    /** Below Android 11 the permission is a normal runtime request instead. */
    fun needsRuntimeRequest(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.R

    fun runtimePermissions(): Array<String> = arrayOf(
        Manifest.permission.READ_EXTERNAL_STORAGE,
        Manifest.permission.WRITE_EXTERNAL_STORAGE,
    )
}
