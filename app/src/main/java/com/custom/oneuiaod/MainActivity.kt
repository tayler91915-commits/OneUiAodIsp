package com.custom.oneuiaod

import android.content.Intent
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import java.io.File
import java.io.FileOutputStream

class MainActivity : AppCompatActivity() {

    private var isServiceRunning = false
    private lateinit var ivImagePreview: ImageView
    private lateinit var btnRemoveImage: Button
    private lateinit var btnNotifPermission: Button

    private val mediaFileName = "aod_custom_media"

    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            savePickedMedia(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val prefs = getSharedPreferences("aod_prefs", MODE_PRIVATE)

        val btnOverlay = findViewById<Button>(R.id.btnOverlayPermission)
        btnNotifPermission = findViewById(R.id.btnNotifPermission)
        ivImagePreview = findViewById(R.id.ivImagePreview)
        val btnPickImage = findViewById<Button>(R.id.btnPickImage)
        btnRemoveImage = findViewById(R.id.btnRemoveImage)
        val rgImageMode = findViewById<RadioGroup>(R.id.rgImageMode)
        val sbImageAlpha = findViewById<SeekBar>(R.id.sbImageAlpha)
        val tvImageAlphaLabel = findViewById<TextView>(R.id.tvImageAlphaLabel)

        val rgStyle = findViewById<RadioGroup>(R.id.rgStyle)
        val rgColor = findViewById<RadioGroup>(R.id.rgColor)
        val etCustomText = findViewById<EditText>(R.id.etCustomText)
        val sbBrightness = findViewById<SeekBar>(R.id.sbBrightness)
        val tvBrightnessLabel = findViewById<TextView>(R.id.tvBrightnessLabel)

        val swAutoUnlock = findViewById<SwitchCompat>(R.id.swAutoUnlock)
        val swPocketMode = findViewById<SwitchCompat>(R.id.swPocketMode)
        val swMusicPlayer = findViewById<SwitchCompat>(R.id.swMusicPlayer)
        val swNotifications = findViewById<SwitchCompat>(R.id.swNotifications)
        val swBurnIn = findViewById<SwitchCompat>(R.id.swBurnIn)

        val btnPreview = findViewById<Button>(R.id.btnPreview)
        val btnToggleService = findViewById<Button>(R.id.btnToggleService)

        refreshImagePreview()
        val savedAlpha = prefs.getInt("image_alpha", 75)
        sbImageAlpha.progress = savedAlpha
        tvImageAlphaLabel.text = "Видимость картинки: $savedAlpha%"

        if (prefs.getString("image_mode", "sticker") == "wallpaper") {
            rgImageMode.check(R.id.rbImgWallpaper)
        } else {
            rgImageMode.check(R.id.rbImgSticker)
        }

        sbImageAlpha.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val safeVal = progress.coerceAtLeast(15)
                tvImageAlphaLabel.text = "Видимость картинки: $safeVal%"
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        btnPickImage.setOnClickListener {
            pickImageLauncher.launch("image/*")
        }

        btnRemoveImage.setOnClickListener {
            File(filesDir, mediaFileName).delete()
            prefs.edit().putBoolean("has_image", false).apply()
            refreshImagePreview()
            Toast.makeText(this, "Картинка удалена", Toast.LENGTH_SHORT).show()
        }

        etCustomText.setText(prefs.getString("custom_text", ""))
        val savedBrightness = prefs.getInt("brightness", 45)
        sbBrightness.progress = savedBrightness
        tvBrightnessLabel.text = "Яркость AOD: $savedBrightness%"

        swAutoUnlock.isChecked = prefs.getBoolean("auto_unlock", true)
        swPocketMode.isChecked = prefs.getBoolean("pocket_mode", true)
        swMusicPlayer.isChecked = prefs.getBoolean("music_player", true)
        swNotifications.isChecked = prefs.getBoolean("notifications", true)
        swBurnIn.isChecked = prefs.getBoolean("burn_in", true)

        when (prefs.getString("style", "oneui")) {
            "minimal" -> rgStyle.check(R.id.rbMinimal)
            "neon" -> rgStyle.check(R.id.rbNeonEdge)
            "analog" -> rgStyle.check(R.id.rbAnalog)
            "pixel" -> rgStyle.check(R.id.rbPixel)
            else -> rgStyle.check(R.id.rbOneUi)
        }

        when (prefs.getString("color", "#3E91FF")) {
            "#FFFFFF" -> rgColor.check(R.id.rbWhite)
            "#A855F7" -> rgColor.check(R.id.rbPurple)
            "#10B981" -> rgColor.check(R.id.rbMint)
            else -> rgColor.check(R.id.rbBlue)
        }

        sbBrightness.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val safeVal = progress.coerceAtLeast(10)
                tvBrightnessLabel.text = "Яркость AOD: $safeVal%"
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        btnOverlay.setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            } else {
                Toast.makeText(this, "Разрешение поверх окон уже выдано!", Toast.LENGTH_SHORT).show()
            }
        }

        btnNotifPermission.setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }

        fun saveSettings() {
            val style = when (rgStyle.checkedRadioButtonId) {
                R.id.rbMinimal -> "minimal"
                R.id.rbNeonEdge -> "neon"
                R.id.rbAnalog -> "analog"
                R.id.rbPixel -> "pixel"
                else -> "oneui"
            }
            val color = when (rgColor.checkedRadioButtonId) {
                R.id.rbWhite -> "#FFFFFF"
                R.id.rbPurple -> "#A855F7"
                R.id.rbMint -> "#10B981"
                else -> "#3E91FF"
            }
            val imgMode = if (rgImageMode.checkedRadioButtonId == R.id.rbImgWallpaper) {
                "wallpaper"
            } else {
                "sticker"
            }

            prefs.edit()
                .putString("style", style)
                .putString("color", color)
                .putString("custom_text", etCustomText.text.toString().trim())
                .putInt("brightness", sbBrightness.progress.coerceAtLeast(10))
                .putBoolean("auto_unlock", swAutoUnlock.isChecked)
                .putBoolean("pocket_mode", swPocketMode.isChecked)
                .putBoolean("music_player", swMusicPlayer.isChecked)
                .putBoolean("notifications", swNotifications.isChecked)
                .putBoolean("burn_in", swBurnIn.isChecked)
                .putString("image_mode", imgMode)
                .putInt("image_alpha", sbImageAlpha.progress.coerceAtLeast(15))
                .apply()
        }

        btnPreview.setOnClickListener {
            saveSettings()
            val intent = Intent(this, AodActivity::class.java).apply {
                putExtra("is_preview", true)
            }
            startActivity(intent)
        }

        btnToggleService.setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Сначала выдай разрешение поверх окон!", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            saveSettings()
            val serviceIntent = Intent(this, AodService::class.java)
            if (!isServiceRunning) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(serviceIntent)
                } else {
                    startService(serviceIntent)
                }
                isServiceRunning = true
                btnToggleService.text = "Остановить AOD"
                Toast.makeText(this, "AOD 2.0 запущен! Заблокируй экран.", Toast.LENGTH_SHORT).show()
            } else {
                stopService(serviceIntent)
                isServiceRunning = false
                btnToggleService.text = "Запустить AOD в фоне"
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val enabled = Settings.Secure.getString(
            contentResolver,
            "enabled_notification_listeners"
        )?.contains(packageName) == true

        btnNotifPermission.text = if (enabled) {
            "2. Уведомления и плеер: подключено ✓"
        } else {
            "2. Доступ к уведомлениям и плееру"
        }
    }

    private fun savePickedMedia(uri: Uri) {
        try {
            val outFile = File(filesDir, mediaFileName)
            contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output)
                }
            }

            getSharedPreferences("aod_prefs", MODE_PRIVATE)
                .edit()
                .putBoolean("has_image", true)
                .apply()

            refreshImagePreview()
            Toast.makeText(this, "Файл установлен!", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Не удалось загрузить файл", Toast.LENGTH_SHORT).show()
        }
    }

    private fun refreshImagePreview() {
        val file = File(filesDir, mediaFileName)
        val hasImage = getSharedPreferences("aod_prefs", MODE_PRIVATE)
            .getBoolean("has_image", false)

        if (hasImage && file.exists()) {
            try {
                val source = ImageDecoder.createSource(file)
                val drawable = ImageDecoder.decodeDrawable(source) { decoder, info, _ ->
                    val maxSide = 300
                    val w = info.size.width
                    val h = info.size.height
                    if (w > maxSide || h > maxSide) {
                        val scale = maxSide.toFloat() / maxOf(w, h)
                        decoder.setTargetSize((w * scale).toInt(), (h * scale).toInt())
                    }
                }
                ivImagePreview.setImageDrawable(drawable)
                if (drawable is AnimatedImageDrawable) {
                    drawable.start()
                }
                ivImagePreview.visibility = View.VISIBLE
                btnRemoveImage.visibility = View.VISIBLE
            } catch (_: Exception) {
                ivImagePreview.visibility = View.GONE
                btnRemoveImage.visibility = View.GONE
            }
        } else {
            ivImagePreview.visibility = View.GONE
            btnRemoveImage.visibility = View.GONE
        }
    }
}
