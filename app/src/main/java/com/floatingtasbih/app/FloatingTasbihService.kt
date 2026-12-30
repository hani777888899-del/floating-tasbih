package com.floatingtasbih.app

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import kotlin.math.abs

class FloatingTasbihService : Service(), SharedPreferences.OnSharedPreferenceChangeListener {

    private lateinit var windowManager: WindowManager
    private lateinit var storage: TasbihStorage
    private lateinit var feedback: SoundAndHaptics

    private var activeView: View? = null
    private var activeParams: WindowManager.LayoutParams? = null
    private var isShowingBubble: Boolean = false
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        storage = TasbihStorage(this)
        feedback = SoundAndHaptics(this)
        storage.prefs.registerOnSharedPreferenceChangeListener(this)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        startForegroundSafely()
        storage.setOverlayRunning(true)

        val wantBubble = storage.isOverlayMinimized()
        if (activeView == null || isShowingBubble != wantBubble) {
            showOverlay(asBubble = wantBubble)
        } else {
            applyStylingAndData()
        }

        return START_STICKY
    }

    override fun onDestroy() {
        storage.prefs.unregisterOnSharedPreferenceChangeListener(this)
        storage.setOverlayRunning(false)
        removeActiveView()
        feedback.release()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        clampActiveViewIntoBounds()
    }

    override fun onSharedPreferenceChanged(prefs: SharedPreferences?, key: String?) {
        mainHandler.post {
            if (activeView == null) return@post
            when (key) {
                TasbihStorage.KEY_OVERLAY_MINIMIZED -> {
                    val wantBubble = storage.isOverlayMinimized()
                    if (wantBubble != isShowingBubble) {
                        showOverlay(asBubble = wantBubble)
                    }
                }
                TasbihStorage.KEY_OVERLAY_SIZE -> {
                    showOverlay(asBubble = isShowingBubble)
                }
                else -> {
                    applyStylingAndData()
                    updateNotification()
                }
            }
        }
    }

    private fun startForegroundSafely() {
        val notification = buildNotification()
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, FloatingTasbihService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val active = storage.getActiveDhikr()
        val count = storage.getCurrentCount(active.id)
        val contentText = if (active.target > 0) {
            "${active.text} — $count / ${active.target}"
        } else {
            "${active.text} — $count"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_tasbih)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(contentText)
            .setContentIntent(openPending)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, getString(R.string.notification_open), openPending)
            .addAction(0, getString(R.string.notification_stop), stopPending)
            .build()
    }

    private fun updateNotification() {
        val nm = getSystemService(NotificationManager::class.java)
        nm?.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun removeActiveView() {
        activeView?.let { view ->
            try {
                windowManager.removeView(view)
            } catch (_: Exception) {
            }
        }
        activeView = null
        activeParams = null
    }

    private fun dp(value: Float): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun showOverlay(asBubble: Boolean) {
        removeActiveView()
        isShowingBubble = asBubble

        val inflater = LayoutInflater.from(this)
        val view = if (asBubble) {
            inflater.inflate(R.layout.overlay_bubble, null)
        } else {
            inflater.inflate(R.layout.overlay_mini_card, null)
        }

        val scale = storage.getOverlaySize().scale
        val widthPx = if (asBubble) dp(72f * scale) else dp(184f * scale)
        val heightPx = WindowManager.LayoutParams.WRAP_CONTENT

        val screenW = resources.displayMetrics.widthPixels
        val screenH = resources.displayMetrics.heightPixels

        val defaultX = if (asBubble) (screenW - widthPx - dp(16f)) else (screenW - widthPx) / 2
        val defaultY = (screenH * 0.28f).toInt()

        val savedX = storage.getOverlayX(asBubble, defaultX).coerceIn(0, (screenW - widthPx).coerceAtLeast(0))
        val savedY = storage.getOverlayY(asBubble, defaultY).coerceIn(0, (screenH - dp(90f)).coerceAtLeast(0))

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            widthPx,
            if (asBubble) dp(72f * scale) else heightPx,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = savedX
            y = savedY
        }

        activeView = view
        activeParams = params

        if (asBubble) {
            bindBubbleInteractions(view, params, scale)
        } else {
            bindCardInteractions(view, params, scale)
        }

        applyStylingAndData()

        try {
            windowManager.addView(view, params)
        } catch (_: Exception) {
            stopSelf()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun bindBubbleInteractions(view: View, params: WindowManager.LayoutParams, scale: Float) {
        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        val bubbleSize = dp(72f * scale)

        // Resize inner views proportionally to overlay size
        val outerRing = view.findViewById<View>(R.id.bubbleOuterRing)
        val core = view.findViewById<View>(R.id.bubbleCore)
        outerRing.layoutParams = outerRing.layoutParams.apply {
            width = dp(68f * scale)
            height = dp(68f * scale)
        }
        core.layoutParams = core.layoutParams.apply {
            width = dp(56f * scale)
            height = dp(56f * scale)
        }

        var initialX = 0
        var initialY = 0
        var downRawX = 0f
        var downRawY = 0f
        var dragging = false
        var longPressTriggered = false

        val longPressRunnable = Runnable {
            if (!dragging) {
                longPressTriggered = true
                storage.setOverlayMinimized(false)
            }
        }

        view.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    downRawX = event.rawX
                    downRawY = event.rawY
                    dragging = false
                    longPressTriggered = false
                    view.animate().scaleX(0.92f).scaleY(0.92f).setDuration(80).start()
                    mainHandler.postDelayed(longPressRunnable, 480)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downRawX).toInt()
                    val dy = (event.rawY - downRawY).toInt()
                    if (!dragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                        dragging = true
                        mainHandler.removeCallbacks(longPressRunnable)
                    }
                    if (dragging) {
                        val screenW = resources.displayMetrics.widthPixels
                        val screenH = resources.displayMetrics.heightPixels
                        params.x = (initialX + dx).coerceIn(0, (screenW - bubbleSize).coerceAtLeast(0))
                        params.y = (initialY + dy).coerceIn(0, (screenH - bubbleSize).coerceAtLeast(0))
                        safeUpdateViewLayout(view, params)
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    mainHandler.removeCallbacks(longPressRunnable)
                    view.animate().scaleX(1f).scaleY(1f).setDuration(110).start()
                    if (dragging) {
                        storage.saveOverlayPosition(params.x, params.y, forBubble = true)
                    } else if (!longPressTriggered && event.actionMasked == MotionEvent.ACTION_UP) {
                        handleIncrement(view)
                    }
                    true
                }
                else -> false
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun bindCardInteractions(view: View, params: WindowManager.LayoutParams, scale: Float) {
        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        val btnClose = view.findViewById<ImageView>(R.id.btnOverlayClose)
        val btnReset = view.findViewById<ImageView>(R.id.btnOverlayReset)
        val btnMinimize = view.findViewById<ImageView>(R.id.btnOverlayMinimize)
        val tvDhikr = view.findViewById<TextView>(R.id.tvOverlayDhikr)
        val btnCountRing = view.findViewById<FrameLayout>(R.id.btnOverlayCountRing)

        // Scale the round tap button slightly with size setting
        val ringSize = dp(76f * scale)
        val coreSize = dp(62f * scale)
        btnCountRing.layoutParams = btnCountRing.layoutParams.apply {
            width = ringSize
            height = ringSize
        }
        view.findViewById<View>(R.id.btnOverlayCountCore).layoutParams =
            view.findViewById<View>(R.id.btnOverlayCountCore).layoutParams.apply {
                width = coreSize
                height = coreSize
            }

        btnClose.setOnClickListener { stopSelf() }
        btnReset.setOnClickListener {
            storage.resetCurrent()
            feedback.performTapFeedback(storage.isVibrationEnabled(), false, false)
        }
        btnMinimize.setOnClickListener {
            storage.setOverlayMinimized(true)
        }
        tvDhikr.setOnClickListener {
            storage.moveDhikr(1)
        }

        // Attach drag listener to shell and header
        attachDragOnlyListener(view, view, params, touchSlop)

        // Tap button: supports quick tap to count AND dragging if user slides it!
        var initialX = 0
        var initialY = 0
        var downRawX = 0f
        var downRawY = 0f
        var dragging = false
        var longPressed = false

        val longPressRunnable = Runnable {
            if (!dragging) {
                longPressed = true
                storage.setOverlayMinimized(true)
            }
        }

        btnCountRing.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    downRawX = event.rawX
                    downRawY = event.rawY
                    dragging = false
                    longPressed = false
                    btnCountRing.animate().scaleX(0.90f).scaleY(0.90f).setDuration(75).start()
                    mainHandler.postDelayed(longPressRunnable, 550)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downRawX).toInt()
                    val dy = (event.rawY - downRawY).toInt()
                    if (!dragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                        dragging = true
                        mainHandler.removeCallbacks(longPressRunnable)
                    }
                    if (dragging) {
                        moveCard(view, params, initialX + dx, initialY + dy)
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    mainHandler.removeCallbacks(longPressRunnable)
                    btnCountRing.animate().scaleX(1f).scaleY(1f).setDuration(110).start()
                    if (dragging) {
                        storage.saveOverlayPosition(params.x, params.y, forBubble = false)
                    } else if (!longPressed && event.actionMasked == MotionEvent.ACTION_UP) {
                        handleIncrement(btnCountRing)
                    }
                    true
                }
                else -> false
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachDragOnlyListener(target: View, rootView: View, params: WindowManager.LayoutParams, touchSlop: Int) {
        var initialX = 0
        var initialY = 0
        var downRawX = 0f
        var downRawY = 0f
        var dragging = false

        target.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    downRawX = event.rawX
                    downRawY = event.rawY
                    dragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downRawX).toInt()
                    val dy = (event.rawY - downRawY).toInt()
                    if (!dragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                        dragging = true
                    }
                    if (dragging) {
                        moveCard(rootView, params, initialX + dx, initialY + dy)
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (dragging) {
                        storage.saveOverlayPosition(params.x, params.y, forBubble = false)
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun moveCard(view: View, params: WindowManager.LayoutParams, targetX: Int, targetY: Int) {
        val screenW = resources.displayMetrics.widthPixels
        val screenH = resources.displayMetrics.heightPixels
        val vWidth = view.width.takeIf { it > 0 } ?: params.width
        val vHeight = view.height.takeIf { it > 0 } ?: dp(200f)
        params.x = targetX.coerceIn(0, (screenW - vWidth).coerceAtLeast(0))
        params.y = targetY.coerceIn(0, (screenH - vHeight).coerceAtLeast(0))
        safeUpdateViewLayout(view, params)
    }

    private fun clampActiveViewIntoBounds() {
        val view = activeView ?: return
        val params = activeParams ?: return
        moveCard(view, params, params.x, params.y)
    }

    private fun safeUpdateViewLayout(view: View, params: WindowManager.LayoutParams) {
        try {
            windowManager.updateViewLayout(view, params)
        } catch (_: Exception) {
        }
    }

    private fun handleIncrement(pulseView: View) {
        val roundCompleted = storage.increment()
        feedback.performTapFeedback(
            vibrationEnabled = storage.isVibrationEnabled(),
            soundEnabled = storage.isSoundEnabled(),
            roundCompleted = roundCompleted
        )
        pulseView.animate()
            .scaleX(if (roundCompleted) 1.12f else 1.05f)
            .scaleY(if (roundCompleted) 1.12f else 1.05f)
            .setDuration(75)
            .withEndAction {
                pulseView.animate().scaleX(1f).scaleY(1f).setDuration(100).start()
            }
            .start()
    }

    private fun applyStylingAndData() {
        val view = activeView ?: return
        val palette = storage.getThemePalette()
        val shape = storage.getCounterShape()
        val opacity = storage.getOverlayOpacity() / 100f
        val active = storage.getActiveDhikr()
        val count = storage.getCurrentCount(active.id)

        view.alpha = opacity

        if (isShowingBubble) {
            val outerRing = view.findViewById<View>(R.id.bubbleOuterRing)
            val core = view.findViewById<View>(R.id.bubbleCore)
            val tvCount = view.findViewById<TextView>(R.id.tvBubbleCount)
            val tvTarget = view.findViewById<TextView>(R.id.tvBubbleTarget)

            outerRing.background = ThemeRenderer.bubbleOuterRing(this, palette, shape)
            core.background = ThemeRenderer.bubbleCore(this, palette, shape)
            tvCount.text = count.toString()
            tvCount.setTextColor(palette.accentBright)
            tvTarget.text = if (active.target > 0) "/${active.target}" else "/∞"
        } else {
            val shell = view.findViewById<LinearLayout>(R.id.overlayCardShell)
            val lcd = view.findViewById<LinearLayout>(R.id.overlayLcdPanel)
            val tvDhikr = view.findViewById<TextView>(R.id.tvOverlayDhikr)
            val tvCount = view.findViewById<TextView>(R.id.tvOverlayCount)
            val tvMeta = view.findViewById<TextView>(R.id.tvOverlayMeta)
            val progress = view.findViewById<ProgressBar>(R.id.overlayProgress)
            val btnRing = view.findViewById<FrameLayout>(R.id.btnOverlayCountRing)
            val btnCore = view.findViewById<View>(R.id.btnOverlayCountCore)
            val tvTapLabel = view.findViewById<TextView>(R.id.tvOverlayTapLabel)
            val btnMinimize = view.findViewById<ImageView>(R.id.btnOverlayMinimize)

            shell.background = ThemeRenderer.deviceShell(this, palette, cornerDp = shape.overlayCornerDp, strokeDp = 1.6f)
            lcd.background = ThemeRenderer.lcdPanel(this, palette, cornerDp = 12f, strokeDp = 1.2f)
            ThemeRenderer.applyProgressBarTheme(this, progress, palette, cornerDp = 4f)
            btnRing.background = ThemeRenderer.counterOuterRing(this, palette, strokeDp = 1.5f)
            btnCore.background = ThemeRenderer.counterCoreButton(this, palette, strokeDp = 1.5f)
            tvTapLabel.setTextColor(palette.buttonText)
            btnMinimize.setColorFilter(palette.accentBright)

            tvDhikr.text = active.text
            tvCount.text = String.format(java.util.Locale.US, "%04d", count)
            tvCount.setTextColor(palette.accentBright)

            if (active.target > 0) {
                tvMeta.text = "$count / ${active.target}"
                progress.max = active.target
                progress.progress = count.coerceAtMost(active.target)
                progress.visibility = View.VISIBLE
            } else {
                tvMeta.text = "مفتوح ∞"
                progress.visibility = View.INVISIBLE
            }
        }
    }

    companion object {
        const val ACTION_START = "com.floatingtasbih.app.ACTION_START"
        const val ACTION_STOP = "com.floatingtasbih.app.ACTION_STOP"
        private const val CHANNEL_ID = "floating_tasbih_channel"
        private const val NOTIFICATION_ID = 1001

        fun start(context: Context) {
            val intent = Intent(context, FloatingTasbihService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, FloatingTasbihService::class.java).apply {
                action = ACTION_STOP
            }
            context.stopService(intent)
        }
    }
}
