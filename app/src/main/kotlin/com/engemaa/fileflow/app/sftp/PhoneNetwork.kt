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
 *
 * Any network counts, not only one that promises the internet: a server on
 * the home network - a NAS on Wi-Fi with no way out - is reachable over a
 * network Android does not call internet-capable, and refusing to try would
 * make a working server unusable. Whether the wider internet answers is
 * something only the connection itself can find out.
 */
object PhoneNetwork {

    fun isOnline(context: Context): Boolean {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return true
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) ||
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
