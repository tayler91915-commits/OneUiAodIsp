package com.custom.oneuiaod

import android.content.*
import android.content.res.ColorStateList
import android.graphics.*
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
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
import kotlin.math.abs
import kotlin.random.Random

class AodActivity : AppCompatActivity(), SensorEventListener {

    private lateinit var aodContainer: LinearLayout
    private lateinit var clockWrapper: FrameLayout
    private lateinit var pocketOverlay: View
    private lateinit var llNotificationIcons: LinearLayout
    private lateinit var llMusicPlayer: LinearLayout
    private lateinit var ivAlbumArt: ImageView
    private lateinit var tvTrackTitle: TextView
    private lateinit var tvTrackArtist: TextView
    private lateinit var btnPrevTrack: ImageView
    private lateinit var btnPlayPause: ImageView
    private lateinit var btnNextTrack: ImageView
    private lateinit var batteryView: TextView

    private lateinit var playIconDrawable: Drawable
    private lateinit var pauseIconDrawable: Drawable
    private var activeAnimatedDrawable: AnimatedImageDrawable? = null
    private var artSizePx = 0
    private var lastIsPlaying: Boolean? = null
    private var lastTrackKey: String? = null
    private var lastHasArt = false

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
                val dx = Random.nextInt(-25, 26).toFloat()
                val dy = Random.nextInt(-35, 36).toFloat()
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

        val isPreview = intent.getBooleanExtra("is_preview", false)
        val prefs = getSharedPreferences("aod_prefs", MODE_PRIVATE)

        val style = prefs.getString("style", "oneui") ?: "oneui"
        val clockFont = prefs.getString("clock_font", "sans") ?: "sans"
        val clockWeight = prefs.getInt("clock_weight", 400)
        val clockSize = prefs.getInt("clock_size", 78).toFloat()
        val stretchX = prefs.getInt("clock_stretch_x", 100) / 100f
        val stretchY = prefs.getInt("clock_stretch_y", 100) / 100f
        val posX = prefs.getInt("clock_pos_x", 50).coerceIn(0, 100)
        val posY = prefs.getInt("clock_pos_y", 50).coerceIn(0, 100)

        val colorHex = prefs.getString("color", "#3E91FF") ?: "#3E91FF"
        val customText = prefs.getString("custom_text", "") ?: ""
        val brightness = prefs.getInt("brightness", 45)

        burnInProtection = prefs.getBoolean("burn_in", true) && !isPreview
        autoUnlock = prefs.getBoolean("auto_unlock", true)
        pocketMode = prefs.getBoolean("pocket_mode", true) && !isPreview
        showMusicPlayer = prefs.getBoolean("music_player", true)
        showNotifications = prefs.getBoolean("notifications", true)

        val hasImage = prefs.getBoolean("has_image", false)
        val imageMode = prefs.getString("image_mode", "sticker") ?: "sticker"
        val imageAlpha = prefs.getInt("image_alpha", 75)

        accentColor = try {
            Color.parseColor(colorHex)
        } catch (_: Exception) {
            Color.parseColor("#3E91FF")
        }
        baseBrightness = (brightness / 100f).coerceIn(0.05f, 1.0f)

        window.attributes = window.attributes.apply {
            screenBrightness = baseBrightness
        }

        aodContainer = findViewById(R.id.aodContainer)
        clockWrapper = findViewById(R.id.clockWrapper)
        pocketOverlay = findViewById(R.id.pocketOverlay)
        llNotificationIcons = findViewById(R.id.llNotificationIcons)
        llMusicPlayer = findViewById(R.id.llMusicPlayer)
        ivAlbumArt = findViewById(R.id.ivAlbumArt)
        tvTrackTitle = findViewById(R.id.tvTrackTitle)
        tvTrackArtist = findViewById(R.id.tvTrackArtist)
        btnPrevTrack = findViewById(R.id.btnPrevTrack)
        btnPlayPause = findViewById(R.id.btnPlayPause)
        btnNextTrack = findViewById(R.id.btnNextTrack)
        batteryView = findViewById(R.id.aodBattery)

        val bgImage = findViewById<ImageView>(R.id.aodBgImage)
        val stickerImage = findViewById<ImageView>(R.id.aodStickerImage)
        val clock = findViewById<CustomClockView>(R.id.aodClock)
        val analogClock = findViewById<AnalogClockView>(R.id.aodAnalogClock)
        val dateView = findViewById<TextView>(R.id.aodDate)
        val customTextView = findViewById<TextView>(R.id.aodCustomText)
        val edgeBorder = findViewById<View>(R.id.edgeBorder)
        val tvExitHint = findViewById<TextView>(R.id.tvExitHint)

        setupMusicPlayerStyle()

        // Картинка или живой GIF (с учётом расширения и безопасного декодирования)
        val savedExt = prefs.getString("media_ext", null)
        val mediaFile = listOfNotNull(
            savedExt?.let { File(filesDir, "aod_custom_media.$it") },
            File(filesDir, "aod_custom_media.gif"),
            File(filesDir, "aod_custom_media")
        ).firstOrNull { it.exists() && it.length() > 0L }

        if (hasImage && mediaFile != null) {
            val targetView = if (imageMode == "wallpaper") bgImage else stickerImage
            val alphaFloat = (imageAlpha / 100f).coerceIn(0.15f, 1.0f)
            try {
                val source = ImageDecoder.createSource(mediaFile)
                val drawable = ImageDecoder.decodeDrawable(source) { decoder, info, _ ->
                    if (!info.isAnimated) {
                        val maxSide = 1080
                        val w = info.size.width
                        val h = info.size.height
                        if (w > maxSide || h > maxSide) {
                            val scale = maxSide.toFloat() / maxOf(w, h)
                            decoder.setTargetSize((w * scale).toInt(), (h * scale).toInt())
                        }
                    } else if (info.size.width > 1200 || info.size.height > 1200) {
                        decoder.setTargetSampleSize(2)
                    }
                }
                targetView.alpha = alphaFloat
                targetView.visibility = View.VISIBLE
                targetView.setImageDrawable(drawable)
                if (drawable is AnimatedImageDrawable) {
                    drawable.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                    activeAnimatedDrawable = drawable
                    targetView.post { drawable.start() }
                }
            } catch (_: Exception) {
                val bmp = BitmapFactory.decodeFile(mediaFile.absolutePath)
                if (bmp != null) {
                    targetView.alpha = alphaFloat
                    targetView.visibility = View.VISIBLE
                    targetView.setImageBitmap(bmp)
                }
            }
        }

        // Настройка часов (шрифт, толщина, растяжение, цвет)
        if (style == "analog") {
            clock.visibility = View.GONE
            analogClock.visibility = View.VISIBLE
            analogClock.accentColor = accentColor
            val analogPx = ((clockSize * 2.65f) * resources.displayMetrics.density).toInt()
            analogClock.layoutParams = FrameLayout.LayoutParams(analogPx, analogPx, Gravity.CENTER)
            analogClock.scaleX = stretchX
            analogClock.scaleY = stretchY
        } else {
            clock.visibility = View.VISIBLE
            analogClock.visibility = View.GONE
            val isVertical = style == "oneui"
            val isNeon = style == "neon"
            clock.applyConfig(
                fontStyle = clockFont,
                fontWeight = clockWeight,
                clockSizeSp = clockSize,
                stretchX = stretchX,
                stretchY = stretchY,
                isVertical = isVertical,
                accentColor = accentColor,
                enableNeonGlow = isNeon
            )
            if (isNeon) {
                edgeBorder.visibility = View.VISIBLE
                edgeBorder.background = GradientDrawable().apply {
                    setColor(Color.TRANSPARENT)
                    setStroke(10, accentColor)
                    cornerRadius = 64f
                }
            }
        }

        // Применение сохранённой позиции часов на экране
        val dm = resources.displayMetrics
        val maxDx = dm.widthPixels * 0.36f
        val maxDy = dm.heightPixels * 0.36f
        clockWrapper.translationX = ((posX - 50) / 50f) * maxDx
        clockWrapper.translationY = ((posY - 50) / 50f) * maxDy

        val sdf = SimpleDateFormat("EEE, d MMM", Locale("ru"))
        dateView.text = sdf.format(Date()).replaceFirstChar { it.uppercase() }

        if (customText.isNotEmpty()) {
            customTextView.text = customText
            customTextView.visibility = View.VISIBLE
        }

        // Кнопки мини-плеера
        btnPrevTrack.setOnClickListener {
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
        btnNextTrack.setOnClickListener {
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

        // В режиме предпросмотра часы можно перетаскивать пальцем куда угодно
        if (isPreview) {
            tvExitHint.text = "Перетащи часы пальцем • Двойной тап — выход"
            var downRawX = 0f
            var downRawY = 0f
            var startTx = 0f
            var startTy = 0f
            var moved = false

            clockWrapper.setOnTouchListener { v, event ->
                detector.onTouchEvent(event)
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downRawX = event.rawX
                        downRawY = event.rawY
                        startTx = v.translationX
                        startTy = v.translationY
                        moved = false
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = event.rawX - downRawX
                        val dy = event.rawY - downRawY
                        if (abs(dx) > 8f || abs(dy) > 8f) moved = true
                        v.translationX = (startTx + dx).coerceIn(-maxDx, maxDx)
                        v.translationY = (startTy + dy).coerceIn(-maxDy, maxDy)
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        if (moved) {
                            val newPosX = (50 + (v.translationX / maxDx) * 50f).toInt().coerceIn(0, 100)
                            val newPosY = (50 + (v.translationY / maxDy) * 50f).toInt().coerceIn(0, 100)
                            prefs.edit()
                                .putInt("clock_pos_x", newPosX)
                                .putInt("clock_pos_y", newPosY)
                                .apply()
                        }
                        true
                    }
                    else -> false
                }
            }
        }

        handler.postDelayed(burnInRunnable, 60_000L)
        handler.post(mediaRefreshRunnable)
    }

    private fun setupMusicPlayerStyle() {
        val density = resources.displayMetrics.density

        llMusicPlayer.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 24f * density
            setColor(Color.parseColor("#661E1E28"))
            setStroke((1f * density).toInt(), Color.parseColor("#33FFFFFF"))
        }

        val artRadiusPx = 12f * density
        artSizePx = (48 * density).toInt()
        ivAlbumArt.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = artRadiusPx
            setColor(Color.parseColor("#26FFFFFF"))
            setStroke((1f * density).toInt(), Color.parseColor("#28FFFFFF"))
        }
        ivAlbumArt.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, artRadiusPx)
            }
        }
        ivAlbumArt.clipToOutline = true

        val lum = (0.299 * Color.red(accentColor) +
            0.587 * Color.green(accentColor) +
            0.114 * Color.blue(accentColor)) / 255.0
        val iconOnAccent = if (lum > 0.72) Color.parseColor("#111115") else Color.WHITE
        val centerRippleColor = if (lum > 0.72) Color.parseColor("#33000000") else Color.parseColor("#44FFFFFF")

        val sideIconSize = (24 * density).toInt()
        val mainIconSize = (28 * density).toInt()

        btnPrevTrack.background = createCircularRipple(Color.parseColor("#1DFFFFFF"), Color.parseColor("#40FFFFFF"))
        btnPrevTrack.setImageDrawable(createMediaIconDrawable("prev", Color.parseColor("#F0FFFFFF"), sideIconSize))

        btnNextTrack.background = createCircularRipple(Color.parseColor("#1DFFFFFF"), Color.parseColor("#40FFFFFF"))
        btnNextTrack.setImageDrawable(createMediaIconDrawable("next", Color.parseColor("#F0FFFFFF"), sideIconSize))

        btnPlayPause.background = createCircularRipple(accentColor, centerRippleColor)
        playIconDrawable = createMediaIconDrawable("play", iconOnAccent, mainIconSize)
        pauseIconDrawable = createMediaIconDrawable("pause", iconOnAccent, mainIconSize)
        btnPlayPause.setImageDrawable(playIconDrawable)
    }

    private fun createCircularRipple(fillColor: Int, rippleColor: Int): Drawable {
        val content = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(fillColor)
        }
        val mask = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.WHITE)
        }
        return RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask)
    }

    private fun createMediaIconDrawable(type: String, tintColor: Int, sizePx: Int): Drawable {
        return object : Drawable() {
            private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = tintColor
                style = Paint.Style.FILL
            }
            private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = tintColor
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
            }

            override fun getIntrinsicWidth(): Int = sizePx
            override fun getIntrinsicHeight(): Int = sizePx

            override fun draw(canvas: Canvas) {
                val b = bounds
                val w = b.width().toFloat()
                val h = b.height().toFloat()
                if (w <= 0f || h <= 0f) return
                val cx = b.left + w / 2f
                val cy = b.top + h / 2f

                when (type) {
                    "play" -> {
                        val path = Path().apply {
                            moveTo(cx - w * 0.16f, cy - h * 0.26f)
                            lineTo(cx + w * 0.26f, cy)
                            lineTo(cx - w * 0.16f, cy + h * 0.26f)
                            close()
                        }
                        paint.pathEffect = CornerPathEffect(w * 0.06f)
                        canvas.drawPath(path, paint)
                        paint.pathEffect = null
                    }
                    "pause" -> {
                        paint.pathEffect = null
                        val barW = w * 0.15f
                        val barH = h * 0.46f
                        val gap = w * 0.08f
                        val r = barW * 0.48f
                        canvas.drawRoundRect(
                            cx - gap - barW, cy - barH / 2f,
                            cx - gap, cy + barH / 2f,
                            r, r, paint
                        )
                        canvas.drawRoundRect(
                            cx + gap, cy - barH / 2f,
                            cx + gap + barW, cy + barH / 2f,
                            r, r, paint
                        )
                    }
                    "prev" -> {
                        val barW = w * 0.095f
                        val barH = h * 0.42f
                        val barX = cx - w * 0.26f
                        canvas.drawRoundRect(
                            barX, cy - barH / 2f,
                            barX + barW, cy + barH / 2f,
                            barW / 2f, barW / 2f, paint
                        )
                        val path = Path().apply {
                            moveTo(cx + w * 0.24f, cy - h * 0.21f)
                            lineTo(barX + barW + w * 0.02f, cy)
                            lineTo(cx + w * 0.24f, cy + h * 0.21f)
                            close()
                        }
                        paint.pathEffect = CornerPathEffect(w * 0.045f)
                        canvas.drawPath(path, paint)
                        paint.pathEffect = null
                    }
                    "next" -> {
                        val barW = w * 0.095f
                        val barH = h * 0.42f
                        val barRight = cx + w * 0.26f
                        canvas.drawRoundRect(
                            barRight - barW, cy - barH / 2f,
                            barRight, cy + barH / 2f,
                            barW / 2f, barW / 2f, paint
                        )
                        val path = Path().apply {
                            moveTo(cx - w * 0.24f, cy - h * 0.21f)
                            lineTo(barRight - barW - w * 0.02f, cy)
                            lineTo(cx - w * 0.24f, cy + h * 0.21f)
                            close()
                        }
                        paint.pathEffect = CornerPathEffect(w * 0.045f)
                        canvas.drawPath(path, paint)
                        paint.pathEffect = null
                    }
                    "note" -> {
                        strokePaint.strokeWidth = w * 0.08f
                        val stemX = cx + w * 0.08f
                        canvas.drawLine(stemX, cy + h * 0.16f, stemX, cy - h * 0.22f, strokePaint)
                        canvas.drawLine(stemX, cy - h * 0.22f, cx + w * 0.24f, cy - h * 0.12f, strokePaint)
                        canvas.drawCircle(cx - w * 0.03f, cy + h * 0.16f, w * 0.12f, paint)
                    }
                }
            }

            override fun setAlpha(alpha: Int) {
                paint.alpha = alpha
                strokePaint.alpha = alpha
            }

            override fun setColorFilter(colorFilter: ColorFilter?) {
                paint.colorFilter = colorFilter
                strokePaint.colorFilter = colorFilter
            }

            @Deprecated("Deprecated in Java")
            override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
        }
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
                if (isPlaying != lastIsPlaying) {
                    btnPlayPause.setImageDrawable(if (isPlaying) pauseIconDrawable else playIconDrawable)
                    lastIsPlaying = isPlaying
                }

                val trackKey = "${controller.packageName}|$title|${artist ?: ""}"
                val artBitmap = try {
                    meta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                        ?: meta.getBitmap(MediaMetadata.METADATA_KEY_ART)
                        ?: meta.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
                } catch (_: Exception) {
                    null
                }
                val hasArt = artBitmap != null && !artBitmap.isRecycled

                if (trackKey != lastTrackKey || (hasArt && !lastHasArt)) {
                    if (hasArt) {
                        ivAlbumArt.scaleType = ImageView.ScaleType.CENTER_CROP
                        ivAlbumArt.setImageBitmap(artBitmap)
                    } else {
                        try {
                            val appIcon = packageManager.getApplicationIcon(controller.packageName)
                            ivAlbumArt.scaleType = ImageView.ScaleType.CENTER_CROP
                            ivAlbumArt.setImageDrawable(appIcon)
                        } catch (_: Exception) {
                            ivAlbumArt.scaleType = ImageView.ScaleType.FIT_CENTER
                            val noteSize = (artSizePx * 0.56f).toInt()
                            ivAlbumArt.setImageDrawable(
                                createMediaIconDrawable("note", Color.parseColor("#D0D0DA"), noteSize)
                            )
                        }
                    }
                    lastTrackKey = trackKey
                    lastHasArt = hasArt
                }

                llMusicPlayer.visibility = View.VISIBLE
                return
            }
        }
        llMusicPlayer.visibility = View.GONE
    }

    override fun onResume() {
        super.onResume()
        activeAnimatedDrawable?.start()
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
        activeAnimatedDrawable?.stop()
        activeAnimatedDrawable = null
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
