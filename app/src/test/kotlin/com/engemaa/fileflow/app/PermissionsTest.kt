package com.engemaa.fileflow.app

import android.Manifest
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The permissions the built app actually asks for.
 *
 * A socket cannot be opened without INTERNET, and a permission missing from the
 * manifest fails at the moment the user dials a server rather than at build time, so
 * it is read back from the merged manifest here instead of being assumed.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PermissionsTest {

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test
    fun `the app asks for the network it dials with`() {
        val info = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS,
        )
        val asked = info.requestedPermissions?.toList().orEmpty()

        assertTrue(
            "INTERNET is not in the manifest, so no server could be dialled",
            asked.contains(Manifest.permission.INTERNET),
        )
        assertTrue(
            "ACCESS_NETWORK_STATE is not in the manifest, so the app cannot say the phone is offline",
            asked.contains(Manifest.permission.ACCESS_NETWORK_STATE),
        )
    }
}
