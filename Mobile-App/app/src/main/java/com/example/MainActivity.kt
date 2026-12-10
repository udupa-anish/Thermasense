package com.example.thermasense

import android.Manifest
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.AlertDialog
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Color
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.*
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    // ── Bluetooth ────────────────────────────────────────────────
    private var bluetoothAdapter: BluetoothAdapter? = null
    private var bluetoothSocket: BluetoothSocket? = null
    private var connectedThread: ConnectedThread? = null
    private val SPP_UUID = java.util.UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    // ── State ────────────────────────────────────────────────────
    private var isConnected = false
    private var alertThreshold = 100
    private var alertFired = false
    private var lastTempCelsius = 0f

    // ── Settings ─────────────────────────────────────────────────
    private var isDarkMode = true
    private var isCelsius = true
    private var hapticEnabled = true
    private var soundEnabled = true
    private var selectedSoundIndex = 0
    private lateinit var prefs: SharedPreferences

    private var alertMediaPlayer: MediaPlayer? = null

    private val soundOptions = listOf(
        Pair("Chime",   RingtoneManager.TYPE_NOTIFICATION),
        Pair("Alert",   RingtoneManager.TYPE_ALARM),
        Pair("Bell",    RingtoneManager.TYPE_RINGTONE),
        Pair("Ping",    RingtoneManager.TYPE_NOTIFICATION),
        Pair("Silent",  -1)
    )

    private val handler = Handler(Looper.getMainLooper())

    // ── Views ─────────────────────────────────────────────────────
    private lateinit var rootLayout: View
    private lateinit var scrollContent: View
    private lateinit var statusDot: View
    private lateinit var tvStatusLabel: TextView
    private lateinit var tvDeviceName: TextView
    private lateinit var tvCurrentTemp: TextView
    private lateinit var tvTempUnit: TextView
    private lateinit var tvRawData: TextView
    private lateinit var tvThresholdValue: TextView
    private lateinit var seekBar: SeekBar
    private lateinit var btnConnect: TextView
    private lateinit var btnSettings: TextView
    private lateinit var gaugeView: GaugeView
    private lateinit var overlayAlert: View
    private lateinit var tvAlertMessage: TextView
    private lateinit var btnDismissAlert: TextView
    private lateinit var cardTemp: View
    private lateinit var cardThreshold: View

    // Settings panel
    private lateinit var settingsPanel: View
    private lateinit var btnCloseSettings: TextView
    private lateinit var switchDarkMode: Switch
    private lateinit var switchCelsius: Switch
    private lateinit var switchHaptic: Switch
    private lateinit var switchSound: Switch
    private lateinit var soundSelector: LinearLayout
    private lateinit var tvSelectedSound: TextView
    private lateinit var settingsBg: View

    private val PERMISSION_CODE = 1001

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("thermasense_prefs", Context.MODE_PRIVATE)
        loadPrefs()

        setContentView(R.layout.activity_main)

        window.statusBarColor = Color.TRANSPARENT
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN

        bindViews()
        gaugeView.maxTemp = 125f
        gaugeView.thresholdTemp = alertThreshold.toFloat()
        applyThemeColors()
        initBluetooth()
        checkPermissions()
        setupSlider()
        setupButtons()
        syncSettingsUI()
        animateEntrance()
    }

    private fun loadPrefs() {
        isDarkMode         = prefs.getBoolean("darkMode", true)
        isCelsius          = prefs.getBoolean("celsius", true)
        hapticEnabled      = prefs.getBoolean("haptic", true)
        soundEnabled       = prefs.getBoolean("sound", true)
        selectedSoundIndex = prefs.getInt("soundIndex", 0)
        alertThreshold     = prefs.getInt("threshold", 100)
    }

    private fun savePrefs() {
        prefs.edit()
            .putBoolean("darkMode", isDarkMode)
            .putBoolean("celsius", isCelsius)
            .putBoolean("haptic", hapticEnabled)
            .putBoolean("sound", soundEnabled)
            .putInt("soundIndex", selectedSoundIndex)
            .putInt("threshold", alertThreshold)
            .apply()
    }

    private fun bindViews() {
        rootLayout       = findViewById(R.id.rootLayout)
        scrollContent    = findViewById(R.id.scrollContent)
        statusDot        = findViewById(R.id.statusDot)
        tvStatusLabel    = findViewById(R.id.tvStatusLabel)
        tvDeviceName     = findViewById(R.id.tvDeviceName)
        tvCurrentTemp    = findViewById(R.id.tvCurrentTemp)
        tvTempUnit       = findViewById(R.id.tvTempUnit)
        tvRawData        = findViewById(R.id.tvRawData)
        tvThresholdValue = findViewById(R.id.tvThresholdValue)
        seekBar          = findViewById(R.id.seekBar)
        btnConnect       = findViewById(R.id.btnConnect)
        btnSettings      = findViewById(R.id.btnSettings)
        gaugeView        = findViewById(R.id.gaugeView)
        overlayAlert     = findViewById(R.id.overlayAlert)
        tvAlertMessage   = findViewById(R.id.tvAlertMessage)
        btnDismissAlert  = findViewById(R.id.btnDismissAlert)
        cardTemp         = findViewById(R.id.cardTemp)
        cardThreshold    = findViewById(R.id.cardThreshold)
        settingsPanel    = findViewById(R.id.settingsPanel)
        btnCloseSettings = findViewById(R.id.btnCloseSettings)
        switchDarkMode   = findViewById(R.id.switchDarkMode)
        switchCelsius    = findViewById(R.id.switchCelsius)
        switchHaptic     = findViewById(R.id.switchHaptic)
        switchSound      = findViewById(R.id.switchSound)
        soundSelector    = findViewById(R.id.soundSelector)
        tvSelectedSound  = findViewById(R.id.tvSelectedSound)
        settingsBg       = findViewById(R.id.settingsBg)
    }

    // ── Theme ─────────────────────────────────────────────────────
    // Dark mode:  deep black  + amber  (#F5A623)
    // Light mode: warm linen  + terracotta (#C4593A)

    private val DARK_ACCENT  = 0xFFF5A623.toInt()   // amber
    private val LIGHT_ACCENT = 0xFFC4593A.toInt()   // terracotta
    private fun accent() = if (isDarkMode) DARK_ACCENT else LIGHT_ACCENT
    private fun accentDim() = if (isDarkMode) 0xFFD4901F.toInt() else 0xFFA8462C.toInt()

    private fun applyThemeColors() {
        val isDark = isDarkMode
        val ac     = accent()

        // ── Backgrounds ──────────────────────────────────────────
        val bg      = if (isDark) 0xFF0D0D0D.toInt() else 0xFFF5F0E8.toInt()
        val cardBg  = if (isDark) 0xFF161616.toInt() else 0xFFFFFFFF.toInt()
        val sheetBg = if (isDark) 0xFF161616.toInt() else 0xFFFFFFFF.toInt()
        val rowBg   = if (isDark) 0xFF1C1C1C.toInt() else 0xFFF2EDE4.toInt()
        val soundRw = if (isDark) 0xFF141410.toInt() else 0xFFE8E0D4.toInt()

        // ── Text ─────────────────────────────────────────────────
        val textPri = if (isDark) 0xFFFFFFFF.toInt() else 0xFF1E1912.toInt()
        val textSec = if (isDark) 0xFF888888.toInt() else 0xFF7A6F64.toInt()
        val textDim = if (isDark) 0xFF2A2A2A.toInt() else 0xFFBCB5AA.toInt()
        val gearCol = if (isDark) 0xFF404040.toInt() else 0xFFCDC7BC.toInt()

        // ── Apply backgrounds ─────────────────────────────────────
        rootLayout.setBackgroundColor(bg)
        cardTemp.setBackgroundColor(cardBg)
        cardThreshold.setBackgroundColor(cardBg)
        settingsPanel.setBackgroundColor(sheetBg)
        soundSelector.setBackgroundColor(soundRw)
        listOf(R.id.rowDarkMode, R.id.rowCelsius, R.id.rowHaptic, R.id.rowSound)
            .forEach { id -> findViewById<View>(id)?.setBackgroundColor(rowBg) }

        // ── Apply text colors ─────────────────────────────────────
        tvCurrentTemp.setTextColor(textPri)
        tvDeviceName.setTextColor(textDim)
        tvRawData.setTextColor(textDim)
        btnSettings.setTextColor(gearCol)
        findViewById<TextView>(R.id.tvTempCardLabel)?.setTextColor(textDim)
        settingsPanel.findViewById<View>(R.id.dragHandle)?.background?.setTint(
            if (isDark) 0xFF2E2E2E.toInt() else 0xFFD8D1C6.toInt()
        )
        listOf(R.id.labelDarkMode, R.id.labelCelsius, R.id.labelHaptic, R.id.labelSound)
            .forEach { id -> findViewById<TextView>(id)?.setTextColor(textSec) }
        listOf(R.id.tickStart, R.id.tickMid, R.id.tickEnd)
            .forEach { id -> findViewById<TextView>(id)?.setTextColor(textDim) }
        listOf(R.id.tvThresholdLabel, R.id.tvThresholdDesc)
            .forEach { id -> findViewById<TextView>(id)?.setTextColor(
                if (id == R.id.tvThresholdLabel) textDim else textSec) }
        findViewById<TextView>(R.id.tvSettingsTitle)?.setTextColor(textPri)
        findViewById<TextView>(R.id.tvSoundName)?.setTextColor(textDim)
        findViewById<TextView>(R.id.btnCloseSettings)?.setTextColor(textSec)
        soundSelector.findViewById<TextView>(R.id.tvSoundLabel)?.setTextColor(textDim)

        // ── Accent-coloured elements ──────────────────────────────
        tvTempUnit.setTextColor(ac)
        tvThresholdValue.setTextColor(ac)
        tvSelectedSound.setTextColor(ac)

        // App name — light uses a slightly darker weight to stand out on cream
        val appName = findViewById<TextView>(R.id.tvAppName)
        appName?.setTextColor(textPri)
        appName?.alpha = if (isDark) 1f else 0.85f

        // ── Connect button — completely different in light mode ───
        btnConnect.setBackgroundColor(ac)
        btnConnect.setTextColor(if (isDark) 0xFF0D0D0D.toInt() else 0xFFFFFFFF.toInt())

        // ── GaugeView theme ───────────────────────────────────────
        gaugeView.setTheme(isDark)
        gaugeView.updateThreshold(alertThreshold.toFloat())

        // ── Close button background ───────────────────────────────
        findViewById<View>(R.id.btnCloseSettings)?.background?.setTint(
            if (isDark) 0xFF1C1C1C.toInt() else 0xFFEDE9E1.toInt()
        )

        // ── Seekbar thumb outer color + track ─────────────────────
        try {
            // Tint only the outer layer (index 0) of the layer-list thumb
            val thumbLd = seekBar.thumb as? android.graphics.drawable.LayerDrawable
            thumbLd?.getDrawable(0)?.setTint(ac)
            // Keep inner dot white always
            thumbLd?.getDrawable(1)?.setTint(0xFFFFFFFF.toInt())

            val seekLd = seekBar.progressDrawable as? android.graphics.drawable.LayerDrawable
            seekLd?.findDrawableByLayerId(android.R.id.progress)?.setTint(ac)
            seekLd?.findDrawableByLayerId(android.R.id.background)?.setTint(
                if (isDark) 0xFF1F1F1F.toInt() else 0xFFD8D2C8.toInt()
            )
        } catch (_: Exception) {}

        // ── Switch tinting (fix black toggles in light mode) ──────
        val switchOn  = ac
        val switchOff = if (isDark) 0xFF333333.toInt() else 0xFFCDC8BF.toInt()
        listOf(switchDarkMode, switchCelsius, switchHaptic, switchSound).forEach { sw ->
            val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
            val thumbColors = intArrayOf(switchOn, if (isDark) 0xFF555555.toInt() else 0xFFFFFFFF.toInt())
            val trackColors = intArrayOf(
                if (isDark) 0xFF3A2A0A.toInt() else 0xFFFADDD4.toInt(),
                switchOff
            )
            sw.thumbTintList = android.content.res.ColorStateList(states, thumbColors)
            sw.trackTintList = android.content.res.ColorStateList(states, trackColors)
        }

        // ── Value pill background ─────────────────────────────────
        val pillBg = if (isDark) 0xFF1E1A10.toInt() else 0xFFFAEDE7.toInt()
        try {
            (tvThresholdValue.parent as? android.view.View)?.background?.setTint(pillBg)
        } catch (_: Exception) {}

        // ── Status pill ───────────────────────────────────────────
        try {
            (tvStatusLabel.parent as? android.view.View)?.background?.setTint(
                if (isDark) 0xFF161616.toInt() else 0xFFFFFFFF.toInt()
            )
        } catch (_: Exception) {}
    }

    private fun animateThemeChange() {
        val fromBg = if (isDarkMode) 0xFFF5F0E8.toInt() else 0xFF0D0D0D.toInt()
        val toBg   = if (isDarkMode) 0xFF0D0D0D.toInt() else 0xFFF5F0E8.toInt()
        ValueAnimator.ofArgb(fromBg, toBg).apply {
            duration = 400
            addUpdateListener { rootLayout.setBackgroundColor(it.animatedValue as Int) }
            start()
        }
        applyThemeColors()
    }

    // ── Bluetooth ─────────────────────────────────────────────────
    private fun initBluetooth() {
        val mgr = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        bluetoothAdapter = mgr.adapter
        if (bluetoothAdapter == null) { finish(); return }
    }

    private fun checkPermissions() {
        val needed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        else arrayOf(Manifest.permission.BLUETOOTH, Manifest.permission.BLUETOOTH_ADMIN,
            Manifest.permission.ACCESS_FINE_LOCATION)
        val missing = needed.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty())
            ActivityCompat.requestPermissions(this, missing.toTypedArray(), PERMISSION_CODE)
    }

    // ── Slider ────────────────────────────────────────────────────
    private fun setupSlider() {
        seekBar.max = 125
        seekBar.progress = alertThreshold
        updateThresholdLabel()

        seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                alertThreshold = progress
                alertFired = false
                updateThresholdLabel()
                gaugeView.updateThreshold(progress.toFloat())
                if (fromUser && hapticEnabled && progress % 5 == 0) vibrateLight()
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {
                if (hapticEnabled) vibrateLight()
            }
            override fun onStopTrackingTouch(sb: SeekBar?) {
                if (hapticEnabled) vibrateMedium()
                savePrefs()
            }
        })
    }

    private fun updateThresholdLabel() {
        tvThresholdValue.text = if (isCelsius) "$alertThreshold°C"
        else "${celsiusToFahrenheit(alertThreshold.toFloat()).toInt()}°F"
    }

    private fun setupButtons() {
        btnConnect.setOnClickListener {
            if (hapticEnabled) vibrateMedium()
            if (isConnected) disconnect() else showDevicePicker()
        }
        btnSettings.setOnClickListener {
            if (hapticEnabled) vibrateLight()
            openSettings()
        }
        btnCloseSettings.setOnClickListener {
            if (hapticEnabled) vibrateLight()
            closeSettings()
        }
        btnDismissAlert.setOnClickListener {
            if (hapticEnabled) vibrateMedium()
            dismissAlert()
        }
        settingsBg.setOnClickListener { closeSettings() }

        switchDarkMode.setOnCheckedChangeListener { _, checked ->
            isDarkMode = checked
            savePrefs()
            animateThemeChange()
        }
        switchCelsius.setOnCheckedChangeListener { _, checked ->
            isCelsius = checked
            savePrefs()
            updateThresholdLabel()
            updateTempDisplay(lastTempCelsius)
            tvTempUnit.text = if (checked) "°C" else "°F"
        }
        switchHaptic.setOnCheckedChangeListener { _, checked ->
            hapticEnabled = checked; savePrefs()
        }
        switchSound.setOnCheckedChangeListener { _, checked ->
            soundEnabled = checked
            soundSelector.visibility = if (checked) View.VISIBLE else View.GONE
            savePrefs()
        }
        soundSelector.setOnClickListener { showSoundPicker() }
    }

    private fun syncSettingsUI() {
        switchDarkMode.isChecked  = isDarkMode
        switchCelsius.isChecked   = isCelsius
        switchHaptic.isChecked    = hapticEnabled
        switchSound.isChecked     = soundEnabled
        soundSelector.visibility  = if (soundEnabled) View.VISIBLE else View.GONE
        tvSelectedSound.text      = soundOptions[selectedSoundIndex].first
        tvTempUnit.text           = if (isCelsius) "°C" else "°F"
        updateThresholdLabel()
    }

    // ── Settings panel ────────────────────────────────────────────
    private fun openSettings() {
        settingsBg.visibility = View.VISIBLE
        settingsBg.alpha = 0f
        settingsBg.animate().alpha(1f).setDuration(250).start()

        settingsPanel.visibility = View.VISIBLE
        settingsPanel.post {
            settingsPanel.translationY = settingsPanel.height.toFloat()
            settingsPanel.animate().translationY(0f).setDuration(360)
                .setInterpolator(AccelerateDecelerateInterpolator()).start()
        }
    }

    private fun closeSettings() {
        settingsBg.animate().alpha(0f).setDuration(200)
            .withEndAction { settingsBg.visibility = View.GONE }.start()
        settingsPanel.animate().translationY(settingsPanel.height.toFloat()).setDuration(300)
            .setInterpolator(AccelerateDecelerateInterpolator())
            .withEndAction { settingsPanel.visibility = View.GONE }.start()
    }

    // ── Sound picker ──────────────────────────────────────────────
    private fun showSoundPicker() {
        val names = soundOptions.map { it.first }.toTypedArray()
        AlertDialog.Builder(this, R.style.DarkDialog)
            .setTitle("Alert Sound")
            .setSingleChoiceItems(names, selectedSoundIndex) { dialog, which ->
                selectedSoundIndex = which
                tvSelectedSound.text = soundOptions[which].first
                savePrefs()
                previewSound(which)
                dialog.dismiss()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun previewSound(index: Int) {
        if (soundOptions[index].second == -1) return
        try {
            val uri = RingtoneManager.getDefaultUri(soundOptions[index].second)
            val ringtone = RingtoneManager.getRingtone(applicationContext, uri)
            ringtone?.play()
        } catch (_: Exception) {}
    }

    private fun playAlertSound() {
        if (!soundEnabled || selectedSoundIndex == 4) return
        stopAlertSound()
        try {
            val uri = RingtoneManager.getDefaultUri(soundOptions[selectedSoundIndex].second)
            alertMediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(applicationContext, uri)
                isLooping = true   // keep playing until dismissed
                prepare()
                start()
            }
        } catch (_: Exception) {}
    }

    private fun stopAlertSound() {
        try {
            alertMediaPlayer?.apply { if (isPlaying) stop(); release() }
        } catch (_: Exception) {}
        alertMediaPlayer = null
    }

    // ── Entrance animation ────────────────────────────────────────
    private fun animateEntrance() {
        listOf(cardTemp, cardThreshold).forEachIndexed { i, v ->
            v.alpha = 0f; v.translationY = 50f
            handler.postDelayed({
                v.animate().alpha(1f).translationY(0f).setDuration(500)
                    .setInterpolator(AccelerateDecelerateInterpolator()).start()
            }, (180 + i * 140).toLong())
        }
    }

    // ── Device picker ─────────────────────────────────────────────
    @SuppressLint("MissingPermission")
    private fun showDevicePicker() {
        val paired = bluetoothAdapter?.bondedDevices ?: emptySet<BluetoothDevice>()
        if (paired.isEmpty()) {
            Toast.makeText(this,
                "No paired devices. Go to Settings → Bluetooth first.", Toast.LENGTH_LONG).show()
            return
        }
        val devices = paired.toList()
        val labels = devices.map { "${it.name ?: "Unknown"}\n${it.address}" }.toTypedArray()
        AlertDialog.Builder(this, R.style.DarkDialog)
            .setTitle("Select Bluetooth Device")
            .setItems(labels) { _, i -> connectToDevice(devices[i]) }
            .setNegativeButton("Cancel", null)
            .show()
    }

    @SuppressLint("MissingPermission")
    private fun connectToDevice(device: BluetoothDevice) {
        setStatus("Connecting…", "#F5A623")
        tvDeviceName.text = device.name ?: device.address
        Thread {
            try {
                bluetoothAdapter?.cancelDiscovery()
                val socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
                socket.connect(); bluetoothSocket = socket
                handler.post {
                    isConnected = true
                    setStatus("Connected", "#4CD964")
                    btnConnect.text = "Disconnect"
                }
                connectedThread = ConnectedThread(socket).also { it.start() }
            } catch (e: java.io.IOException) {
                handler.post {
                    setStatus("Failed", "#FF3B30"); tvDeviceName.text = "—"
                    Toast.makeText(this, "Could not connect: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    }

    private fun disconnect() {
        connectedThread?.cancel()
        try { bluetoothSocket?.close() } catch (_: java.io.IOException) {}
        isConnected = false; alertFired = false
        setStatus("Disconnected", "#555555")
        tvDeviceName.text = "—"; btnConnect.text = "Connect"
        tvCurrentTemp.text = "--"; tvRawData.text = "Waiting for data…"
        gaugeView.animateToTemp(0f)
    }

    private fun setStatus(label: String, hex: String) {
        val color = Color.parseColor(hex)
        tvStatusLabel.text = label; tvStatusLabel.setTextColor(color)
        statusDot.background.setTint(color)
    }

    // ── Temperature ───────────────────────────────────────────────
    private fun celsiusToFahrenheit(c: Float) = c * 9f / 5f + 32f

    private fun updateTempDisplay(tempC: Float) {
        val t = if (isCelsius) tempC else celsiusToFahrenheit(tempC)
        tvCurrentTemp.text = if (t % 1f == 0f) t.toInt().toString() else "%.1f".format(t)
        tvTempUnit.text = if (isCelsius) "°C" else "°F"
    }

    private val numberRegex = Regex("""-?\d{1,4}(\.\d{1,4})?""")

    private fun processData(raw: String) {
        val match = numberRegex.findAll(raw).lastOrNull() ?: run {
            handler.post { tvRawData.text = "rcv: \"${raw.take(30)}\"" }
            return
        }
        val temp = match.value.toFloatOrNull() ?: return
        lastTempCelsius = temp

        handler.post {
            updateTempDisplay(temp)
            tvRawData.text = "live: ${match.value}"

            // Animate gauge arc
            gaugeView.animateToTemp(temp)

            if (temp >= alertThreshold && !alertFired) {
                alertFired = true; triggerAlert(temp)
            }
        }
    }

    // ── Alert ─────────────────────────────────────────────────────
    private fun triggerAlert(tempC: Float) {
        val bgColor   = if (isDarkMode) "#0D0D0D" else "#F5F0E8"
        val flashColor = if (isDarkMode) "#3D0000" else "#5C1A0A"  // dark flash in both modes
        ValueAnimator.ofArgb(Color.parseColor(bgColor), Color.parseColor(flashColor),
            Color.parseColor(bgColor)).apply {
            duration = 800; repeatCount = 3
            addUpdateListener { rootLayout.setBackgroundColor(it.animatedValue as Int) }
            start()
        }
        if (hapticEnabled) {
            getVibrator().vibrate(
                VibrationEffect.createWaveform(longArrayOf(0, 400, 200, 400, 200, 600, 400), 0)
            )
        }
        playAlertSound()

        val dTemp   = if (isCelsius) "%.1f°C".format(tempC) else "%.1f°F".format(celsiusToFahrenheit(tempC))
        val dThresh = if (isCelsius) "$alertThreshold°C" else "${celsiusToFahrenheit(alertThreshold.toFloat()).toInt()}°F"
        tvAlertMessage.text = "Temperature reached $dTemp\n— your set threshold of $dThresh."
        overlayAlert.visibility = View.VISIBLE
        overlayAlert.alpha = 0f
        overlayAlert.animate().alpha(1f).setDuration(250).start()
    }

    private fun dismissAlert() {
        val bgColor = if (isDarkMode) "#0D0D0D" else "#F5F0E8"
        overlayAlert.animate().alpha(0f).setDuration(200)
            .withEndAction { overlayAlert.visibility = View.GONE }.start()
        rootLayout.setBackgroundColor(Color.parseColor(bgColor))
        getVibrator().cancel()
        stopAlertSound()
    }

    // ── Haptics ───────────────────────────────────────────────────
    private fun getVibrator(): Vibrator =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
            (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        else @Suppress("DEPRECATION") getSystemService(Context.VIBRATOR_SERVICE) as Vibrator

    private fun vibrateLight() =
        getVibrator().vibrate(VibrationEffect.createOneShot(18, 80))
    private fun vibrateMedium() =
        getVibrator().vibrate(VibrationEffect.createOneShot(45, VibrationEffect.DEFAULT_AMPLITUDE))

    // ── Connected Thread ──────────────────────────────────────────
    inner class ConnectedThread(private val socket: BluetoothSocket) : Thread() {
        private val inStream = socket.inputStream
        override fun run() {
            val sb = StringBuilder()
            var lastByteTime = System.currentTimeMillis()
            while (!isInterrupted) {
                try {
                    val avail = inStream.available()
                    if (avail > 0) {
                        val buf = ByteArray(avail)
                        val n = inStream.read(buf, 0, avail)
                        if (n > 0) {
                            sb.append(String(buf, 0, n, Charsets.ISO_8859_1))
                            lastByteTime = System.currentTimeMillis()
                        }
                    } else Thread.sleep(20)

                    var nl = sb.indexOfFirst { it == '\n' || it == '\r' }
                    while (nl >= 0) {
                        val line = sb.substring(0, nl).trim()
                        var end = nl + 1
                        if (end < sb.length && sb[nl] == '\r' && sb[end] == '\n') end++
                        sb.delete(0, end)
                        if (line.isNotBlank()) processData(line)
                        nl = sb.indexOfFirst { it == '\n' || it == '\r' }
                    }
                    if (sb.isNotBlank() && System.currentTimeMillis() - lastByteTime > 300) {
                        processData(sb.toString().trim()); sb.clear()
                    }
                } catch (e: InterruptedException) { break }
                catch (e: java.io.IOException) {
                    handler.post {
                        if (isConnected) {
                            isConnected = false; setStatus("Disconnected", "#555555")
                            tvDeviceName.text = "—"
                            Toast.makeText(this@MainActivity, "Connection lost.", Toast.LENGTH_SHORT).show()
                        }
                    }
                    break
                }
            }
        }
        fun cancel() { interrupt(); try { socket.close() } catch (_: java.io.IOException) {} }
    }

    override fun onBackPressed() {
        if (settingsPanel.visibility == View.VISIBLE) { closeSettings(); return }
        super.onBackPressed()
    }

    override fun onDestroy() {
        super.onDestroy()
        connectedThread?.cancel()
        try { bluetoothSocket?.close() } catch (_: java.io.IOException) {}
        stopAlertSound()
        getVibrator().cancel()
    }
}
