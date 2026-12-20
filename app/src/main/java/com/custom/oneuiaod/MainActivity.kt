package com.custom.oneuiaod

import android.content.Context
import android.content.Intent
import android.graphics.*
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.*
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

class MainActivity : AppCompatActivity() {

    private var isServiceRunning = false
    private lateinit var ivImagePreview: ImageView
    private lateinit var tvMediaTypeLabel: TextView
    private lateinit var btnRemoveImage: Button
    private lateinit var btnNotifPermission: Button
    private lateinit var sbPosX: SeekBar
    private lateinit var sbPosY: SeekBar
    private lateinit var tvPosXLabel: TextView
    private lateinit var tvPosYLabel: TextView

    private lateinit var llPaletteCard: LinearLayout
    private lateinit var vColorPreview: View
    private lateinit var tvColorName: TextView
    private lateinit var tvColorHex: TextView
    private lateinit var tvSampleClockBadge: TextView
    private lateinit var hueSlider: GradientSliderView
    private lateinit var satSlider: GradientSliderView

    private var selectedColorHex = "#3E91FF"
    private var currentHue = 215f
    private var currentSat = 0.76f
    private val mediaFileName = "aod_custom_media"
    private val swatchViews = mutableListOf<Pair<String, FrameLayout>>()
    private var previewAnimatedDrawable: AnimatedImageDrawable? = null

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
        "#FFFFFF" to "Чистый белый",
        "#3E91FF" to "One UI Синий",
        "#A855F7" to "Галактик неон",
        "#EC4899" to "Розовый неон",
        "#EF4444" to "Коралл",
        "#F97316" to "Янтарь"
    )
    private val presetColorsRow2 = listOf(
        "#FACC15" to "Солнечный",
        "#10B981" to "Мятный",
        "#06B6D4" to "Ледяной циан",
        "#A3E635" to "Лайм",
        "#C084FC" to "Лаванда",
        "#94A3B8" to "Титан"
    )

    private val pickMediaLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
            }
            savePickedMedia(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val prefs = getSharedPreferences("aod_prefs", MODE_PRIVATE)
        val density = resources.displayMetrics.density

        // Минималистичная подпись "by Galaxy Mode"
        val tvWatermark = findViewById<TextView>(R.id.tvGalaxyModeWatermark)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            tvWatermark.typeface = Typeface.create(Typeface.SANS_SERIF, 200, false)
        }

        val btnOverlay = findViewById<Button>(R.id.btnOverlayPermission)
        btnNotifPermission = findViewById(R.id.btnNotifPermission)
        ivImagePreview = findViewById(R.id.ivImagePreview)
        tvMediaTypeLabel = findViewById(R.id.tvMediaTypeLabel)
        val btnPickImage = findViewById<Button>(R.id.btnPickImage)
        val btnPickGif = findViewById<Button>(R.id.btnPickGif)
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

        llPaletteCard = findViewById(R.id.llPaletteCard)
        vColorPreview = findViewById(R.id.vColorPreview)
        tvColorName = findViewById(R.id.tvColorName)
        tvColorHex = findViewById(R.id.tvColorHex)
        tvSampleClockBadge = findViewById(R.id.tvSampleClockBadge)
        val llColorRow1 = findViewById<LinearLayout>(R.id.llColorRow1)
        val llColorRow2 = findViewById<LinearLayout>(R.id.llColorRow2)
        val flHueSlider = findViewById<FrameLayout>(R.id.flHueSlider)
        val flSatSlider = findViewById<FrameLayout>(R.id.flSatSlider)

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

        // Закругление миниатюры превью фото / GIF
        val thumbRadius = 12f * density
        ivImagePreview.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, thumbRadius)
            }
        }
        ivImagePreview.clipToOutline = true

        // Настройка сенсорных ползунков палитры
        hueSlider = GradientSliderView(this).apply {
            setGradient(
                intArrayOf(
                    Color.parseColor("#FF3B30"),
                    Color.parseColor("#FFCC00"),
                    Color.parseColor("#34C759"),
                    Color.parseColor("#00C7BE"),
                    Color.parseColor("#007AFF"),
                    Color.parseColor("#AF52DE"),
                    Color.parseColor("#FF2D55"),
                    Color.parseColor("#FF3B30")
                )
            )
            onProgressChanged = { p ->
                currentHue = p * 360f
                val c = Color.HSVToColor(floatArrayOf(currentHue, currentSat, 1.0f))
                selectedColorHex = String.format("#%06X", 0xFFFFFF and c)
                updateColorUI(selectedColorHex, "Свой оттенок", syncSliders = false)
            }
        }
        flHueSlider.addView(
            hueSlider,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        satSlider = GradientSliderView(this).apply {
            onProgressChanged = { p ->
                currentSat = p.coerceIn(0f, 1f)
                val c = Color.HSVToColor(floatArrayOf(currentHue, currentSat, 1.0f))
                selectedColorHex = String.format("#%06X", 0xFFFFFF and c)
                updateColorUI(
                    selectedColorHex,
                    if (currentSat < 0.05f) "Чистый белый" else "Свой оттенок",
                    syncSliders = false
                )
            }
        }
        flSatSlider.addView(
            satSlider,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        selectedColorHex = prefs.getString("color", "#3E91FF") ?: "#3E91FF"
        populateColorRow(llColorRow1, presetColorsRow1)
        populateColorRow(llColorRow2, presetColorsRow2)
        updateColorUI(selectedColorHex, syncSliders = true)

        // Список шрифтов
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

        // Медиа: отдельные кнопки для Фото и GIF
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
            pickMediaLauncher.launch(arrayOf("image/*"))
        }

        btnPickGif.setOnClickListener {
            pickMediaLauncher.launch(arrayOf("image/gif"))
        }

        btnRemoveImage.setOnClickListener {
            previewAnimatedDrawable?.stop()
            previewAnimatedDrawable = null
            deleteStoredMedia()
            prefs.edit().putBoolean("has_image", false).remove("media_ext").apply()
            refreshImagePreview()
            Toast.makeText(this, "Файл удалён", Toast.LENGTH_SHORT).show()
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

    private fun populateColorRow(container: LinearLayout, colors: List<Pair<String, String>>) {
        val density = resources.displayMetrics.density
        val outerSize = (42 * density).toInt()
        val innerSize = (31 * density).toInt()
        val marginPx = (4 * density).toInt()

        for ((hex, name) in colors) {
            val slot = FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(outerSize, outerSize).apply {
                    setMargins(marginPx, 0, marginPx, 0)
                }
                val dot = View(this@MainActivity).apply {
                    layoutParams = FrameLayout.LayoutParams(innerSize, innerSize, Gravity.CENTER)
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor(hex))
                    }
                }
                addView(dot)
                setOnClickListener {
                    selectedColorHex = hex
                    updateColorUI(hex, name, syncSliders = true)
                }
            }
            swatchViews.add(hex.uppercase() to slot)
            container.addView(slot)
        }
    }

    private fun updateColorUI(hex: String, customName: String? = null, syncSliders: Boolean) {
        val density = resources.displayMetrics.density
        val normalized = hex.uppercase()
        val parsed = try {
            Color.parseColor(normalized)
        } catch (_: Exception) {
            Color.parseColor("#3E91FF")
        }

        if (syncSliders) {
            val hsv = FloatArray(3)
            Color.colorToHSV(parsed, hsv)
            if (hsv[1] > 0.03f) {
                currentHue = hsv[0]
            }
            currentSat = hsv[1]
            hueSlider.setSliderProgress(currentHue / 360f)
            satSlider.setSliderProgress(currentSat)
        }

        val pureHueColor = Color.HSVToColor(floatArrayOf(currentHue, 1.0f, 1.0f))
        hueSlider.setThumbColor(pureHueColor)
        satSlider.setGradient(intArrayOf(Color.WHITE, pureHueColor))
        satSlider.setThumbColor(parsed)

        val borderTint = Color.argb(
            80,
            Color.red(parsed),
            Color.green(parsed),
            Color.blue(parsed)
        )
        llPaletteCard.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 22f * density
            setColor(Color.parseColor("#141418"))
            setStroke((1.2f * density).toInt(), borderTint)
        }

        val presetName = (presetColorsRow1 + presetColorsRow2)
            .firstOrNull { it.first.equals(normalized, ignoreCase = true) }?.second
            ?: customName
            ?: "Свой оттенок"

        vColorPreview.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(parsed)
            setStroke((2f * density).toInt(), Color.parseColor("#CCFFFFFF"))
        }
        tvColorName.text = presetName
        tvColorHex.text = normalized

        // Живое мини-превью часов на чисто чёрном AMOLED-фоне
        tvSampleClockBadge.setTextColor(parsed)
        tvSampleClockBadge.setShadowLayer(10f, 0f, 0f, borderTint)
        tvSampleClockBadge.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 14f * density
            setColor(Color.BLACK)
            setStroke((1f * density).toInt(), Color.parseColor("#2AFFFFFF"))
        }

        for ((swatchHex, slot) in swatchViews) {
            val isSelected = swatchHex == normalized
            slot.background = if (isSelected) {
                GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.TRANSPARENT)
                    setStroke((2f * density).toInt(), Color.WHITE)
                }
            } else {
                null
            }
            slot.animate()
                .scaleX(if (isSelected) 1.08f else 1.0f)
                .scaleY(if (isSelected) 1.08f else 1.0f)
                .setDuration(140)
                .start()
        }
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
        previewAnimatedDrawable?.start()
    }

    override fun onPause() {
        previewAnimatedDrawable?.stop()
        super.onPause()
    }

    private fun resolveMediaFile(): File? {
        val prefs = getSharedPreferences("aod_prefs", MODE_PRIVATE)
        val ext = prefs.getString("media_ext", null)
        val candidates = listOfNotNull(
            ext?.let { File(filesDir, "$mediaFileName.$it") },
            File(filesDir, "$mediaFileName.gif"),
            File(filesDir, mediaFileName)
        )
        return candidates.firstOrNull { it.exists() && it.length() > 0L }
    }

    private fun deleteStoredMedia() {
        listOf("gif", "webp", "png", "jpg", "jpeg", "tmp").forEach { ext ->
            File(filesDir, "$mediaFileName.$ext").delete()
        }
        File(filesDir, mediaFileName).delete()
    }

    private fun detectMediaType(file: File, mime: String): String {
        try {
            FileInputStream(file).use { input ->
                val h = ByteArray(12)
                val read = input.read(h)
                if (read >= 6) {
                    val ascii6 = String(h, 0, 6, Charsets.US_ASCII)
                    if (ascii6 == "GIF87a" || ascii6 == "GIF89a") return "gif"
                }
                if (read >= 8) {
                    val ftyp = String(h, 4, 4, Charsets.US_ASCII)
                    if (ftyp == "ftyp") return "mp4"
                }
                if (read >= 12) {
                    val riff = String(h, 0, 4, Charsets.US_ASCII)
                    val webp = String(h, 8, 4, Charsets.US_ASCII)
                    if (riff == "RIFF" && webp == "WEBP") return "webp"
                }
                if (read >= 4 && h[0] == 0x89.toByte() && h[1] == 0x50.toByte() && h[2] == 0x4E.toByte()) {
                    return "png"
                }
            }
        } catch (_: Exception) {
        }
        return when {
            mime.contains("gif", ignoreCase = true) -> "gif"
            mime.contains("webp", ignoreCase = true) -> "webp"
            mime.contains("png", ignoreCase = true) -> "png"
            mime.startsWith("video/", ignoreCase = true) -> "mp4"
            else -> "jpg"
        }
    }

    private fun savePickedMedia(uri: Uri) {
        try {
            val mime = contentResolver.getType(uri).orEmpty()
            val tempFile = File(filesDir, "$mediaFileName.tmp")
            contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output ->
                    input.copyTo(output)
                }
            } ?: run {
                Toast.makeText(this, "Не удалось открыть выбранный файл", Toast.LENGTH_SHORT).show()
                return
            }

            if (!tempFile.exists() || tempFile.length() == 0L) {
                tempFile.delete()
                Toast.makeText(this, "Файл пустой", Toast.LENGTH_SHORT).show()
                return
            }

            val ext = detectMediaType(tempFile, mime)
            if (ext == "mp4") {
                tempFile.delete()
                Toast.makeText(
                    this,
                    "Это видео MP4 (как в Telegram), а не настоящий .gif. Выбери файл .gif!",
                    Toast.LENGTH_LONG
                ).show()
                return
            }

            previewAnimatedDrawable?.stop()
            previewAnimatedDrawable = null
            deleteStoredMedia()

            val outFile = File(filesDir, "$mediaFileName.$ext")
            val moved = tempFile.renameTo(outFile)
            if (!moved) {
                tempFile.copyTo(outFile, overwrite = true)
                tempFile.delete()
            }

            getSharedPreferences("aod_prefs", MODE_PRIVATE)
                .edit()
                .putBoolean("has_image", true)
                .putString("media_ext", ext)
                .apply()

            refreshImagePreview()
            Toast.makeText(
                this,
                if (ext == "gif") "GIF-анимация установлена!" else "Изображение установлено!",
                Toast.LENGTH_SHORT
            ).show()
        } catch (_: Exception) {
            Toast.makeText(this, "Ошибка при загрузке файла", Toast.LENGTH_SHORT).show()
        }
    }

    private fun refreshImagePreview() {
        previewAnimatedDrawable?.stop()
        previewAnimatedDrawable = null

        val file = resolveMediaFile()
        val hasImage = getSharedPreferences("aod_prefs", MODE_PRIVATE)
            .getBoolean("has_image", false)

        if (hasImage && file != null) {
            val isGif = detectMediaType(file, "") == "gif"
            val sizeKb = (file.length() / 1024L).coerceAtLeast(1L)
            tvMediaTypeLabel.text = if (isGif) {
                "Активно: GIF-анимация • $sizeKb КБ"
            } else {
                "Активно: фото • $sizeKb КБ"
            }

            try {
                val source = ImageDecoder.createSource(file)
                val drawable = ImageDecoder.decodeDrawable(source) { decoder, info, _ ->
                    if (!info.isAnimated) {
                        val maxSide = 320
                        val w = info.size.width
                        val h = info.size.height
                        if (w > maxSide || h > maxSide) {
                            val scale = maxSide.toFloat() / maxOf(w, h)
                            decoder.setTargetSize((w * scale).toInt(), (h * scale).toInt())
                        }
                    } else if (info.size.width > 900 || info.size.height > 900) {
                        decoder.setTargetSampleSize(2)
                    }
                }
                ivImagePreview.visibility = View.VISIBLE
                btnRemoveImage.visibility = View.VISIBLE
                ivImagePreview.setImageDrawable(drawable)
                if (drawable is AnimatedImageDrawable) {
                    drawable.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                    previewAnimatedDrawable = drawable
                    ivImagePreview.post { drawable.start() }
                }
            } catch (_: Exception) {
                val bmp = BitmapFactory.decodeFile(file.absolutePath)
                if (bmp != null) {
                    ivImagePreview.visibility = View.VISIBLE
                    btnRemoveImage.visibility = View.VISIBLE
                    ivImagePreview.setImageBitmap(bmp)
                } else {
                    ivImagePreview.visibility = View.GONE
                    btnRemoveImage.visibility = View.GONE
                    tvMediaTypeLabel.text = "Не удалось прочитать файл — выбери другой GIF"
                }
            }
        } else {
            ivImagePreview.setImageDrawable(null)
            ivImagePreview.visibility = View.GONE
            btnRemoveImage.visibility = View.GONE
            tvMediaTypeLabel.text = "Файл не выбран (GIF, PNG, JPG, WEBP)"
        }
    }

    /**
     * Кастомный сенсорный градиент-ползунок для палитры цветов.
     */
    private class GradientSliderView(context: Context) : View(context) {

        var onProgressChanged: ((Float) -> Unit)? = null

        private var sliderProgress = 0.5f
        private var colors = intArrayOf(Color.WHITE, Color.BLUE)
        private var thumbFill = Color.BLUE

        private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val trackBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.parseColor("#33FFFFFF")
        }
        private val thumbShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#55000000")
        }
        private val thumbFillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val thumbStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.WHITE
        }

        private val trackRect = RectF()
        private val density = resources.displayMetrics.density
        private val thumbRadius = 11f * density
        private val trackHeight = 12f * density
        private val padX = 14f * density

        init {
            trackBorderPaint.strokeWidth = 1f * density
            thumbStrokePaint.strokeWidth = 2.5f * density
        }

        fun setGradient(newColors: IntArray) {
            colors = newColors
            rebuildShader()
            invalidate()
        }

        fun setSliderProgress(p: Float) {
            sliderProgress = p.coerceIn(0f, 1f)
            invalidate()
        }

        fun setThumbColor(color: Int) {
            thumbFill = color
            invalidate()
        }

        private fun rebuildShader() {
            if (width <= 0) return
            val left = padX
            val right = (width - padX).coerceAtLeast(left + 1f)
            trackPaint.shader = LinearGradient(
                left, 0f, right, 0f,
                colors, null, Shader.TileMode.CLAMP
            )
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            rebuildShader()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cy = height / 2f
            val left = padX
            val right = (width - padX).coerceAtLeast(left + 1f)
            val corner = trackHeight / 2f

            trackRect.set(left, cy - corner, right, cy + corner)
            canvas.drawRoundRect(trackRect, corner, corner, trackPaint)
            canvas.drawRoundRect(trackRect, corner, corner, trackBorderPaint)

            val cx = left + (right - left) * sliderProgress
            canvas.drawCircle(cx, cy + 1.5f * density, thumbRadius + 1.5f * density, thumbShadowPaint)
            thumbFillPaint.color = thumbFill
            canvas.drawCircle(cx, cy, thumbRadius, thumbFillPaint)
            canvas.drawCircle(cx, cy, thumbRadius, thumbStrokePaint)
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    parent?.requestDisallowInterceptTouchEvent(true)
                    updateFromX(event.x)
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    updateFromX(event.x)
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    parent?.requestDisallowInterceptTouchEvent(false)
                    performClick()
                    return true
                }
            }
            return super.onTouchEvent(event)
        }

        override fun performClick(): Boolean = super.performClick()

        private fun updateFromX(x: Float) {
            val left = padX
            val right = (width - padX).coerceAtLeast(left + 1f)
            val p = ((x - left) / (right - left)).coerceIn(0f, 1f)
            sliderProgress = p
            invalidate()
            onProgressChanged?.invoke(p)
        }
    }
}
