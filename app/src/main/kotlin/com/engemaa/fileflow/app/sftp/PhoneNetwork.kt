package com.engemaa.fileflow.app.sftp

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/**
 * Whether this phone has a network at all.
 *
 * A server cannot be reached without one, and asking before trying is what turns
 * an endless spinner into a sentence: there is nothing wrong with the server, the
 * phone is simply not on a network.
 */
object PhoneNetwork {

    fun isOnline(context: Context): Boolean {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
