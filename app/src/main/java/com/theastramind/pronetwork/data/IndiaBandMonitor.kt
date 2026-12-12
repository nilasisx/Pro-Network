package com.theastramind.pronetwork.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import android.telephony.CellIdentityLte
import android.telephony.CellIdentityNr
import android.telephony.CellInfo
import android.telephony.CellInfoLte
import android.telephony.CellInfoNr
import android.telephony.CellSignalStrengthLte
import android.telephony.CellSignalStrengthNr
import android.telephony.PhoneStateListener
import android.telephony.SubscriptionManager
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.theastramind.pronetwork.domain.model.BandPerformanceTier
import com.theastramind.pronetwork.domain.model.CellularBandInfo
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.roundToInt

class IndiaBandMonitor(private val context: Context) {

    private val baseTelephonyManager =
        context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager

    private val locationManager =
        context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    fun hasFineLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasCoarseLocationOnly(): Boolean {
        val coarseGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return coarseGranted && !hasFineLocationPermission()
    }

    fun isDeviceLocationEnabled(): Boolean {
        val lm = locationManager ?: return true
        return try {
            LocationManagerCompat.isLocationEnabled(lm)
        } catch (_: Exception) {
            true
        }
    }

    private fun activeDataTelephonyManager(): TelephonyManager? {
        val base = baseTelephonyManager ?: return null
        val subId = SubscriptionManager.getDefaultDataSubscriptionId()
        return if (subId != SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
            try {
                base.createForSubscriptionId(subId)
            } catch (_: Exception) {
                base
            }
        } else {
            base
        }
    }

    @SuppressLint("MissingPermission")
    fun observeCellularBand(): Flow<CellularBandInfo> = callbackFlow {
        val tm = activeDataTelephonyManager()
        val hasFine = hasFineLocationPermission()
        val coarseOnly = hasCoarseLocationOnly()
        val gpsEnabled = isDeviceLocationEnabled()

        if (tm == null) {
            trySend(
                CellularBandInfo(
                    hasLocationPermission = hasFine,
                    hasCoarseOnly = coarseOnly,
                    isDeviceLocationEnabled = gpsEnabled
                )
            )
            awaitClose { }
            return@callbackFlow
        }

        val carrier = resolveIndianCarrierName(tm)

        if (!hasFine || !gpsEnabled) {
            trySend(
                CellularBandInfo(
                    hasLocationPermission = hasFine,
                    hasCoarseOnly = coarseOnly,
                    isDeviceLocationEnabled = gpsEnabled,
                    carrierName = carrier
                )
            )
            awaitClose { }
            return@callbackFlow
        }

        fun emitFromCells(cells: List<CellInfo>?) {
            val activeTm = activeDataTelephonyManager() ?: tm
            trySend(
                parseServingCell(
                    cells = cells,
                    hasPermission = true,
                    gpsEnabled = isDeviceLocationEnabled(),
                    carrier = resolveIndianCarrierName(activeTm)
                )
            )
        }

        // 1. Seed immediately from cached allCellInfo
        try {
            emitFromCells(tm.allCellInfo)
        } catch (_: SecurityException) {
            emitFromCells(null)
        }

        val executor = Executors.newSingleThreadExecutor()

        // 2. Actively poll modem cell info on API 29+ every 4s while dashboard is visible
        val pollJob = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            launch {
                while (isActive) {
                    val activeTm = activeDataTelephonyManager() ?: tm
                    try {
                        activeTm.requestCellInfoUpdate(
                            executor,
                            object : TelephonyManager.CellInfoCallback() {
                                override fun onCellInfo(cellInfo: MutableList<CellInfo>) {
                                    emitFromCells(cellInfo)
                                }

                                override fun onError(errorCode: Int, detail: Throwable?) {
                                    try {
                                        emitFromCells(activeTm.allCellInfo)
                                    } catch (_: SecurityException) {
                                    }
                                }
                            }
                        )
                    } catch (_: SecurityException) {
                    } catch (_: Exception) {
                    }
                    delay(4_000L)
                }
            }
        } else {
            null
        }

        // 3. Register real-time CellInfo listener
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val callback = @RequiresApi(Build.VERSION_CODES.S) object :
                TelephonyCallback(), TelephonyCallback.CellInfoListener {
                override fun onCellInfoChanged(cellInfo: MutableList<CellInfo>) {
                    emitFromCells(cellInfo)
                }
            }
            try {
                tm.registerTelephonyCallback(executor, callback)
            } catch (_: SecurityException) {
            }
            awaitClose {
                pollJob?.cancel()
                try {
                    tm.unregisterTelephonyCallback(callback)
                } catch (_: Exception) {
                }
                executor.shutdown()
            }
        } else {
            @Suppress("DEPRECATION")
            val listener = object : PhoneStateListener() {
                @Deprecated("Deprecated in Java")
                override fun onCellInfoChanged(cellInfo: MutableList<CellInfo>?) {
                    emitFromCells(cellInfo)
                }
            }
            try {
                @Suppress("DEPRECATION")
                tm.listen(listener, PhoneStateListener.LISTEN_CELL_INFO)
            } catch (_: SecurityException) {
            }
            awaitClose {
                pollJob?.cancel()
                try {
                    @Suppress("DEPRECATION")
                    tm.listen(listener, PhoneStateListener.LISTEN_NONE)
                } catch (_: Exception) {
                }
                executor.shutdown()
            }
        }
    }.distinctUntilChanged()

    private fun resolveIndianCarrierName(tm: TelephonyManager): String {
        val raw = tm.networkOperatorName.orEmpty().ifBlank { tm.simOperatorName.orEmpty() }.trim()
        if (raw.isEmpty()) return "Cellular"
        val lower = raw.lowercase(Locale.US)
        return when {
            lower.contains("jio") || lower.contains("rjil") -> "Jio"
            lower.contains("airtel") || lower.contains("bharti") -> "Airtel"
            lower.contains("vodafone") || lower.contains("idea") || lower == "vi" || lower.startsWith("vi ") -> "Vi"
            lower.contains("bsnl") || lower.contains("cellone") -> "BSNL"
            else -> raw
        }
    }

    private fun parseServingCell(
        cells: List<CellInfo>?,
        hasPermission: Boolean,
        gpsEnabled: Boolean,
        carrier: String
    ): CellularBandInfo {
        if (!hasPermission || !gpsEnabled || cells.isNullOrEmpty()) {
            return CellularBandInfo(
                hasLocationPermission = hasPermission,
                hasCoarseOnly = hasCoarseLocationOnly(),
                isDeviceLocationEnabled = gpsEnabled,
                carrierName = carrier
            )
        }

        val registered = cells.filter { it.isRegistered }
        if (registered.isEmpty()) {
            return CellularBandInfo(
                hasLocationPermission = true,
                isDeviceLocationEnabled = gpsEnabled,
                carrierName = carrier
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // 1. Registered 5G NR (SA)
            val nrRegistered = registered.filterIsInstance<CellInfoNr>().firstOrNull()
            if (nrRegistered != null) {
                return parseNrCell(nrRegistered, carrier, gpsEnabled, isNsa = false)
            }

            // 2. 5G NSA: registered LTE anchor + active secondary CellInfoNr with valid ssRsrp
            val lteRegistered = registered.filterIsInstance<CellInfoLte>().firstOrNull()
            if (lteRegistered != null) {
                val nrSecondary = cells.filterIsInstance<CellInfoNr>().firstOrNull { nr ->
                    val ss = nr.cellSignalStrength as? CellSignalStrengthNr
                    val id = nr.cellIdentity as? CellIdentityNr
                    val hasSignal = ss != null && ss.ssRsrp != CellInfo.UNAVAILABLE
                    val hasBand = id != null && (
                        (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && id.bands.isNotEmpty()) ||
                            id.nrarfcn != CellInfo.UNAVAILABLE
                        )
                    hasSignal && hasBand
                }
                if (nrSecondary != null) {
                    return parseNrCell(nrSecondary, carrier, gpsEnabled, isNsa = true)
                }
            }
        }

        val lteCell = registered.filterIsInstance<CellInfoLte>().firstOrNull()
        if (lteCell != null) {
            return parseLteCell(lteCell, carrier, gpsEnabled)
        }

        return CellularBandInfo(
            hasLocationPermission = true,
            isDeviceLocationEnabled = gpsEnabled,
            carrierName = carrier
        )
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun parseNrCell(
        cell: CellInfoNr,
        carrier: String,
        gpsEnabled: Boolean,
        isNsa: Boolean
    ): CellularBandInfo {
        val identity = cell.cellIdentity as? CellIdentityNr
        val strength = cell.cellSignalStrength as? CellSignalStrengthNr

        val rsrp = strength?.ssRsrp?.takeIf { it != CellInfo.UNAVAILABLE }
        val sinr = strength?.ssSinr?.takeIf { it != CellInfo.UNAVAILABLE }

        val nrarfcn = identity?.nrarfcn?.takeIf { it != CellInfo.UNAVAILABLE }
        val rawBand = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            identity?.bands?.firstOrNull()
        } else {
            null
        } ?: nrarfcn?.let { inferNrBandFromArfcn(it) }

        val freqMhz = nrarfcn?.let { nrArfcnToMhz(it) }
        val classification = classifyNrBand(rawBand, freqMhz)

        return CellularBandInfo(
            hasLocationPermission = true,
            isDeviceLocationEnabled = gpsEnabled,
            carrierName = carrier,
            generationLabel = if (isNsa) "5G NSA" else "5G",
            bandCode = classification.code,
            frequencyLabel = classification.freqLabel,
            tier = classification.tier,
            rsrpDbm = rsrp,
            sinrDb = sinr,
            isCongested = sinr != null && sinr < 5
        )
    }

    private fun parseLteCell(
        cell: CellInfoLte,
        carrier: String,
        gpsEnabled: Boolean
    ): CellularBandInfo {
        val identity: CellIdentityLte = cell.cellIdentity
        val strength: CellSignalStrengthLte = cell.cellSignalStrength

        val rsrp = strength.rsrp.takeIf { it != CellInfo.UNAVAILABLE }
        val sinr = strength.rssnr.takeIf { it != CellInfo.UNAVAILABLE }

        val earfcn = identity.earfcn.takeIf { it != CellInfo.UNAVAILABLE }
        val rawBand = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            identity.bands.firstOrNull()
        } else {
            null
        } ?: earfcn?.let { inferLteBandFromEarfcn(it) }

        val freqMhz = earfcn?.let { earfcnToMhz(it) }
        val classification = classifyLteBand(rawBand, freqMhz)

        return CellularBandInfo(
            hasLocationPermission = true,
            isDeviceLocationEnabled = gpsEnabled,
            carrierName = carrier,
            generationLabel = "4G",
            bandCode = classification.code,
            frequencyLabel = classification.freqLabel,
            tier = classification.tier,
            rsrpDbm = rsrp,
            sinrDb = sinr,
            isCongested = sinr != null && sinr < 5
        )
    }

    private data class BandClassification(
        val code: String,
        val freqLabel: String,
        val tier: BandPerformanceTier
    )

    private fun classifyNrBand(band: Int?, arfcnFreqMhz: Double?): BandClassification {
        return when (band) {
            258 -> BandClassification("n258", "26 GHz", BandPerformanceTier.ULTRA_FAST_MMWAVE)
            78 -> BandClassification("n78", "3500 MHz", BandPerformanceTier.HIGH_SPEED_CAPACITY)
            40 -> BandClassification("n40", "2300 MHz", BandPerformanceTier.HIGH_SPEED_CAPACITY)
            41 -> BandClassification("n41", "2500 MHz", BandPerformanceTier.HIGH_SPEED_CAPACITY)
            3 -> BandClassification("n3", "1800 MHz", BandPerformanceTier.BALANCED_MID_BAND)
            1 -> BandClassification("n1", "2100 MHz", BandPerformanceTier.BALANCED_MID_BAND)
            28 -> BandClassification("n28", "700 MHz", BandPerformanceTier.COVERAGE_LOW_BAND)
            5 -> BandClassification("n5", "850 MHz", BandPerformanceTier.COVERAGE_LOW_BAND)
            8 -> BandClassification("n8", "900 MHz", BandPerformanceTier.COVERAGE_LOW_BAND)
            71 -> BandClassification("n71", "600 MHz", BandPerformanceTier.COVERAGE_LOW_BAND)
            else -> {
                val code = if (band != null && band > 0) "Band n$band" else "5G NR"
                val freqLabel = formatFreqMhz(arfcnFreqMhz)
                val tier = inferTierByFrequency(arfcnFreqMhz)
                BandClassification(code, freqLabel, tier)
            }
        }
    }

    private fun classifyLteBand(band: Int?, earfcnFreqMhz: Double?): BandClassification {
        return when (band) {
            40 -> BandClassification("B40", "2300 MHz", BandPerformanceTier.HIGH_SPEED_CAPACITY)
            41 -> BandClassification("B41", "2500 MHz", BandPerformanceTier.HIGH_SPEED_CAPACITY)
            3 -> BandClassification("B3", "1800 MHz", BandPerformanceTier.BALANCED_MID_BAND)
            1 -> BandClassification("B1", "2100 MHz", BandPerformanceTier.BALANCED_MID_BAND)
            28 -> BandClassification("B28", "700 MHz", BandPerformanceTier.COVERAGE_LOW_BAND)
            5 -> BandClassification("B5", "850 MHz", BandPerformanceTier.COVERAGE_LOW_BAND)
            8 -> BandClassification("B8", "900 MHz", BandPerformanceTier.COVERAGE_LOW_BAND)
            20 -> BandClassification("B20", "800 MHz", BandPerformanceTier.COVERAGE_LOW_BAND)
            else -> {
                val code = if (band != null && band > 0) "Band B$band" else "4G LTE"
                val freqLabel = formatFreqMhz(earfcnFreqMhz)
                val tier = inferTierByFrequency(earfcnFreqMhz)
                BandClassification(code, freqLabel, tier)
            }
        }
    }

    private fun inferTierByFrequency(freqMhz: Double?): BandPerformanceTier {
        if (freqMhz == null) return BandPerformanceTier.UNKNOWN
        return when {
            freqMhz >= 24000.0 -> BandPerformanceTier.ULTRA_FAST_MMWAVE
            freqMhz >= 2300.0 -> BandPerformanceTier.HIGH_SPEED_CAPACITY
            freqMhz >= 1400.0 -> BandPerformanceTier.BALANCED_MID_BAND
            freqMhz > 0.0 -> BandPerformanceTier.COVERAGE_LOW_BAND
            else -> BandPerformanceTier.UNKNOWN
        }
    }

    private fun formatFreqMhz(freqMhz: Double?): String {
        if (freqMhz == null || freqMhz <= 0.0) return "-- MHz"
        return if (freqMhz >= 10000.0) {
            String.format(Locale.US, "%.1f GHz", freqMhz / 1000.0)
        } else {
            "${freqMhz.roundToInt()} MHz"
        }
    }

    private fun nrArfcnToMhz(nrarfcn: Int): Double? {
        return when (nrarfcn) {
            in 0..599999 -> nrarfcn * 0.005
            in 600000..2016666 -> 3000.0 + (nrarfcn - 600000) * 0.015
            in 2016667..3279165 -> 24250.08 + (nrarfcn - 2016667) * 0.060
            else -> null
        }
    }

    private fun inferNrBandFromArfcn(nrarfcn: Int): Int? {
        return when (nrarfcn) {
            in 620000..653333 -> 78
            in 499200..537999 -> 41
            in 460000..480000 -> 40
            in 422000..434000 -> 1
            in 361000..376000 -> 3
            in 151600..160600 -> 28
            in 173800..178800 -> 5
            in 185000..192000 -> 8
            in 123400..130400 -> 71
            in 2016667..2070832 -> 258
            else -> null
        }
    }

    private data class EarfcnRange(
        val band: Int,
        val fDlLow: Double,
        val nOffsDl: Int,
        val nMax: Int
    )

    private fun earfcnToMhz(earfcn: Int): Double? {
        val range = EARFCN_TABLE.firstOrNull { earfcn in it.nOffsDl..it.nMax } ?: return null
        return range.fDlLow + 0.1 * (earfcn - range.nOffsDl)
    }

    private fun inferLteBandFromEarfcn(earfcn: Int): Int? {
        return EARFCN_TABLE.firstOrNull { earfcn in it.nOffsDl..it.nMax }?.band
    }

    companion object {
        private val EARFCN_TABLE = listOf(
            EarfcnRange(1, 2110.0, 0, 599),
            EarfcnRange(2, 1930.0, 600, 1199),
            EarfcnRange(3, 1805.0, 1200, 1949),
            EarfcnRange(5, 869.0, 2400, 2649),
            EarfcnRange(7, 2620.0, 2750, 3449),
            EarfcnRange(8, 925.0, 3450, 3799),
            EarfcnRange(20, 791.0, 6150, 6449),
            EarfcnRange(28, 758.0, 9210, 9659),
            EarfcnRange(38, 2570.0, 37750, 38249),
            EarfcnRange(40, 2300.0, 38650, 39649),
            EarfcnRange(41, 2496.0, 39650, 41589)
        )
    }
}
