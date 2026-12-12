package com.theastramind.pronetwork.service

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.theastramind.pronetwork.domain.model.FloatingAlertEvent
import com.theastramind.pronetwork.domain.model.FloatingAlertKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import java.util.Locale

object FloatingAlertBus {
    val events = MutableSharedFlow<FloatingAlertEvent>(extraBufferCapacity = 8)

    fun post(kind: FloatingAlertKind, message: String) {
        events.tryEmit(FloatingAlertEvent(kind, message))
    }
}

class FloatingAlertService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var windowManager: WindowManager? = null
    private var pillContainer: LinearLayout? = null
    private var dotView: View? = null
    private var messageText: TextView? = null
    private var pillBackground: GradientDrawable? = null
    private var dotDrawable: GradientDrawable? = null
    private var receiverRegistered = false

    private var lastThermalAlertMs = 0L

    private val hideRunnable = Runnable {
        pillContainer?.let { view ->
            view.animate()
                .alpha(0f)
                .setDuration(240L)
                .withEndAction { view.visibility = View.GONE }
                .start()
        }
    }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != Intent.ACTION_BATTERY_CHANGED) return
            val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
            if (tempTenths <= 0) return
            val tempC = tempTenths / 10f
            val now = SystemClock.elapsedRealtime()
            if (tempC >= 41.0f && now - lastThermalAlertMs >= THERMAL_COOLDOWN_MS) {
                lastThermalAlertMs = now
                val formatted = String.format(Locale.US, "%.1f°C • Modem Heat Warning — Ping may fluctuate", tempC)
                showPill(FloatingAlertEvent(FloatingAlertKind.THERMAL, formatted))
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        setupOverlayPill()
        registerBatteryReceiver()
        observeBusEvents()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_NOT_STICKY
    }

    private fun setupOverlayPill() {
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        windowManager = wm

        val padH = dpToPx(14f)
        val padV = dpToPx(9f)
        val radius = dpToPx(24f).toFloat()

        val bg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
            setColor(Color.parseColor("#EB0B1230"))
            setStroke(dpToPx(1.5f), Color.parseColor("#8B35FF"))
        }
        pillBackground = bg

        val dotBg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#21E89A"))
        }
        dotDrawable = dotBg

        val dot = View(this).apply {
            background = dotBg
            val size = dpToPx(8f)
            layoutParams = LinearLayout.LayoutParams(size, size).apply {
                marginEnd = dpToPx(8f)
            }
        }
        dotView = dot

        val text = TextView(this).apply {
            setTextColor(Color.parseColor("#F5F5FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            maxLines = 2
        }
        messageText = text

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = bg
            setPadding(padH, padV, padH, padV)
            elevation = dpToPx(6f).toFloat()
            alpha = 0f
            visibility = View.GONE
            addView(dot)
            addView(text)
        }
        pillContainer = container

        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = getStatusBarOffsetPx() + dpToPx(10f)
        }

        try {
            wm.addView(container, params)
        } catch (_: Exception) {
            stopSelf()
        }
    }

    private fun observeBusEvents() {
        scope.launch {
            FloatingAlertBus.events.collect { event ->
                showPill(event)
            }
        }
    }

    private fun showPill(event: FloatingAlertEvent) {
        val view = pillContainer ?: return
        val accentHex = when (event.kind) {
            FloatingAlertKind.THERMAL -> "#FF5C7A"
            FloatingAlertKind.PING_SPIKE -> "#B68AFF"
            FloatingAlertKind.BAND_DROP -> "#FFB84D"
            FloatingAlertKind.OPTIMIZER_ACTIVE -> "#21E89A"
        }
        val accentColor = Color.parseColor(accentHex)
        pillBackground?.setStroke(dpToPx(1.5f), accentColor)
        dotDrawable?.setColor(accentColor)
        messageText?.text = event.message

        mainHandler.removeCallbacks(hideRunnable)
        view.animate().cancel()
        view.visibility = View.VISIBLE
        view.animate()
            .alpha(1f)
            .setDuration(220L)
            .start()

        mainHandler.postDelayed(hideRunnable, PILL_DISPLAY_DURATION_MS)
    }

    private fun registerBatteryReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        ContextCompat.registerReceiver(
            this,
            batteryReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        receiverRegistered = true
    }

    private fun getStatusBarOffsetPx(): Int {
        val resId = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (resId > 0) resources.getDimensionPixelSize(resId) else dpToPx(28f)
    }

    private fun dpToPx(dp: Float): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp,
            resources.displayMetrics
        ).toInt()
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(hideRunnable)
        scope.cancel()
        if (receiverRegistered) {
            try {
                unregisterReceiver(batteryReceiver)
            } catch (_: Exception) {
            }
            receiverRegistered = false
        }
        pillContainer?.let { view ->
            try {
                windowManager?.removeViewImmediate(view)
            } catch (_: Exception) {
            }
        }
        pillContainer = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.theastramind.pronetwork.action.START_FLOATING_ALERTS"
        const val ACTION_STOP = "com.theastramind.pronetwork.action.STOP_FLOATING_ALERTS"
        private const val PILL_DISPLAY_DURATION_MS = 5_000L
        private const val THERMAL_COOLDOWN_MS = 90_000L

        fun syncServiceState(context: Context, enabled: Boolean) {
            val appCtx = context.applicationContext
            if (enabled && Settings.canDrawOverlays(appCtx)) {
                appCtx.startService(
                    Intent(appCtx, FloatingAlertService::class.java).apply {
                        action = ACTION_START
                    }
                )
            } else {
                appCtx.stopService(Intent(appCtx, FloatingAlertService::class.java))
            }
        }
    }
}
