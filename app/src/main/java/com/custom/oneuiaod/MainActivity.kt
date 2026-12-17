package com.custom.oneuiaod

import android.content.Intent
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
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
    private lateinit var sbPosX: SeekBar
    private lateinit var sbPosY: SeekBar
    private lateinit var tvPosXLabel: TextView
    private lateinit var tvPosYLabel: TextView
    private lateinit var vColorPreview: View
    private lateinit var tvColorHex: TextView

    private var selectedColorHex = "#3E91FF"
    private val mediaFileName = "aod_custom_media"

    private val fontEntries = listOf(
        "sans" to "1. One UI Классика (Sans)",
        "condensed" to "2. Узкий iOS / Tall (Condensed)",
        "serif" to "3. С засечками (Serif)",
        "serif_mono" to "4. Печатная машинка (Serif Mono)",
        "mono" to "5. Код / Терминал (Monospace)",
        "cursive" to "6. Рукописный (Cursive)",
        "casual" to "7. Мягкий (Casual)",
        "italic" to "8. Спорт (Наклонный)",
        "condensed_italic" to "9. Гоночный (Узкий наклонный)",
        "serif_italic" to "10. Элегантный (Serif курсив)",
        "outline" to "11. Контурный (Полые цифры)",
        "neon_outline" to "12. Неон-контур (Свечение)",
        "dot_matrix" to "13. Nothing OS (Точечный LED)",
        "seven_seg" to "14. Casio (7-сегментный ретро)"
    )

    private val presetColorsRow1 = listOf(
        "#FFFFFF", "#3E91FF", "#A855F7", "#10B981", "#EF4444", "#F97316"
    )
    private val presetColorsRow2 = listOf(
        "#FACC15", "#EC4899", "#06B6D4", "#84CC16", "#FB7185", "#94A3B8"
    )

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
        val spClockFont = findViewById<Spinner>(R.id.spClockFont)
        val tvClockWeightLabel = findViewById<TextView>(R.id.tvClockWeightLabel)
        val sbClockWeight = findViewById<SeekBar>(R.id.sbClockWeight)
        val tvClockSizeLabel = findViewById<TextView>(R.id.tvClockSizeLabel)
        val sbClockSize = findViewById<SeekBar>(R.id.sbClockSize)
        val tvStretchXLabel = findViewById<TextView>(R.id.tvStretchXLabel)
        val sbStretchX = findViewById<SeekBar>(R.id.sbStretchX)
        val tvStretchYLabel = findViewById<TextView>(R.id.tvStretchYLabel)
        val sbStretchY = findViewById<SeekBar>(R.id.sbStretchY)

        vColorPreview = findViewById(R.id.vColorPreview)
        tvColorHex = findViewById(R.id.tvColorHex)
        val llColorRow1 = findViewById<LinearLayout>(R.id.llColorRow1)
        val llColorRow2 = findViewById<LinearLayout>(R.id.llColorRow2)
        val sbCustomHue = findViewById<SeekBar>(R.id.sbCustomHue)

        tvPosXLabel = findViewById(R.id.tvPosXLabel)
        sbPosX = findViewById(R.id.sbPosX)
        tvPosYLabel = findViewById(R.id.tvPosYLabel)
        sbPosY = findViewById(R.id.sbPosY)
        val btnResetPos = findViewById<Button>(R.id.btnResetPos)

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

        val fontLabels = fontEntries.map { it.second }
        val fontAdapter = object : ArrayAdapter<String>(
            this, android.R.layout.simple_spinner_item, fontLabels
        ) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val view = super.getView(position, convertView, parent) as TextView
                view.setTextColor(Color.WHITE)
                view.textSize = 15f
                return view
            }

            override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
                val view = super.getDropDownView(position, convertView, parent) as TextView
                view.setTextColor(Color.WHITE)
                view.setBackgroundColor(Color.parseColor("#1E1E22"))
                view.setPadding(28, 24, 28, 24)
                view.textSize = 15f
                return view
            }
        }
        spClockFont.adapter = fontAdapter

        val savedStyle = prefs.getString("style", "oneui") ?: "oneui"
        val savedFont = prefs.getString("clock_font", if (savedStyle == "pixel") "dot_matrix" else "sans") ?: "sans"
        val fontIdx = fontEntries.indexOfFirst { it.first == savedFont }.coerceAtLeast(0)
        spClockFont.setSelection(fontIdx)

        when (savedStyle) {
            "minimal", "pixel" -> rgStyle.check(R.id.rbMinimal)
            "neon" -> rgStyle.check(R.id.rbNeonEdge)
            "analog" -> rgStyle.check(R.id.rbAnalog)
            else -> rgStyle.check(R.id.rbOneUi)
        }

        fun weightDesc(w: Int): String = when (w) {
            100 -> "Ультратонкий"
            200 -> "Очень тонкий"
            300 -> "Тонкий"
            400 -> "Обычный"
            500 -> "Средний"
            600 -> "Полужирный"
            700 -> "Жирный"
            800 -> "Очень жирный"
            else -> "Ультражирный"
        }

        val savedWeight = prefs.getInt("clock_weight", 400).coerceIn(100, 900)
        sbClockWeight.progress = ((savedWeight - 100) / 100).coerceIn(0, 8)
        tvClockWeightLabel.text = "Толщина шрифта: $savedWeight (${weightDesc(savedWeight)})"
        sbClockWeight.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val w = 100 + progress * 100
                tvClockWeightLabel.text = "Толщина шрифта: $w (${weightDesc(w)})"
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        val savedSize = prefs.getInt("clock_size", 78).coerceIn(36, 116)
        sbClockSize.progress = savedSize - 36
        tvClockSizeLabel.text = "Размер часов: $savedSize"
        sbClockSize.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                tvClockSizeLabel.text = "Размер часов: ${36 + progress}"
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        val savedStretchX = prefs.getInt("clock_stretch_x", 100).coerceIn(50, 200)
        sbStretchX.progress = savedStretchX - 50
        tvStretchXLabel.text = "Растяжение по ширине: $savedStretchX%"
        sbStretchX.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                tvStretchXLabel.text = "Растяжение по ширине: ${50 + progress}%"
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        val savedStretchY = prefs.getInt("clock_stretch_y", 100).coerceIn(50, 220)
        sbStretchY.progress = savedStretchY - 50
        tvStretchYLabel.text = "Растяжение по высоте: $savedStretchY%"
        sbStretchY.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                tvStretchYLabel.text = "Растяжение по высоте: ${50 + progress}%"
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        selectedColorHex = prefs.getString("color", "#3E91FF") ?: "#3E91FF"
        updateColorPreview(selectedColorHex)

        populateColorRow(llColorRow1, presetColorsRow1)
        populateColorRow(llColorRow2, presetColorsRow2)

        sbCustomHue.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    val c = Color.HSVToColor(floatArrayOf(progress.toFloat(), 0.85f, 1.0f))
                    val hex = String.format("#%06X", 0xFFFFFF and c)
                    selectedColorHex = hex
                    updateColorPreview(hex)
                }
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        sbPosX.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val rel = (progress - 50) * 2
                tvPosXLabel.text = "Сдвиг влево / вправо: ${if (rel > 0) "+$rel" else "$rel"}%"
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })
        sbPosY.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val rel = (progress - 50) * 2
                tvPosYLabel.text = "Сдвиг вверх / вниз: ${if (rel > 0) "+$rel" else "$rel"}%"
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })
        btnResetPos.setOnClickListener {
            sbPosX.progress = 50
            sbPosY.progress = 50
            prefs.edit().putInt("clock_pos_x", 50).putInt("clock_pos_y", 50).apply()
            Toast.makeText(this, "Часы возвращены по центру", Toast.LENGTH_SHORT).show()
        }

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
                tvImageAlphaLabel.text = "Видимость картинки: ${progress.coerceAtLeast(15)}%"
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

        sbBrightness.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                tvBrightnessLabel.text = "Яркость AOD: ${progress.coerceAtLeast(10)}%"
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
                else -> "oneui"
            }
            val imgMode = if (rgImageMode.checkedRadioButtonId == R.id.rbImgWallpaper) {
                "wallpaper"
            } else {
                "sticker"
            }
            val selectedFontKey = fontEntries.getOrNull(spClockFont.selectedItemPosition)?.first ?: "sans"

            prefs.edit()
                .putString("style", style)
                .putString("clock_font", selectedFontKey)
                .putInt("clock_weight", 100 + sbClockWeight.progress * 100)
                .putInt("clock_size", 36 + sbClockSize.progress)
                .putInt("clock_stretch_x", 50 + sbStretchX.progress)
                .putInt("clock_stretch_y", 50 + sbStretchY.progress)
                .putInt("clock_pos_x", sbPosX.progress)
                .putInt("clock_pos_y", sbPosY.progress)
                .putString("color", selectedColorHex)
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
                Toast.makeText(this, "AOD 3.0 запущен! Заблокируй экран.", Toast.LENGTH_SHORT).show()
            } else {
                stopService(serviceIntent)
                isServiceRunning = false
                btnToggleService.text = "Запустить AOD в фоне"
            }
        }
    }

    private fun populateColorRow(container: LinearLayout, colors: List<String>) {
        val density = resources.displayMetrics.density
        val sizePx = (38 * density).toInt()
        val marginPx = (6 * density).toInt()

        for (hex in colors) {
            val dot = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(sizePx, sizePx).apply {
                    setMargins(marginPx, 0, marginPx, 0)
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor(hex))
                    setStroke((2 * density).toInt(), Color.parseColor("#44FFFFFF"))
                }
                setOnClickListener {
                    selectedColorHex = hex
                    updateColorPreview(hex)
                }
            }
            container.addView(dot)
        }
    }

    private fun updateColorPreview(hex: String) {
        val density = resources.displayMetrics.density
        val parsed = try {
            Color.parseColor(hex)
        } catch (_: Exception) {
            Color.parseColor("#3E91FF")
        }
        vColorPreview.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(parsed)
            setStroke((2 * density).toInt(), Color.WHITE)
        }
        tvColorHex.text = "Выбранный цвет: $hex"
    }

    override fun onResume() {
        super.onResume()
        val prefs = getSharedPreferences("aod_prefs", MODE_PRIVATE)
        val px = prefs.getInt("clock_pos_x", 50).coerceIn(0, 100)
        val py = prefs.getInt("clock_pos_y", 50).coerceIn(0, 100)
        sbPosX.progress = px
        sbPosY.progress = py
        val relX = (px - 50) * 2
        val relY = (py - 50) * 2
        tvPosXLabel.text = "Сдвиг влево / вправо: ${if (relX > 0) "+$relX" else "$relX"}%"
        tvPosYLabel.text = "Сдвиг вверх / вниз: ${if (relY > 0) "+$relY" else "$relY"}%"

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
