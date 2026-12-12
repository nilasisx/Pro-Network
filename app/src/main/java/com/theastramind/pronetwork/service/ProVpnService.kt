package com.theastramind.pronetwork.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.theastramind.pronetwork.MainActivity
import com.theastramind.pronetwork.R
import com.theastramind.pronetwork.data.AppRepository
import com.theastramind.pronetwork.data.DnsRepository
import com.theastramind.pronetwork.data.PreferencesRepository
import com.theastramind.pronetwork.domain.model.FloatingAlertKind
import com.theastramind.pronetwork.domain.model.VpnState
import com.theastramind.pronetwork.domain.model.VpnStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.atomic.AtomicBoolean

class ProVpnService : VpnService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    private val isShuttingDown = AtomicBoolean(false)

    @Volatile
    private var vpnInterface: ParcelFileDescriptor? = null

    @Volatile
    private var packetReaderJob: Job? = null

    @Volatile
    private var startJob: Job? = null

    private lateinit var preferencesRepository: PreferencesRepository
    private lateinit var appRepository: AppRepository
    private val dnsRepository = DnsRepository()
    private val tunWriteLock = Any()

    override fun onCreate() {
        super.onCreate()
        activeInstance = this
        preferencesRepository = PreferencesRepository(applicationContext)
        appRepository = AppRepository(applicationContext)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (action == null || action == ACTION_STOP) {
            stopVpnAndSelf(preserveError = false)
            return START_NOT_STICKY
        }

        if (action == ACTION_START || action == ACTION_REFRESH) {
            isShuttingDown.set(false)
            // Satisfy foreground service contract immediately before asynchronous setup
            startForegroundCompat(buildNotification(emptyList()))

            VpnStateHolder.update(
                VpnStateHolder.state.value.copy(
                    status = VpnStatus.STARTING,
                    errorMessage = null
                )
            )

            startJob?.cancel()
            startJob = serviceScope.launch {
                setupAndRunTunnel()
            }
        }

        return START_NOT_STICKY
    }

    private suspend fun setupAndRunTunnel() {
        if (prepare(this) != null) {
            VpnStateHolder.update(
                VpnState(
                    status = VpnStatus.ERROR,
                    errorMessage = "VPN permission is required to activate the local firewall."
                )
            )
            stopVpnAndSelf(preserveError = true)
            return
        }

        val prefs = preferencesRepository.getSnapshot()
        val enabledPackages = prefs.enabledPriorityPackages.toList()
        val appLabels = appRepository.resolveAppLabels(enabledPackages)
        val customDnsServers = dnsRepository.resolveDnsServers(prefs.dnsSelection)

        val newTun = try {
            buildTunnelInterface(enabledPackages, customDnsServers)
        } catch (e: Exception) {
            VpnStateHolder.update(
                VpnState(
                    status = VpnStatus.ERROR,
                    errorMessage = e.message ?: "Unable to establish local firewall tunnel."
                )
            )
            stopVpnAndSelf(preserveError = true)
            return
        }

        if (newTun == null) {
            VpnStateHolder.update(
                VpnState(
                    status = VpnStatus.ERROR,
                    errorMessage = "System declined VPN tunnel creation."
                )
            )
            stopVpnAndSelf(preserveError = true)
            return
        }

        val activeNow = currentCoroutineContext().isActive
        synchronized(lock) {
            if (!activeNow || isShuttingDown.get()) {
                closeTunnelQuietly(newTun)
                return
            }
            packetReaderJob?.cancel()
            packetReaderJob = null
            closeTunnelQuietly(vpnInterface)
            vpnInterface = newTun
            VpnStateHolder.isServiceRunning.set(true)
        }

        startForegroundCompat(buildNotification(appLabels))
        VpnStateHolder.update(
            VpnState(
                status = VpnStatus.ACTIVE,
                activePackages = enabledPackages,
                activeAppNames = appLabels,
                blockedPackets = 0L,
                errorMessage = null
            )
        )
        ProTileService.requestTileUpdate(this)

        if (prefs.floatingAlertsEnabled) {
            val activeLabel = appLabels.firstOrNull() ?: "Local Firewall"
            FloatingAlertBus.post(
                FloatingAlertKind.OPTIMIZER_ACTIVE,
                "Pro Network Active • $activeLabel"
            )
        }

        startPacketBlackholeLoop(newTun, customDnsServers)
    }

    private fun buildTunnelInterface(
        priorityPackages: List<String>,
        customDnsServers: List<String>
    ): ParcelFileDescriptor? {
        val builder = Builder()
            .setSession("Pro Network Local Firewall")
            .setMtu(1500)
            .addAddress("10.0.0.1", 32)
            .addRoute("0.0.0.0", 0)
            .setBlocking(true)

        for (dns in customDnsServers) {
            try {
                builder.addDnsServer(dns)
            } catch (_: Exception) {
            }
        }

        try {
            builder.addAddress("fd00:1::1", 128)
            builder.addRoute("::", 0)
        } catch (_: Exception) {
            // Some devices/emulators disable IPv6; IPv4 blackhole continues safely.
        }

        // Always bypass Pro Network itself so UI & system controls remain unaffected
        try {
            builder.addDisallowedApplication(packageName)
        } catch (_: PackageManager.NameNotFoundException) {
        }

        // Bypass essential Android telephony, IMS, and GMS services
        for (sysPkg in SYSTEM_WHITELIST_PACKAGES) {
            try {
                builder.addDisallowedApplication(sysPkg)
            } catch (_: PackageManager.NameNotFoundException) {
            }
        }

        // Zero-detour bypass for user-selected priority apps/games
        for (pkg in priorityPackages) {
            try {
                builder.addDisallowedApplication(pkg)
            } catch (_: PackageManager.NameNotFoundException) {
            }
        }

        return builder.establish()
    }

    private fun startPacketBlackholeLoop(
        tun: ParcelFileDescriptor,
        customDnsServers: List<String>
    ) {
        val allowedDnsSet = customDnsServers.toHashSet()
        packetReaderJob = serviceScope.launch(Dispatchers.IO) {
            val buffer = ByteArray(32767)
            var droppedCount = 0L
            var lastUiUpdateMs = SystemClock.elapsedRealtime()

            try {
                FileInputStream(tun.fileDescriptor).use { input ->
                    val output = if (allowedDnsSet.isNotEmpty()) {
                        FileOutputStream(tun.fileDescriptor)
                    } else {
                        null
                    }
                    try {
                        while (isActive) {
                            val bytesRead = input.read(buffer)
                            if (bytesRead < 0) break
                            if (bytesRead > 0) {
                                if (output != null && tryForwardCustomDns(buffer, bytesRead, allowedDnsSet, output)) {
                                    continue
                                }
                                droppedCount++
                                val now = SystemClock.elapsedRealtime()
                                if (now - lastUiUpdateMs >= 750L) {
                                    lastUiUpdateMs = now
                                    VpnStateHolder.updateBlockedPackets(droppedCount)
                                }
                            }
                        }
                    } finally {
                        try {
                            output?.close()
                        } catch (_: Exception) {
                        }
                    }
                }
            } catch (_: IOException) {
                // Expected when ParcelFileDescriptor is closed during teardown
            } catch (_: Exception) {
            }
        }
    }

    private fun tryForwardCustomDns(
        packet: ByteArray,
        length: Int,
        allowedDnsSet: Set<String>,
        tunOut: FileOutputStream
    ): Boolean {
        if (length < 28) return false
        val version = (packet[0].toInt() ushr 4) and 0x0F
        if (version != 4) return false
        val ihl = (packet[0].toInt() and 0x0F) * 4
        if (ihl < 20 || length <= ihl + 8) return false
        val proto = packet[9].toInt() and 0xFF
        if (proto != 17) return false // UDP

        val dstPort = ((packet[ihl + 2].toInt() and 0xFF) shl 8) or (packet[ihl + 3].toInt() and 0xFF)
        if (dstPort != 53) return false

        val dstIpStr = "${packet[16].toInt() and 0xFF}.${packet[17].toInt() and 0xFF}." +
            "${packet[18].toInt() and 0xFF}.${packet[19].toInt() and 0xFF}"
        if (dstIpStr !in allowedDnsSet) return false

        val packetCopy = packet.copyOf(length)
        serviceScope.launch(Dispatchers.IO) {
            forwardDnsUdpPacket(packetCopy, ihl, length, tunOut)
        }
        return true
    }

    private fun forwardDnsUdpPacket(
        req: ByteArray,
        ihl: Int,
        length: Int,
        tunOut: FileOutputStream
    ) {
        try {
            val payloadOffset = ihl + 8
            val payloadLen = length - payloadOffset
            if (payloadLen <= 0) return

            val dstIpBytes = req.copyOfRange(16, 20)
            val serverAddr = InetAddress.getByAddress(dstIpBytes)

            DatagramSocket().use { socket ->
                if (!protect(socket)) return
                socket.soTimeout = 1500
                socket.send(DatagramPacket(req, payloadOffset, payloadLen, serverAddr, 53))

                val recvBuf = ByteArray(4096)
                val recvPacket = DatagramPacket(recvBuf, recvBuf.size)
                socket.receive(recvPacket)

                val respLen = recvPacket.length
                val udpLen = 8 + respLen
                val totalLen = 20 + udpLen
                val resp = ByteArray(totalLen)

                // IPv4 header
                resp[0] = 0x45.toByte()
                resp[1] = 0x00
                resp[2] = ((totalLen ushr 8) and 0xFF).toByte()
                resp[3] = (totalLen and 0xFF).toByte()
                resp[4] = 0
                resp[5] = 0
                resp[6] = 0x40.toByte()
                resp[7] = 0
                resp[8] = 64.toByte() // TTL
                resp[9] = 17.toByte() // UDP
                // Swap src & dst IPv4
                System.arraycopy(req, 16, resp, 12, 4)
                System.arraycopy(req, 12, resp, 16, 4)
                val ipChecksum = computeIpv4Checksum(resp, 20)
                resp[10] = ((ipChecksum ushr 8) and 0xFF).toByte()
                resp[11] = (ipChecksum and 0xFF).toByte()

                // UDP header (swap ports, checksum 0 is valid for IPv4)
                resp[20] = req[ihl + 2]
                resp[21] = req[ihl + 3]
                resp[22] = req[ihl]
                resp[23] = req[ihl + 1]
                resp[24] = ((udpLen ushr 8) and 0xFF).toByte()
                resp[25] = (udpLen and 0xFF).toByte()
                resp[26] = 0
                resp[27] = 0

                System.arraycopy(recvBuf, 0, resp, 28, respLen)

                synchronized(tunWriteLock) {
                    if (VpnStateHolder.isServiceRunning.get() && !isShuttingDown.get()) {
                        tunOut.write(resp)
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun computeIpv4Checksum(header: ByteArray, length: Int): Int {
        var sum = 0
        var i = 0
        while (i < length) {
            if (i != 10) {
                val word = ((header[i].toInt() and 0xFF) shl 8) or (header[i + 1].toInt() and 0xFF)
                sum += word
                while (sum > 0xFFFF) {
                    sum = (sum and 0xFFFF) + (sum ushr 16)
                }
            }
            i += 2
        }
        return sum.inv() and 0xFFFF
    }

    override fun onRevoke() {
        stopVpnAndSelf(preserveError = false)
        super.onRevoke()
    }

    override fun onDestroy() {
        if (activeInstance === this) {
            activeInstance = null
        }
        isShuttingDown.set(true)
        teardownTunnel(preserveError = VpnStateHolder.state.value.status == VpnStatus.ERROR)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        serviceScope.cancel()
        super.onDestroy()
    }

    fun requestImmediateStop() {
        stopVpnAndSelf(preserveError = false)
    }

    private fun stopVpnAndSelf(preserveError: Boolean) {
        isShuttingDown.set(true)
        teardownTunnel(preserveError)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun teardownTunnel(preserveError: Boolean) {
        startJob?.cancel()
        startJob = null

        synchronized(lock) {
            VpnStateHolder.isServiceRunning.set(false)
            packetReaderJob?.cancel()
            packetReaderJob = null
            // Closing ParcelFileDescriptor unblocks FileInputStream.read() immediately
            // and instructs the kernel to remove TUN routes right away.
            closeTunnelQuietly(vpnInterface)
            vpnInterface = null
        }

        if (!preserveError) {
            VpnStateHolder.update(VpnState(status = VpnStatus.OFF))
        }
        ProTileService.requestTileUpdate(this)
    }

    private fun closeTunnelQuietly(pfd: ParcelFileDescriptor?) {
        if (pfd != null) {
            try {
                pfd.close()
            } catch (_: Exception) {
            }
        }
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Pro Network Firewall",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows when local background traffic blocking is active."
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(activeAppNames: List<String>): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val disconnectIntent = PendingIntent.getBroadcast(
            this,
            1,
            Intent(this, VpnActionReceiver::class.java).apply {
                action = VpnActionReceiver.ACTION_DISCONNECT_VPN
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val contentText = when {
            activeAppNames.isEmpty() -> "Local firewall active • Background traffic blocked"
            activeAppNames.size == 1 -> "Prioritizing ${activeAppNames.first()} • Background blocked"
            else -> "Prioritizing ${activeAppNames.first()} + ${activeAppNames.size - 1} more"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_vpn_notification)
            .setContentTitle("Pro Network Optimizer Active")
            .setContentText(contentText)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppIntent)
            .addAction(0, "Disconnect", disconnectIntent)
            .build()
    }

    companion object {
        @Volatile
        var activeInstance: ProVpnService? = null
            private set

        const val ACTION_START = "com.theastramind.pronetwork.action.START_VPN"
        const val ACTION_STOP = "com.theastramind.pronetwork.action.STOP_VPN"
        const val ACTION_REFRESH = "com.theastramind.pronetwork.action.REFRESH_VPN"

        private const val CHANNEL_ID = "pro_network_vpn_channel"
        private const val NOTIFICATION_ID = 1001

        private val SYSTEM_WHITELIST_PACKAGES = listOf(
            "com.android.phone",
            "com.google.android.gms",
            "com.android.ims",
            "com.google.android.ims",
            "com.android.providers.telephony",
            "com.android.mms.service",
            "com.android.server.telecom",
            "com.android.systemui"
        )
    }
}
