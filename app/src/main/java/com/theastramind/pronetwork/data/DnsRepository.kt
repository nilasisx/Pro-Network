package com.theastramind.pronetwork.data

import android.os.SystemClock
import com.theastramind.pronetwork.domain.model.DnsBenchmarkResult
import com.theastramind.pronetwork.domain.model.DnsPreset
import com.theastramind.pronetwork.domain.model.DnsSelection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import kotlin.math.roundToInt

class DnsRepository {

    val presets: List<DnsPreset> = listOf(
        // Core presets in requested order (deduplicated)
        DnsPreset(
            id = DnsSelection.DEFAULT_DNS_ID,
            name = "Default (Carrier Native)",
            primaryIp = "",
            secondaryIp = "",
            note = "Zero DNS detour • Pure carrier/Wi-Fi routing"
        ),
        DnsPreset(
            id = "cloudflare",
            name = "Cloudflare Gaming",
            primaryIp = "1.1.1.1",
            secondaryIp = "1.0.0.1",
            note = "Anycast low-latency gaming resolver",
            dotHostname = "one.one.one.one"
        ),
        DnsPreset(
            id = "google",
            name = "Google Public DNS",
            primaryIp = "8.8.8.8",
            secondaryIp = "8.8.4.4",
            note = "Global anycast with ECS support",
            dotHostname = "dns.google"
        ),
        DnsPreset(
            id = "quad9",
            name = "Quad9 Unfiltered (ECS)",
            primaryIp = "9.9.9.10",
            secondaryIp = "149.112.112.10",
            note = "Unfiltered EDNS Client-Subnet routing",
            dotHostname = "dns10.quad9.net"
        ),
        DnsPreset(
            id = "opendns",
            name = "OpenDNS",
            primaryIp = "208.67.222.222",
            secondaryIp = "208.67.220.220",
            note = "Cisco anycast resolver"
        ),
        DnsPreset(
            id = "adguard",
            name = "AdGuard DNS",
            primaryIp = "94.140.14.14",
            secondaryIp = "94.140.15.15",
            note = "Ad & tracker blocking DNS",
            dotHostname = "dns.adguard-dns.com"
        ),
        // Additional deduplicated providers sorted alphabetically
        DnsPreset(
            "cleanbrowsing", "CleanBrowsing", "185.228.168.9", "185.228.169.9",
            "Security filter", "security-filter-dns.cleanbrowsing.org"
        ),
        DnsPreset("comodo", "Comodo Secure DNS", "8.26.56.26", "8.20.247.20", "Security resolver"),
        DnsPreset("controld", "ControlD", "76.76.2.0", "76.76.10.0", "Unfiltered anycast", "dns.controld.com"),
        DnsPreset("dnswatch", "DNS.WATCH", "84.200.69.80", "84.200.70.40", "Uncensored resolver"),
        DnsPreset("dyn", "Dyn", "216.146.35.35", "216.146.36.36", "Legacy resolver"),
        DnsPreset("flashstart", "FlashStart", "185.236.104.104", "185.236.105.105", "Cloud security DNS"),
        DnsPreset("gcore", "Gcore Public DNS", "95.85.95.85", "2.56.220.2", "Edge anycast DNS"),
        DnsPreset("he", "Hurricane Electric", "74.82.42.42", "74.82.42.42", "Backbone resolver"),
        DnsPreset("level3", "Level3", "209.244.0.3", "209.244.0.4", "Backbone resolver"),
        DnsPreset("nextdns", "NextDNS", "45.90.28.0", "45.90.30.0", "Global low-latency"),
        DnsPreset("norton", "Norton ConnectSafe", "199.85.126.10", "199.85.127.10", "Legacy resolver"),
        DnsPreset("safedns", "SafeDNS", "195.46.39.39", "195.46.39.40", "Cloud filtered DNS"),
        DnsPreset("safeserve", "SafeServe", "198.54.117.10", "198.54.117.11", "Namecheap DNS"),
        DnsPreset("surfshark", "Surfshark DNS", "194.169.169.169", "194.169.169.169", "Public resolver"),
        DnsPreset("ultradns", "Vercara UltraDNS Public", "64.6.64.6", "64.6.65.6", "Enterprise anycast"),
        DnsPreset("verisign", "Verisign", "64.6.64.6", "64.6.65.6", "Public DNS (UltraDNS)")
    )

    fun getDotHostname(selection: DnsSelection): String? {
        val preset = presets.firstOrNull { it.id == selection.presetId } ?: return null
        return preset.dotHostname.takeIf { it.isNotBlank() }
    }

    fun getDisplayName(selection: DnsSelection): String {
        if (selection.presetId == DnsSelection.CUSTOM_DNS_ID) {
            return if (isValidIpv4(selection.customPrimary)) {
                "Custom (${selection.customPrimary})"
            } else {
                "Custom IPv4"
            }
        }
        return presets.firstOrNull { it.id == selection.presetId }?.name
            ?: "Default (Carrier Native)"
    }

    fun resolveDnsServers(selection: DnsSelection): List<String> {
        if (selection.presetId == DnsSelection.DEFAULT_DNS_ID) return emptyList()
        if (selection.presetId == DnsSelection.CUSTOM_DNS_ID) {
            return listOf(selection.customPrimary.trim(), selection.customSecondary.trim())
                .filter { isValidIpv4(it) }
                .distinct()
        }
        val preset = presets.firstOrNull { it.id == selection.presetId } ?: return emptyList()
        return listOf(preset.primaryIp, preset.secondaryIp)
            .filter { isValidIpv4(it) }
            .distinct()
    }

    suspend fun benchmarkAll(customSelection: DnsSelection): Map<String, DnsBenchmarkResult> =
        withContext(Dispatchers.IO) {
            coroutineScope {
                val targets = presets
                    .filter { it.primaryIp.isNotBlank() }
                    .map { it.id to it.primaryIp }
                    .toMutableList()

                if (isValidIpv4(customSelection.customPrimary.trim())) {
                    targets.add(DnsSelection.CUSTOM_DNS_ID to customSelection.customPrimary.trim())
                }

                targets.mapIndexed { index, (id, ip) ->
                    async {
                        val ms = probeUdpDnsLatencyMs(ip, txId = 0x4200 + index)
                        id to DnsBenchmarkResult(
                            presetId = id,
                            latencyMs = ms,
                            isTimeout = ms == null
                        )
                    }
                }.awaitAll().toMap()
            }
        }

    private fun probeUdpDnsLatencyMs(serverIp: String, txId: Int): Int? {
        return try {
            val query = buildDnsAQueryPacket(txId)
            val addr = InetAddress.getByName(serverIp)
            DatagramSocket().use { socket ->
                socket.soTimeout = 1200
                val sendPacket = DatagramPacket(query, query.size, addr, 53)
                val recvBuf = ByteArray(512)
                val recvPacket = DatagramPacket(recvBuf, recvBuf.size)

                val startNs = SystemClock.elapsedRealtimeNanos()
                socket.send(sendPacket)
                socket.receive(recvPacket)
                val elapsedMs = ((SystemClock.elapsedRealtimeNanos() - startNs) / 1_000_000.0).roundToInt()
                elapsedMs.coerceAtLeast(1)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun buildDnsAQueryPacket(txId: Int): ByteArray {
        // Minimal RFC-1035 query for "one.one.one.one" IN A
        return byteArrayOf(
            ((txId ushr 8) and 0xFF).toByte(), (txId and 0xFF).toByte(),
            0x01, 0x00, // standard query, recursion desired
            0x00, 0x01, // QDCOUNT = 1
            0x00, 0x00, // ANCOUNT = 0
            0x00, 0x00, // NSCOUNT = 0
            0x00, 0x00, // ARCOUNT = 0
            3, 'o'.code.toByte(), 'n'.code.toByte(), 'e'.code.toByte(),
            3, 'o'.code.toByte(), 'n'.code.toByte(), 'e'.code.toByte(),
            3, 'o'.code.toByte(), 'n'.code.toByte(), 'e'.code.toByte(),
            3, 'o'.code.toByte(), 'n'.code.toByte(), 'e'.code.toByte(),
            0,          // root label
            0x00, 0x01, // QTYPE = A
            0x00, 0x01  // QCLASS = IN
        )
    }

    companion object {
        private val IPV4_REGEX = Regex(
            "^((25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)$"
        )

        fun isValidIpv4(ip: String): Boolean = IPV4_REGEX.matches(ip.trim())
    }
}
