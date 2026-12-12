package com.theastramind.pronetwork.data

import android.os.SystemClock
import com.theastramind.pronetwork.domain.model.DnsPreset
import com.theastramind.pronetwork.domain.model.DnsSelection
import com.theastramind.pronetwork.domain.model.GamingRegion
import com.theastramind.pronetwork.domain.model.MatchReadinessLevel
import com.theastramind.pronetwork.domain.model.MatchReadinessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import kotlin.math.abs
import kotlin.math.roundToInt

class MatchReadinessTester {

    private data class DnsResolveOutcome(
        val address: InetAddress?,
        val lookupMs: Int?
    )

    suspend fun runBurstTest(
        region: GamingRegion,
        testDnsPreset: DnsPreset? = null,
        onProgress: (completed: Int, total: Int) -> Unit = { _, _ -> }
    ): MatchReadinessResult = withContext(Dispatchers.IO) {
        val totalProbes = 15
        val probeIntervalMs = 300L
        val probeTimeoutMs = 1200

        val useCustomDns = testDnsPreset != null &&
            testDnsPreset.id != DnsSelection.DEFAULT_DNS_ID &&
            testDnsPreset.primaryIp.isNotBlank()

        val testDnsLabel = if (useCustomDns) testDnsPreset!!.name else "Phone DNS"

        val dnsOutcome = if (useCustomDns) {
            resolveHostViaUdpDns(region.host, testDnsPreset!!.primaryIp)
        } else {
            resolveHostViaSystemDns(region.host)
        }

        val resolvedAddress = dnsOutcome.address
        if (resolvedAddress == null) {
            onProgress(totalProbes, totalProbes)
            return@withContext MatchReadinessResult(
                region = region,
                testDnsName = testDnsLabel,
                resolvedIp = if (useCustomDns) "DNS Timeout" else "Unresolved",
                dnsLookupMs = dnsOutcome.lookupMs,
                avgPingMs = 0,
                jitterMs = 0,
                packetLossPercent = 100,
                level = MatchReadinessLevel.UNSTABLE,
                successfulProbes = 0,
                totalProbes = totalProbes
            )
        }

        val rtts = mutableListOf<Double>()
        val target = InetSocketAddress(resolvedAddress, 443)

        for (i in 1..totalProbes) {
            val rttMs = measureTcpConnectMs(target, probeTimeoutMs)
            if (rttMs != null) {
                rtts.add(rttMs)
            }
            onProgress(i, totalProbes)
            if (i < totalProbes) {
                delay(probeIntervalMs)
            }
        }

        val successCount = rtts.size
        val lossPercent = (((totalProbes - successCount) / totalProbes.toDouble()) * 100.0).roundToInt()
        val avgPing = if (successCount > 0) rtts.average().roundToInt() else 0

        val jitter = if (successCount >= 2) {
            var diffSum = 0.0
            for (idx in 1 until rtts.size) {
                diffSum += abs(rtts[idx] - rtts[idx - 1])
            }
            (diffSum / (rtts.size - 1)).roundToInt()
        } else {
            0
        }

        val level = when {
            successCount == 0 || lossPercent > 0 || jitter > 35 -> MatchReadinessLevel.UNSTABLE
            avgPing < 65 && jitter < 15 && lossPercent == 0 -> MatchReadinessLevel.TOURNAMENT_READY
            else -> MatchReadinessLevel.PLAYABLE
        }

        MatchReadinessResult(
            region = region,
            testDnsName = testDnsLabel,
            resolvedIp = resolvedAddress.hostAddress ?: "",
            dnsLookupMs = dnsOutcome.lookupMs,
            avgPingMs = avgPing,
            jitterMs = jitter,
            packetLossPercent = lossPercent,
            level = level,
            successfulProbes = successCount,
            totalProbes = totalProbes
        )
    }

    private fun resolveHostViaSystemDns(hostname: String): DnsResolveOutcome {
        return try {
            val startNs = SystemClock.elapsedRealtimeNanos()
            val addr = InetAddress.getByName(hostname)
            val ms = ((SystemClock.elapsedRealtimeNanos() - startNs) / 1_000_000.0).roundToInt()
                .coerceAtLeast(1)
            DnsResolveOutcome(addr, ms)
        } catch (_: Exception) {
            DnsResolveOutcome(null, null)
        }
    }

    private fun resolveHostViaUdpDns(hostname: String, dnsServerIp: String): DnsResolveOutcome {
        return try {
            val query = buildDnsAQuery(hostname, txId = 0x5A12)
            val serverAddr = InetAddress.getByName(dnsServerIp)
            DatagramSocket().use { socket ->
                socket.soTimeout = 1500
                val sendPacket = DatagramPacket(query, query.size, serverAddr, 53)
                val recvBuf = ByteArray(1024)
                val recvPacket = DatagramPacket(recvBuf, recvBuf.size)

                val startNs = SystemClock.elapsedRealtimeNanos()
                socket.send(sendPacket)
                socket.receive(recvPacket)
                val ms = ((SystemClock.elapsedRealtimeNanos() - startNs) / 1_000_000.0).roundToInt()
                    .coerceAtLeast(1)

                val ipv4Bytes = parseFirstARecord(recvBuf, recvPacket.length)
                val resolved = ipv4Bytes?.let { InetAddress.getByAddress(it) }
                DnsResolveOutcome(resolved, ms)
            }
        } catch (_: Exception) {
            DnsResolveOutcome(null, null)
        }
    }

    private fun buildDnsAQuery(hostname: String, txId: Int): ByteArray {
        val out = ByteArrayOutputStream(64)
        out.write((txId ushr 8) and 0xFF)
        out.write(txId and 0xFF)
        out.write(0x01) // standard query + recursion desired
        out.write(0x00)
        out.write(0x00); out.write(0x01) // QDCOUNT = 1
        out.write(0x00); out.write(0x00) // ANCOUNT
        out.write(0x00); out.write(0x00) // NSCOUNT
        out.write(0x00); out.write(0x00) // ARCOUNT
        for (label in hostname.split('.')) {
            if (label.isNotEmpty()) {
                val bytes = label.toByteArray(Charsets.US_ASCII)
                out.write(bytes.size and 0xFF)
                out.write(bytes)
            }
        }
        out.write(0x00) // root
        out.write(0x00); out.write(0x01) // QTYPE = A
        out.write(0x00); out.write(0x01) // QCLASS = IN
        return out.toByteArray()
    }

    private fun parseFirstARecord(buf: ByteArray, length: Int): ByteArray? {
        if (length < 12) return null
        val qdCount = ((buf[4].toInt() and 0xFF) shl 8) or (buf[5].toInt() and 0xFF)
        val anCount = ((buf[6].toInt() and 0xFF) shl 8) or (buf[7].toInt() and 0xFF)
        if (anCount <= 0) return null

        var offset = 12
        // Skip question section
        repeat(qdCount) {
            offset = skipDnsName(buf, offset, length)
            if (offset < 0 || offset + 4 > length) return null
            offset += 4 // QTYPE + QCLASS
        }

        // Parse answer records looking for TYPE A (1) IN (1) RDLENGTH = 4
        repeat(anCount) {
            offset = skipDnsName(buf, offset, length)
            if (offset < 0 || offset + 10 > length) return null
            val type = ((buf[offset].toInt() and 0xFF) shl 8) or (buf[offset + 1].toInt() and 0xFF)
            val clazz = ((buf[offset + 2].toInt() and 0xFF) shl 8) or (buf[offset + 3].toInt() and 0xFF)
            val rdLength = ((buf[offset + 8].toInt() and 0xFF) shl 8) or (buf[offset + 9].toInt() and 0xFF)
            offset += 10
            if (offset + rdLength > length) return null
            if (type == 1 && clazz == 1 && rdLength == 4) {
                return buf.copyOfRange(offset, offset + 4)
            }
            offset += rdLength
        }
        return null
    }

    private fun skipDnsName(buf: ByteArray, startOffset: Int, length: Int): Int {
        var pos = startOffset
        var safety = 0
        while (pos < length && safety++ < 64) {
            val len = buf[pos].toInt() and 0xFF
            if (len == 0) {
                return pos + 1
            }
            if ((len and 0xC0) == 0xC0) {
                // Compression pointer (2 bytes)
                return if (pos + 2 <= length) pos + 2 else -1
            }
            pos += 1 + len
        }
        return -1
    }

    private fun measureTcpConnectMs(target: InetSocketAddress, timeoutMs: Int): Double? {
        return try {
            Socket().use { socket ->
                val startNs = SystemClock.elapsedRealtimeNanos()
                socket.connect(target, timeoutMs)
                val elapsedMs = (SystemClock.elapsedRealtimeNanos() - startNs) / 1_000_000.0
                elapsedMs.coerceAtLeast(1.0)
            }
        } catch (_: Exception) {
            null
        }
    }
}
