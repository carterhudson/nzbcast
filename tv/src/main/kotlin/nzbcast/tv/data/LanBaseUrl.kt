package nzbcast.tv.data

import java.net.Inet4Address
import java.net.NetworkInterface

/**
 * The server's address for a phone to open, as the QR codes show it. The TV app reaches its server at localhost, which
 * on a phone would mean the phone itself, so this puts the box's home-network address (such as 192.168.4.141) there.
 */
fun lanBaseUrl(baseUrl: String): String {
    val lanAddress = NetworkInterface.networkInterfaces().toList()
        .filter { it.isUp && !it.isLoopback && !it.isVirtual }
        .flatMap { it.inetAddresses.toList() }
        .firstOrNull { it is Inet4Address && it.isSiteLocalAddress }
        ?.hostAddress
    return baseUrl.replace("localhost", lanAddress ?: "localhost")
}
