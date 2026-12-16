package com.custom.oneuiaod

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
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

class AodActivity : AppCompatActivity() {

    private lateinit var aodContainer: LinearLayout
    private val shiftHandler = Handler(Looper.getMainLooper())
    private var burnInProtection = true

    private val burnInRunnable = object : Runnable {
        override fun run() {
            if (burnInProtection) {
                val dx = Random.nextInt(-35, 36).toFloat()
                val dy = Random.nextInt(-50, 51).toFloat()
                aodContainer.animate().translationX(dx).translationY(dy).setDuration(800).start()
            }
            shiftHandler.postDelayed(this, 60_000L)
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

        val hasImage = prefs.getBoolean("has_image", false)
        val imageMode = prefs.getString("image_mode", "sticker") ?: "sticker"
        val imageAlpha = prefs.getInt("image_alpha", 65)

        val accentColor = Color.parseColor(colorHex)

        window.attributes = window.attributes.apply {
            screenBrightness = (brightness / 100f).coerceIn(0.05f, 1.0f)
        }

        aodContainer = findViewById(R.id.aodContainer)
        val bgImage = findViewById<ImageView>(R.id.aodBgImage)
        val stickerImage = findViewById<ImageView>(R.id.aodStickerImage)
        val clock = findViewById<TextClock>(R.id.aodClock)
        val dateView = findViewById<TextView>(R.id.aodDate)
        val customTextView = findViewById<TextView>(R.id.aodCustomText)
        val batteryView = findViewById<TextView>(R.id.aodBattery)
        val edgeBorder = findViewById<View>(R.id.edgeBorder)

        val imgFile = File(filesDir, "aod_custom_image.png")
        if (hasImage && imgFile.exists()) {
            val bitmap = BitmapFactory.decodeFile(imgFile.absolutePath)
            val alphaFloat = (imageAlpha / 100f).coerceIn(0.15f, 1.0f)
            if (imageMode == "wallpaper") {
                bgImage.setImageBitmap(bitmap)
                bgImage.alpha = alphaFloat
                bgImage.visibility = View.VISIBLE
            } else {
                stickerImage.setImageBitmap(bitmap)
                stickerImage.alpha = alphaFloat
                stickerImage.visibility = View.VISIBLE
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

        val bm = getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        batteryView.text = "⚡ $pct%"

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

        shiftHandler.postDelayed(burnInRunnable, 60_000L)
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    override fun onDestroy() {
        shiftHandler.removeCallbacks(burnInRunnable)
        super.onDestroy()
    }
}
