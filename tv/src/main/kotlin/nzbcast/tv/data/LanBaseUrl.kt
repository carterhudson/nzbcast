package nzbcast.tv.data

import java.net.Inet4Address
import java.net.NetworkInterface

/** [baseUrl] as a phone on the LAN reaches it: localhost becomes this box's LAN address. */
fun lanBaseUrl(baseUrl: String): String {
    val lanAddress = NetworkInterface.networkInterfaces().toList()
        .filter { it.isUp && !it.isLoopback && !it.isVirtual }
        .flatMap { it.inetAddresses.toList() }
        .firstOrNull { it is Inet4Address && it.isSiteLocalAddress }
        ?.hostAddress
    return baseUrl.replace("localhost", lanAddress ?: "localhost")
}
