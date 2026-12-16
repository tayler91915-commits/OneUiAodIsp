package com.custom.oneuiaod

import android.content.*
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Typeface
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.GradientDrawable
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.MediaMetadata
import android.media.session.PlaybackState
import android.os.*
import android.view.*
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import kotlin.random.Random

class AodActivity : AppCompatActivity(), SensorEventListener {

    private lateinit var aodContainer: LinearLayout
    private lateinit var pocketOverlay: View
    private lateinit var llNotificationIcons: LinearLayout
    private lateinit var llMusicPlayer: LinearLayout
    private lateinit var tvTrackTitle: TextView
    private lateinit var tvTrackArtist: TextView
    private lateinit var btnPlayPause: TextView
    private lateinit var batteryView: TextView

    private val handler = Handler(Looper.getMainLooper())
    private var burnInProtection = true
    private var autoUnlock = true
    private var pocketMode = true
    private var showMusicPlayer = true
    private var showNotifications = true
    private var baseBrightness = 0.45f
    private var accentColor = Color.parseColor("#3E91FF")

    private var sensorManager: SensorManager? = null
    private var proximitySensor: Sensor? = null

    private val burnInRunnable = object : Runnable {
        override fun run() {
            if (burnInProtection) {
                val dx = Random.nextInt(-30, 31).toFloat()
                val dy = Random.nextInt(-45, 46).toFloat()
                aodContainer.animate().translationX(dx).translationY(dy).setDuration(800).start()
            }
            handler.postDelayed(this, 60_000L)
        }
    }

    private val mediaRefreshRunnable = object : Runnable {
        override fun run() {
            updateMusicPlayer()
            handler.postDelayed(this, 2_000L)
        }
    }

    private val unlockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_USER_PRESENT && autoUnlock) {
                finish()
            }
        }
    }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_BATTERY_CHANGED) {
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                val pct = if (level >= 0 && scale > 0) (level * 100) / scale else 0
                val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL

                if (isCharging) {
                    batteryView.text = "⚡ Зарядка • $pct%"
                    batteryView.setTextColor(accentColor)
                    if (batteryView.animation == null) {
                        batteryView.animate().alpha(0.45f).setDuration(900)
                            .withEndAction { batteryView.animate().alpha(1f).setDuration(900).start() }
                            .start()
                    }
                } else {
                    batteryView.text = "$pct%"
                    batteryView.setTextColor(Color.parseColor("#8E8E93"))
                    batteryView.alpha = 1f
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }

        setContentView(R.layout.activity_aod)
        hideSystemBars()

        val prefs = getSharedPreferences("aod_prefs", MODE_PRIVATE)
        val style = prefs.getString("style", "oneui") ?: "oneui"
        val colorHex = prefs.getString("color", "#3E91FF") ?: "#3E91FF"
        val customText = prefs.getString("custom_text", "") ?: ""
        val brightness = prefs.getInt("brightness", 45)

        burnInProtection = prefs.getBoolean("burn_in", true)
        autoUnlock = prefs.getBoolean("auto_unlock", true)
        pocketMode = prefs.getBoolean("pocket_mode", true)
        showMusicPlayer = prefs.getBoolean("music_player", true)
        showNotifications = prefs.getBoolean("notifications", true)

        val hasImage = prefs.getBoolean("has_image", false)
        val imageMode = prefs.getString("image_mode", "sticker") ?: "sticker"
        val imageAlpha = prefs.getInt("image_alpha", 75)

        accentColor = Color.parseColor(colorHex)
        baseBrightness = (brightness / 100f).coerceIn(0.05f, 1.0f)

        window.attributes = window.attributes.apply {
            screenBrightness = baseBrightness
        }

        aodContainer = findViewById(R.id.aodContainer)
        pocketOverlay = findViewById(R.id.pocketOverlay)
        llNotificationIcons = findViewById(R.id.llNotificationIcons)
        llMusicPlayer = findViewById(R.id.llMusicPlayer)
        tvTrackTitle = findViewById(R.id.tvTrackTitle)
        tvTrackArtist = findViewById(R.id.tvTrackArtist)
        btnPlayPause = findViewById(R.id.btnPlayPause)
        batteryView = findViewById(R.id.aodBattery)

        val bgImage = findViewById<ImageView>(R.id.aodBgImage)
        val stickerImage = findViewById<ImageView>(R.id.aodStickerImage)
        val clock = findViewById<TextClock>(R.id.aodClock)
        val analogClock = findViewById<AnalogClockView>(R.id.aodAnalogClock)
        val dateView = findViewById<TextView>(R.id.aodDate)
        val customTextView = findViewById<TextView>(R.id.aodCustomText)
        val edgeBorder = findViewById<View>(R.id.edgeBorder)

        btnPlayPause.setTextColor(accentColor)

        val mediaFile = File(filesDir, "aod_custom_media")
        if (hasImage && mediaFile.exists()) {
            try {
                val source = ImageDecoder.createSource(mediaFile)
                val drawable = ImageDecoder.decodeDrawable(source) { decoder, info, _ ->
                    val maxSide = 1080
                    val w = info.size.width
                    val h = info.size.height
                    if (w > maxSide || h > maxSide) {
                        val scale = maxSide.toFloat() / maxOf(w, h)
                        decoder.setTargetSize((w * scale).toInt(), (h * scale).toInt())
                    }
                }
                val alphaFloat = (imageAlpha / 100f).coerceIn(0.15f, 1.0f)
                if (imageMode == "wallpaper") {
                    bgImage.setImageDrawable(drawable)
                    bgImage.alpha = alphaFloat
                    bgImage.visibility = View.VISIBLE
                } else {
                    stickerImage.setImageDrawable(drawable)
                    stickerImage.alpha = alphaFloat
                    stickerImage.visibility = View.VISIBLE
                }
                if (drawable is AnimatedImageDrawable) {
                    drawable.start()
                }
            } catch (_: Exception) {
            }
        }

        clock.setTextColor(accentColor)
        when (style) {
            "minimal" -> {
                clock.format24Hour = "HH:mm"
                clock.format12Hour = "hh:mm"
                clock.textSize = 68f
            }
            "neon" -> {
                clock.format24Hour = "HH:mm"
                clock.format12Hour = "hh:mm"
                clock.textSize = 72f
                clock.setShadowLayer(24f, 0f, 0f, accentColor)
                edgeBorder.visibility = View.VISIBLE
                edgeBorder.background = GradientDrawable().apply {
                    setColor(Color.TRANSPARENT)
                    setStroke(10, accentColor)
                    cornerRadius = 64f
                }
            }
            "analog" -> {
                clock.visibility = View.GONE
                analogClock.visibility = View.VISIBLE
                analogClock.accentColor = accentColor
            }
            "pixel" -> {
                clock.format24Hour = "HH:mm"
                clock.format12Hour = "hh:mm"
                clock.textSize = 66f
                clock.typeface = Typeface.MONOSPACE
                clock.letterSpacing = 0.08f
            }
            else -> {
                clock.format24Hour = "HH\nmm"
                clock.format12Hour = "hh\nmm"
                clock.textSize = 86f
            }
        }

        val sdf = SimpleDateFormat("EEE, d MMM", Locale("ru"))
        dateView.text = sdf.format(Date()).replaceFirstChar { it.uppercase() }

        if (customText.isNotEmpty()) {
            customTextView.text = customText
            customTextView.visibility = View.VISIBLE
        }

        findViewById<TextView>(R.id.btnPrevTrack).setOnClickListener {
            AodNotificationListener.instance?.getActiveMediaController()?.transportControls?.skipToPrevious()
            handler.postDelayed({ updateMusicPlayer() }, 300L)
        }
        btnPlayPause.setOnClickListener {
            val ctrl = AodNotificationListener.instance?.getActiveMediaController()
            if (ctrl?.playbackState?.state == PlaybackState.STATE_PLAYING) {
                ctrl.transportControls.pause()
            } else {
                ctrl?.transportControls?.play()
            }
            handler.postDelayed({ updateMusicPlayer() }, 300L)
        }
        findViewById<TextView>(R.id.btnNextTrack).setOnClickListener {
            AodNotificationListener.instance?.getActiveMediaController()?.transportControls?.skipToNext()
            handler.postDelayed({ updateMusicPlayer() }, 300L)
        }

        AodNotificationListener.onUpdateListener = {
            updateNotificationIcons()
            updateMusicPlayer()
        }
        AodNotificationListener.instance?.refreshNotifications()
        updateNotificationIcons()
        updateMusicPlayer()

        if (pocketMode) {
            sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
            proximitySensor = sensorManager?.getDefaultSensor(Sensor.TYPE_PROXIMITY)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(unlockReceiver, IntentFilter(Intent.ACTION_USER_PRESENT), Context.RECEIVER_EXPORTED)
            registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), Context.RECEIVER_EXPORTED)
        } else {
            registerReceiver(unlockReceiver, IntentFilter(Intent.ACTION_USER_PRESENT))
            registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }

        val detector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                finish()
                return true
            }
        })

        findViewById<FrameLayout>(R.id.rootAod).setOnTouchListener { _, event ->
            detector.onTouchEvent(event)
            true
        }

        handler.postDelayed(burnInRunnable, 60_000L)
        handler.post(mediaRefreshRunnable)
    }

    private fun updateNotificationIcons() {
        if (!showNotifications) {
            llNotificationIcons.visibility = View.GONE
            return
        }
        val pkgs = AodNotificationListener.activePackages
        if (pkgs.isEmpty()) {
            llNotificationIcons.visibility = View.GONE
            return
        }
        llNotificationIcons.removeAllViews()
        val sizePx = (24 * resources.displayMetrics.density).toInt()
        val marginPx = (6 * resources.displayMetrics.density).toInt()

        for (pkg in pkgs) {
            try {
                val icon = packageManager.getApplicationIcon(pkg)
                val iv = ImageView(this).apply {
                    setImageDrawable(icon)
                    layoutParams = LinearLayout.LayoutParams(sizePx, sizePx).apply {
                        setMargins(marginPx, 0, marginPx, 0)
                    }
                }
                llNotificationIcons.addView(iv)
            } catch (_: Exception) {
            }
        }
        llNotificationIcons.visibility = if (llNotificationIcons.childCount > 0) View.VISIBLE else View.GONE
    }

    private fun updateMusicPlayer() {
        if (!showMusicPlayer) {
            llMusicPlayer.visibility = View.GONE
            return
        }
        val controller = AodNotificationListener.instance?.getActiveMediaController()
        val meta = controller?.metadata
        if (controller != null && meta != null) {
            val title = meta.getString(MediaMetadata.METADATA_KEY_TITLE)
            val artist = meta.getString(MediaMetadata.METADATA_KEY_ARTIST)
            if (!title.isNullOrBlank()) {
                tvTrackTitle.text = title
                tvTrackArtist.text = artist ?: ""
                val isPlaying = controller.playbackState?.state == PlaybackState.STATE_PLAYING
                btnPlayPause.text = if (isPlaying) "⏸" else "▶"
                llMusicPlayer.visibility = View.VISIBLE
                return
            }
        }
        llMusicPlayer.visibility = View.GONE
    }

    override fun onResume() {
        super.onResume()
        proximitySensor?.let {
            sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }

    override fun onPause() {
        sensorManager?.unregisterListener(this)
        super.onPause()
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type == Sensor.TYPE_PROXIMITY && pocketMode) {
            val maxRange = proximitySensor?.maximumRange ?: 5f
            val isCovered = event.values[0] < maxRange
            if (isCovered) {
                pocketOverlay.visibility = View.VISIBLE
                window.attributes = window.attributes.apply { screenBrightness = 0.01f }
            } else {
                pocketOverlay.visibility = View.GONE
                window.attributes = window.attributes.apply { screenBrightness = baseBrightness }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(burnInRunnable)
        handler.removeCallbacks(mediaRefreshRunnable)
        AodNotificationListener.onUpdateListener = null
        try {
            unregisterReceiver(unlockReceiver)
            unregisterReceiver(batteryReceiver)
        } catch (_: Exception) {
        }
        super.onDestroy()
    }
}
