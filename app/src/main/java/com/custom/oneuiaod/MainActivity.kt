package com.custom.oneuiaod

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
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

    private val imageFileName = "aod_custom_image.png"

    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            savePickedImage(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val prefs = getSharedPreferences("aod_prefs", MODE_PRIVATE)

        val btnOverlay = findViewById<Button>(R.id.btnOverlayPermission)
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
        val swBurnIn = findViewById<SwitchCompat>(R.id.swBurnIn)
        val btnPreview = findViewById<Button>(R.id.btnPreview)
        val btnToggleService = findViewById<Button>(R.id.btnToggleService)

        refreshImagePreview()
        val savedAlpha = prefs.getInt("image_alpha", 65)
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
            File(filesDir, imageFileName).delete()
            prefs.edit().putBoolean("has_image", false).apply()
            refreshImagePreview()
            Toast.makeText(this, "Картинка удалена", Toast.LENGTH_SHORT).show()
        }

        etCustomText.setText(prefs.getString("custom_text", ""))
        val savedBrightness = prefs.getInt("brightness", 45)
        sbBrightness.progress = savedBrightness
        tvBrightnessLabel.text = "Яркость AOD: $savedBrightness%"
        swBurnIn.isChecked = prefs.getBoolean("burn_in", true)

        when (prefs.getString("style", "oneui")) {
            "minimal" -> rgStyle.check(R.id.rbMinimal)
            "neon" -> rgStyle.check(R.id.rbNeonEdge)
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
                Toast.makeText(this, "Разрешение уже выдано!", Toast.LENGTH_SHORT).show()
            }
        }

        fun saveSettings() {
            val style = when (rgStyle.checkedRadioButtonId) {
                R.id.rbMinimal -> "minimal"
                R.id.rbNeonEdge -> "neon"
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
                .putBoolean("burn_in", swBurnIn.isChecked)
                .putString("image_mode", imgMode)
                .putInt("image_alpha", sbImageAlpha.progress.coerceAtLeast(15))
                .apply()
        }

        btnPreview.setOnClickListener {
            saveSettings()
            startActivity(Intent(this, AodActivity::class.java))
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
                Toast.makeText(this, "AOD активен! Заблокируй экран для проверки.", Toast.LENGTH_SHORT).show()
            } else {
                stopService(serviceIntent)
                isServiceRunning = false
                btnToggleService.text = "Запустить AOD в фоне"
            }
        }
    }

    private fun savePickedImage(uri: Uri) {
        try {
            val source = ImageDecoder.createSource(contentResolver, uri)
            val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val maxSide = 1080
                val w = info.size.width
                val h = info.size.height
                if (w > maxSide || h > maxSide) {
                    val scale = maxSide.toFloat() / maxOf(w, h)
                    decoder.setTargetSize((w * scale).toInt(), (h * scale).toInt())
                }
            }

            val outFile = File(filesDir, imageFileName)
            FileOutputStream(outFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 90, out)
            }

            getSharedPreferences("aod_prefs", MODE_PRIVATE)
                .edit()
                .putBoolean("has_image", true)
                .apply()

            refreshImagePreview()
            Toast.makeText(this, "Картинка установлена!", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Не удалось загрузить картинку", Toast.LENGTH_SHORT).show()
        }
    }

    private fun refreshImagePreview() {
        val file = File(filesDir, imageFileName)
        val hasImage = getSharedPreferences("aod_prefs", MODE_PRIVATE)
            .getBoolean("has_image", false)

        if (hasImage && file.exists()) {
            ivImagePreview.setImageBitmap(BitmapFactory.decodeFile(file.absolutePath))
            ivImagePreview.visibility = View.VISIBLE
            btnRemoveImage.visibility = View.VISIBLE
        } else {
            ivImagePreview.visibility = View.GONE
            btnRemoveImage.visibility = View.GONE
        }
    }
}
